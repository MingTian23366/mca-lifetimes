package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.util.Mth;

/**
 * MCA divides its -15..15 mood value into seven named moods. Prison events move the villager by
 * whole mood stages instead of raw mood points, so a small change cannot leave the villager stuck
 * on the same mood name.
 */
public final class MoodShift {

    private static final int MIN_VALUE = -15;
    private static final int MAX_VALUE = 15;
    private static final int STAGES = 7;

    private MoodShift() {
    }

    public static void shift(VillagerEntityMCA villager, int stages) {
        if (stages == 0) {
            return;
        }
        int current = stage(villager.getVillagerBrain().getMoodValue());
        setStage(villager, current + stages);
    }

    public static void overjoyed(VillagerEntityMCA villager) {
        setValue(villager, MAX_VALUE);
    }

    public static void minimum(VillagerEntityMCA villager) {
        setStage(villager, 0);
    }

    private static void setStage(VillagerEntityMCA villager, int stage) {
        int clamped = Mth.clamp(stage, 0, STAGES - 1);
        int value = MIN_VALUE + (int) Math.floor((clamped + 0.5) * (MAX_VALUE - MIN_VALUE) / STAGES);
        setValue(villager, value);
    }

    private static void setValue(VillagerEntityMCA villager, int value) {
        int current = villager.getVillagerBrain().getMoodValue();
        int target = Mth.clamp(value, MIN_VALUE, MAX_VALUE);
        if (current != target) {
            villager.getVillagerBrain().modifyMoodValue(target - current);
        }
    }

    private static int stage(int value) {
        int clamped = Mth.clamp(value, MIN_VALUE, MAX_VALUE);
        return Mth.clamp((clamped - MIN_VALUE) * STAGES / (MAX_VALUE - MIN_VALUE), 0, STAGES - 1);
    }
}
