package com.mcamod.age;

/**
 * Narrow bridge between the lifespan mixin and server-side age rules.
 * The data lives on {@code VillagerEntityMCA} and is persisted through its own save data.
 */
public interface LifespanAccess {
    double mcaage$years();

    void mcaage$setYears(double years);

    int mcaage$lifespan();

    void mcaage$setLifespan(int lifespan);

    /** Persisted migration schema; a cured villager must stay at the current schema. */
    int mcaage$schema();

    void mcaage$setSchema(int schema);

    boolean mcaage$dying();

    void mcaage$setDying(boolean dying);

    /** World-clock day this villager's age was last resolved against. */
    long mcaage$anchorDay();

    void mcaage$setAnchorDay(long day);

    /** Absolute clock tick of the already-decided death moment, or -1. */
    long mcaage$deathAt();

    void mcaage$setDeathAt(long clock);

    /** True after a player has first come within the discovery radius. */
    boolean mcaage$discovered();

    void mcaage$setDiscovered(boolean discovered);

    /** Age at the scheduled death, used by historical obituaries. */
    double mcaage$deathAge();

    void mcaage$setDeathAge(double age);

    /** Last world clock tick at which this villager's age was fully resolved. */
    long mcaage$lastSeenClock();

    void mcaage$setLastSeenClock(long clock);

    /** Day before which no death may be settled (long-absence grace). */
    long mcaage$protectUntilDay();

    void mcaage$setProtectUntilDay(long day);

    /** First day of the current settlement window. */
    long mcaage$settlementFromDay();

    void mcaage$setSettlementFromDay(long day);

    /** True when the pending death happened while the villager was not loaded. */
    boolean mcaage$historicalDeath();

    void mcaage$setHistoricalDeath(boolean historical);

    /** True when the editor forced the current age past the lifespan. */
    boolean mcaage$forcedDeath();

    void mcaage$setForcedDeath(boolean forced);

    /** Allow vanilla/MCA code to write setAge() while the discovery freeze is active. */
    void mcaage$pushAgeSetAllow();

    void mcaage$popAgeSetAllow();

    /** Mark the death as silent so MCA's relationship layer does not broadcast it. */
    boolean mcaage$silentDeath();

    void mcaage$setSilentDeath(boolean silent);

    /** Transient: last server tick this entity was ticked; MIN_VALUE means a fresh load. */
    long mcaage$lastLoadedTick();

    void mcaage$setLastLoadedTick(long tick);

    /** Transient: has the first age tick after this load already run? */
    boolean mcaage$ageTickStarted();

    void mcaage$setAgeTickStarted(boolean started);
}
