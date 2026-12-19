package com.mcamod.age;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * Registers synced data on the builder that will hold it.
 *
 * <p>{@code SynchedEntityData.defineId} keeps its own class-tree counter. In a big pack that
 * counter and the real builder can disagree, and two accessors then land on the same id, which
 * throws {@code Duplicate id value} while the entity is being constructed. The id therefore comes
 * from the first free slot of the builder itself, and the define happens in the same call so the
 * slot is occupied before the next one is picked.</p>
 */
public final class SyncedIds {

    private static final int MAX_ID = 254;

    private SyncedIds() {
    }

    public static <T> EntityDataAccessor<T> define(SynchedEntityData.Builder builder,
                                                   EntityDataSerializer<T> serializer, T value) {
        int id = ((BuilderSlots) builder).mcaage$freeSlot();
        if (id > MAX_ID) {
            throw new IllegalStateException("mca-age: no free synced data id");
        }
        EntityDataAccessor<T> accessor = serializer.createAccessor(id);
        builder.define(accessor, value);
        return accessor;
    }
}