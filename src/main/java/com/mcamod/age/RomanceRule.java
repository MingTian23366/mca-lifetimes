package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Mood;
import net.conczin.mca.entity.ai.MoodGroup;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.conczin.mca.item.MatchmakersRingItem;
import net.conczin.mca.registry.ItemsMCA;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Shared refusal state for one matchmaker-ring use.
 *
 * <p>The ring's own {@code handle} returns {@code CONSUME} even when the family-tree write was
 * rejected, so the outer gift call may take two rings from a wedding that never happened. This
 * class keeps the player, the actual before/after stack counts and the reason in one place; the
 * refund and the disappointed particles are applied once by {@code finish}.</p>
 */
public final class RomanceRule {
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    private static final int MOOD_FLOOR = -15;

    private RomanceRule() {
    }

    private static final class Context {
        final ServerPlayer player;
        final ResourceKey<Level> dimension;
        VillagerEntityMCA target;
        int ringsBefore = -1;
        ItemStack template;
        boolean recorded;
        boolean refused;
        boolean told;
        boolean finished;
        Component reason;

        Context(ServerPlayer player, VillagerEntityMCA target) {
            this.player = player;
            this.target = target;
            this.dimension = player.level().dimension();
        }
    }

    public static void begin(ServerPlayer player, VillagerEntityMCA target) {
        Context context = CURRENT.get();
        if (context != null && context.player == player && context.recorded) {
            // The outer gift call recorded the stack before handle() started; keep that count.
            context.target = target;
            context.refused = false;
            context.told = false;
            context.finished = false;
            context.reason = null;
            return;
        }
        CURRENT.set(new Context(player, target));
    }

    public static VillagerEntityMCA target() {
        Context context = CURRENT.get();
        return context == null ? null : context.target;
    }

    /** Drops a context that returned before the outer gift call could finish it. */
    public static void abort() {
        CURRENT.remove();
    }

    public static boolean refused() {
        Context context = CURRENT.get();
        return context != null && context.refused;
    }

