package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * One integer synced from the server-side lifespan field to the client renderer. MCA already has
 * its own five-stage visual age; this is only the numeric age used by the elder appearance and
 * the movement rules. Keeping it in entity data means no custom packet channel and no polling.
 */
public final class VillagerAgeSync {
    public static EntityDataAccessor<Integer> AGE;

    /** The lifespan chosen at birth, mirrored for the editor and the hover tooltip. */
    public static EntityDataAccessor<Integer> LIFESPAN;

    private VillagerAgeSync() {
    }

    /** First call picks the ids from the builder; every later builder reuses them. */
    public static void define(SynchedEntityData.Builder builder) {
        if (AGE == null) {
            AGE = SyncedIds.define(builder, EntityDataSerializers.INT, -1);
            LIFESPAN = SyncedIds.define(builder, EntityDataSerializers.INT, 0);
            return;
        }
        builder.define(AGE, -1);
        builder.define(LIFESPAN, 0);
    }

    public static int get(VillagerEntityMCA villager) {
        Integer value = villager.getEntityData().get(AGE);
        // Zero is a real age: a newborn is 0, not "unset". Only the -1 default means the
        // server has not written AGE yet.
        if (value != null && value >= 0) {
            return Math.min(100, value);
        }
        // The server only writes AGE on its 20-tick age pass. Before the first sync the synced
        // field still holds its -1 default, which would show an adult as a newborn. Use MCA's
        // own life stage as a sane fallback until the real number arrives.
        return villager.getAgeState() == AgeState.ADULT ? 18 : 1;
    }

    public static void set(VillagerEntityMCA villager, int years) {
        int clamped = Math.max(0, Math.min(100, years));
        if (villager.getEntityData().get(AGE) != clamped) {
            villager.getEntityData().set(AGE, clamped);
        }
    }

    /** Server uses the live double field; the client uses the synced integer. */
    public static int currentYears(VillagerEntityMCA villager) {
        if (villager.level().isClientSide()) {
            return get(villager);
        }
        double years = Lifetimes.years(villager);
        return (int) Math.floor(Math.max(0.0, Math.min(100.0,
                Lifetimes.phasedYears(villager, years))));
    }

    public static int lifespan(VillagerEntityMCA villager) {
        Integer value = villager.getEntityData().get(LIFESPAN);
        if (value == null || value <= 0) {
            return 100;
        }
        return Math.max(1, Math.min(100, value));
    }

    public static void setLifespan(VillagerEntityMCA villager, int lifespan) {
        int clamped = Math.max(1, Math.min(100, lifespan));
        if (villager.getEntityData().get(LIFESPAN) != clamped) {
            villager.getEntityData().set(LIFESPAN, clamped);
        }
    }
}
