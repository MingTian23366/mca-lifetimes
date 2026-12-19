package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * Service record mirrored from server NBT into synced entity data.
 *
 * <p>The screen used to ask the server for a record and paint whatever came back; a missed or
 * stale answer left the badge blank until the next round trip. Entity data is pushed once on
 * load and once per change, so every client that can see the villager already has the numbers.</p>
 */
public final class SoldierSync {
    public static EntityDataAccessor<Integer> KILLS;

    public static EntityDataAccessor<Boolean> VETERAN;

    private SoldierSync() {
    }

    public static void define(SynchedEntityData.Builder builder) {
        if (KILLS == null) {
            KILLS = SyncedIds.define(builder, EntityDataSerializers.INT, 0);
            VETERAN = SyncedIds.define(builder, EntityDataSerializers.BOOLEAN, false);
            return;
        }
        builder.define(KILLS, 0);
        builder.define(VETERAN, false);
    }

    public static int kills(VillagerEntityMCA villager) {
        Integer value = villager.getEntityData().get(KILLS);
        return value == null ? 0 : Math.max(0, value);
    }

    public static boolean veteran(VillagerEntityMCA villager) {
        Boolean value = villager.getEntityData().get(VETERAN);
        return value != null && value;
    }

    public static void set(VillagerEntityMCA villager, int kills, boolean veteran) {
        int clamped = Math.max(0, kills);
        if (villager.getEntityData().get(KILLS) != clamped) {
            villager.getEntityData().set(KILLS, clamped);
        }
        if (villager.getEntityData().get(VETERAN) != veteran) {
            villager.getEntityData().set(VETERAN, veteran);
        }
    }
}
