package com.mcamod.age;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/** Two synced fields: the prisoner flag for the buttons, the release time for the badge. */
public final class PrisonData {

    private static EntityDataAccessor<Boolean> PRISONER;
    private static EntityDataAccessor<Long> RELEASE;

    private PrisonData() {
    }

    public static void define(SynchedEntityData.Builder builder) {
        if (PRISONER == null) {
            PRISONER = SyncedIds.define(builder, EntityDataSerializers.BOOLEAN, false);
        } else {
            builder.define(PRISONER, false);
        }
        if (RELEASE == null) {
            RELEASE = SyncedIds.define(builder, EntityDataSerializers.LONG, 0L);
        } else {
            builder.define(RELEASE, 0L);
        }
    }

    public static EntityDataAccessor<Boolean> prisonerAccessor() {
        return PRISONER;
    }

    public static EntityDataAccessor<Long> releaseAccessor() {
        return RELEASE;
    }
}
