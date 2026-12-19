package com.mcamod.age;

/**
 * Per-villager miscarriage bookkeeping. Stored in the entity's own save data so a loss count and
 * the recovery window survive a reload without a second global map to keep in sync.
 */
public interface MiscarriageState {
    int mcaage$miscarriageCount();

    void mcaage$setMiscarriageCount(int count);

    long mcaage$recoveryUntil();

    void mcaage$setRecoveryUntil(long gameTime);

    long mcaage$lastRoll();

    void mcaage$setLastRoll(long gameTime);
}
