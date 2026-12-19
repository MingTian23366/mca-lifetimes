package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;

/**
 * Clears the tracked pregnancy state when a mother dies. This intentionally does not touch the
 * inventory: a BabyItem in the backpack belongs to the family and must survive the death.
 */
public final class PregnancyCleanup {
    private PregnancyCleanup() {
    }

    public static void clear(VillagerEntityMCA villager) {
        if (villager == null) {
            return;
        }
        try {
            var pregnancy = villager.getRelationships().getPregnancy();
            pregnancy.setBabyAge(0);
            pregnancy.setPregnant(false);
        } catch (Throwable ignored) {
            // relationship data is not ready during a very early load
        }
    }
}