    /** The outer gift call sees the stack both before and after the ring's two possible shrinks. */
    public static void recordRings(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof MatchmakersRingItem)) {
            return;
        }
        Context context = CURRENT.get();
        if (context == null || context.player != player) {
            context = new Context(player, null);
            CURRENT.set(context);
        }
        context.ringsBefore = stack.getCount();
        context.template = stack.copyWithCount(1);
        context.recorded = true;
        context.refused = false;
        context.told = false;
        context.finished = false;
        context.reason = null;
    }

    /** Rejects a ring use before MCA can consume anything. */
    public static void refuse(AgeRules.Rejection rejection) {
        Context context = CURRENT.get();
        if (context == null || rejection == null || !rejection.refused()) {
            return;
        }
        context.refused = true;
        if (context.reason == null) {
            context.reason = explain(rejection);
        }
        tell(context);
    }

    /** Called from the family-tree gate; the message is sent with the same context. */
    public static void refuseFromGate(AgeRules.Rejection rejection, VillagerEntityMCA self,
                                      Entity partner) {
        Context context = CURRENT.get();
        if (context == null || rejection == null || !rejection.refused()) {
            return;
        }
        context.refused = true;
        if (context.reason == null) {
            context.reason = explain(rejection);
        }
        tell(context);
    }

    /**
     * Called once at the outer gift return. A refused wedding gets its angry burst, one mood step
     * and only the rings that actually left the player's hand; a successful one just clears state.
     */
    public static void finish(ServerPlayer player, ItemStack stack) {
        Context context = CURRENT.get();
        if (context == null) {
            return;
        }
        CURRENT.remove();
        if (!context.recorded) {
            return;
        }
        if (context.finished) {
            return;
        }
        context.finished = true;

        if (!context.refused) {
            return;
        }
        if (stack != null && context.ringsBefore > stack.getCount()) {
            int taken = context.ringsBefore - stack.getCount();
            refund(context, taken);
        }
        if (context.target != null && !context.target.isRemoved()) {
            context.target.level().broadcastEntityEvent(context.target, (byte) 13);
            dropMood(context.target);
        }
    }

    /**
     * MCA filters relatives out of the candidate stream, which would otherwise turn "everyone is a
     * relative" into "there is nobody around". This scans the same five-block area and returns the
     * first real reason when no candidate is legal.
     */
    public static AgeRules.Rejection nearbyRefusal(VillagerEntityMCA target) {
        List<VillagerEntityMCA> candidates = target.level().getEntitiesOfClass(
                VillagerEntityMCA.class, target.getBoundingBox().inflate(5.0),
                candidate -> candidate != target && !candidate.getRelationships().isMarried());
        AgeRules.Rejection first = null;
        for (VillagerEntityMCA candidate : candidates) {
            AgeRules.Rejection rejection = AgeRules.checkMarriage(target, candidate);
            if (!rejection.refused()) {
                return null;
            }
            if (candidate.getRelationships().isPromised()
                    && !candidate.getRelationships().isPromisedTo(target.getUUID())) {
                rejection = new AgeRules.Rejection(AgeRules.Reason.UNAVAILABLE,
                        candidate.getName().getString(), AgeRules.years(candidate), 0, 0, 0);
            } else if (candidate.getRelationships().isEngaged()
                    && !candidate.getRelationships().isEngagedWith(target.getUUID())) {
                rejection = new AgeRules.Rejection(AgeRules.Reason.UNAVAILABLE,
                        candidate.getName().getString(), AgeRules.years(candidate), 0, 0, 0);
            }
            if (first == null || rejection.reason() == AgeRules.Reason.PARTNER_TOO_YOUNG) {
                first = rejection;
            }
        }
        return first;
    }

    private static Component explain(AgeRules.Rejection rejection) {
        return switch (rejection.reason()) {
            case SELF_TOO_YOUNG -> Component.translatable("mcaage.matchmaker.ringTooYoung",
                    rejection.name(), rejection.need());
            case PARTNER_TOO_YOUNG -> blocked(Component.translatable("mcaage.matchmaker.tooYoung",
                    rejection.name(), rejection.age(), rejection.need()));
            case AGE_GAP -> blocked(Component.translatable("mcaage.matchmaker.gap",
                    rejection.gap(), rejection.max()));
            case RELATIVE -> blocked(Component.translatable("mcaage.matchmaker.related"));
            case UNAVAILABLE -> blocked(Component.translatable("mcaage.matchmaker.unavailable"));
            case NONE -> Component.empty();
        };
    }

    private static Component blocked(Component reason) {
        return Component.translatable("mcaage.matchmaker.blocked", reason);
    }

    private static void tell(Context context) {
        if (context.told || context.reason == null || context.player.isRemoved()) {
            return;
        }
        context.told = true;
        context.player.sendSystemMessage(context.reason.copy().withStyle(ChatFormatting.YELLOW));
    }

    private static void refund(Context context, int count) {
        // MCA's outer gift call shrinks once even in creative mode, while the ring's own handle
        // skips that shrink. Refund the count that actually left the hand; this restores the
        // creative stack without creating a new ring, because count is measured, not guessed.
        if (count <= 0 || context.player.isRemoved()
                || !context.player.isAlive()
                || !context.player.level().dimension().equals(context.dimension)) {
            return;
        }
        ItemStack refund = context.template == null
                ? new ItemStack(ItemsMCA.MATCHMAKERS_RING, count)
                : context.template.copyWithCount(count);
        ItemStack main = context.player.getMainHandItem();
        if (main.isEmpty()) {
            context.player.setItemInHand(InteractionHand.MAIN_HAND, refund);
            return;
        }
        if (main.is(ItemsMCA.MATCHMAKERS_RING)
                && main.getCount() + count <= main.getMaxStackSize()) {
            main.grow(count);
            return;
        }
        if (!context.player.getInventory().add(refund)) {
            context.player.drop(refund, false);
        }
    }

    /** Steps the mood down exactly one visible level, not one raw point. */
    private static void dropMood(VillagerEntityMCA villager) {
        VillagerBrain<?> brain = villager.getVillagerBrain();
        int value = brain.getMoodValue();
        Mood mood = brain.getMood();
        for (int step = 1; step <= 30 && value - step >= MOOD_FLOOR; step++) {
            if (MoodGroup.INSTANCE.getMood(value - step) != mood) {
                brain.modifyMoodValue(-step);
                return;
            }
        }
    }
}
