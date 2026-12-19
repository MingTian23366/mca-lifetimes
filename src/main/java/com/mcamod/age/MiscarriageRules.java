package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.MoodGroup;
import net.conczin.mca.entity.ai.Pregnancy;
import net.conczin.mca.entity.ai.Traits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Damage-triggered pregnancy loss.
 *
 * <p>Only real health loss counts, so a hit fully absorbed by armour or a shield never rolls.
 * A loss ends the pregnancy immediately (no stillbirth, no item), drops the mother's mood, and
 * starts a short recovery window before another conception can happen. After a configured number
 * of losses MCA's own INFERTILE trait is applied, which is the only permanent consequence.</p>
 */
public final class MiscarriageRules {
    private static final int ROLL_COOLDOWN_TICKS = 20;

    private MiscarriageRules() {
    }

    /** True while the mother is recovering and must not conceive again. */
    public static boolean isRecovering(VillagerEntityMCA villager) {
        if (villager == null || !ElderConfig.miscarriage) {
            return false;
        }
        return ((MiscarriageState) villager).mcaage$recoveryUntil() > villager.level().getGameTime();
    }

    /** Called after a damage event that really removed health. */
    public static void onDamage(VillagerEntityMCA villager) {
        if (!ElderConfig.miscarriage) {
            return;
        }
        if (villager == null || villager.isDeadOrDying()) {
            return;
        }
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        if (villager.getRelationships() == null) {
            return;
        }
        Pregnancy pregnancy = villager.getRelationships().getPregnancy();
        if (pregnancy == null || !pregnancy.isPregnant()) {
            return;
        }

        MiscarriageState state = (MiscarriageState) villager;
        long now = level.getGameTime();
        long last = state.mcaage$lastRoll();
        if (last != Long.MIN_VALUE && now - last < ROLL_COOLDOWN_TICKS) {
            return;
        }
        state.mcaage$setLastRoll(now);
        if (villager.getRandom().nextFloat() >= ElderConfig.miscarriageChance) {
            return;
        }

        // Ending the pregnancy is what makes the belly and the icon disappear on the next sync.
        pregnancy.setBabyAge(0);
        pregnancy.setPregnant(false);

        int count = state.mcaage$miscarriageCount() + 1;
        state.mcaage$setMiscarriageCount(count);
        state.mcaage$setRecoveryUntil(now + ElderConfig.miscarriageRecoveryDays * 24000L);

        int limit = ElderConfig.miscarriageInfertilityAfter;
        if (limit > 0 && count >= limit && !villager.getTraits().hasTrait(Traits.INFERTILE)) {
            villager.getTraits().addTrait(Traits.INFERTILE);
            McaAgeMod.log("{} became infertile after {} miscarriages",
                    villager.getName().getString(), count);
        }

        announce(villager, level);
        grieve(villager);
        McaAgeMod.log("{} lost the baby after taking damage ({} losses)",
                villager.getName().getString(), count);
    }

    private static void announce(VillagerEntityMCA villager, ServerLevel level) {
        Component message = Component.translatable("mcaage.pregnancy.miscarriage", villager.getName())
                .withStyle(ChatFormatting.RED);
        double radius = ElderConfig.miscarriageNoticeRadius;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(villager) < radius * radius) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static void grieve(VillagerEntityMCA villager) {
        try {
            int minimum = MoodGroup.clampMood(-1000);
            int current = villager.getVillagerBrain().getMoodValue();
            if (current > minimum) {
                villager.getVillagerBrain().modifyMoodValue(minimum - current);
            }
        } catch (Throwable ignored) {
            // the brain is not ready during a very early load
        }
    }
}
