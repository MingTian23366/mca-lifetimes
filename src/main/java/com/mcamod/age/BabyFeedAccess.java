package com.mcamod.age;

/** Persisted daily milk bookkeeping on a villager. */
public interface BabyFeedAccess {
    long mcaage$lastFedDay();

    void mcaage$setLastFedDay(long day);

    boolean mcaage$feedAttempted();

    void mcaage$setFeedAttempted(boolean attempted);

    long mcaage$lastNoticeDay();

    void mcaage$setLastNoticeDay(long day);

    long mcaage$nurseDay();

    void mcaage$setNurseDay(long day);

    int mcaage$nurseSlot();

    void mcaage$setNurseSlot(int slot);
}
