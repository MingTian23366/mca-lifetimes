package com.mcamod.age;

/**
 * Exposes the first unused synced-data slot of a builder to the mod.
 *
 * <p>Lives outside the mixin package on purpose: classes inside a declared mixin package are
 * off limits to ordinary code.</p>
 */
public interface BuilderSlots {
    int mcaage$freeSlot();
}