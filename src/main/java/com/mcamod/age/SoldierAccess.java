package com.mcamod.age;

/** Soldier bookkeeping stored on the villager and persisted with its own save data. */
public interface SoldierAccess {

    /** Lifetime kills of hostile mobs. Never decreases. */
    int mcaage$kills();

    void mcaage$setKills(int kills);

    /** True once the villager has served at least one day as guard or archer. */
    boolean mcaage$veteran();

    void mcaage$setVeteran(boolean veteran);
}
