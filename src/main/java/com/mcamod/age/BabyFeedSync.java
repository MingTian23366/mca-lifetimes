package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/** Synced milk state: 0 = fed today, 1..N = full days without milk. */
public final class BabyFeedSync {
    public static EntityDataAccessor<Byte> STATE;

    private BabyFeedSync() {
    }

    public static void define(SynchedEntityData.Builder builder) {
        if (STATE == null) {
            STATE = SyncedIds.define(builder, EntityDataSerializers.BYTE, (byte) 0);
            return;
        }
        builder.define(STATE, (byte) 0);
    }

    public static int get(VillagerEntityMCA villager) {
        Byte value = villager.getEntityData().get(STATE);
        return value == null ? 0 : Math.max(0, value);
    }

    public static void set(VillagerEntityMCA villager, int state) {
        byte clamped = (byte) Math.max(0, Math.min(ElderConfig.babyStarveDays + 1, state));
        if (villager.getEntityData().get(STATE) != clamped) {
            villager.getEntityData().set(STATE, clamped);
        }
    }
}
