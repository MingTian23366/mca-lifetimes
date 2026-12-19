package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Mood;
import net.conczin.mca.entity.ai.MoodGroup;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The actual feeding action shared by the gift screen and the sneak-right-click shortcut. */
public final class BabyFeeding {
    public static final int MILK_MOOD_LEVELS = 3;

    private BabyFeeding() {
    }

    public static boolean feed(ServerPlayer player, VillagerEntityMCA baby, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !BabyFeed.isMilk(stack) || !BabyFeed.isBaby(baby)
                || !(baby.level() instanceof ServerLevel level)) {
            return false;
        }
        BabyFeedAccess access = (BabyFeedAccess) (Object) baby;
        long last = access.mcaage$lastFedDay();
        if (last != Long.MIN_VALUE && BabyFeed.stateAt(last, BabyFeed.day(baby)) == 0) {
            full(player, baby);
            return true;
        }

        Item item = stack.getItem();
        int hearts = ElderConfig.rollFeedHearts();
        baby.getVillagerBrain().getMemoriesForPlayer(player).modHearts(hearts);
        BabyFeed.markFed(baby);

        stack.shrink(1);
        if (ElderConfig.babyMilkReturnsBucket && item == Items.MILK_BUCKET) {
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET));
        }
        level.playSound(null, baby.blockPosition(), SoundEvents.GENERIC_DRINK.value(),
                SoundSource.NEUTRAL, 0.5F, 1.5F);
        baby.swing(InteractionHand.MAIN_HAND, true);
        cheerUp(baby, MILK_MOOD_LEVELS);
        fed(player, baby);
        McaAgeMod.log("{} fed {} (+{} hearts)", player.getName().getString(),
                baby.getName().getString(), hearts);
        return true;
    }

    public static void fed(ServerPlayer player, VillagerEntityMCA baby) {
        say(player, baby, "mcaage.baby.fedNow", ChatFormatting.GREEN);
    }

    public static void full(ServerPlayer player, VillagerEntityMCA baby) {
        say(player, baby, "mcaage.baby.full", ChatFormatting.RED);
    }

    public static void cheerUp(VillagerEntityMCA baby, int levels) {
        VillagerBrain<?> brain = baby.getVillagerBrain();
        for (int step = 0; step < levels; step++) {
            int value = brain.getMoodValue();
            Mood now = brain.getMood();
            int higher = Integer.MIN_VALUE;
            for (int up = 1; up <= 30 && value + up <= 15; up++) {
                if (MoodGroup.INSTANCE.getMood(value + up) != now) {
                    higher = value + up;
                    break;
                }
            }
            if (higher == Integer.MIN_VALUE) {
                return;
            }
            brain.modifyMoodValue(higher - value);
        }
    }

    private static void say(ServerPlayer player, VillagerEntityMCA baby, String key,
                            ChatFormatting colour) {
        player.sendSystemMessage(Component.empty()
                .append(Component.literal(baby.getName().getString() + " ")
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.translatable(key).withStyle(colour)));
    }
}
