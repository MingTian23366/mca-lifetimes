package com.mcamod.age;

/** Persisted "this mother nursed today" marker used by the daily speed penalty. */
public interface NurseState {
    long mcaage$nursedDay();

    void mcaage$setNursedDay(long day);
}
