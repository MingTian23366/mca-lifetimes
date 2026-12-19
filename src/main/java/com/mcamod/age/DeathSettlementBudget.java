package com.mcamod.age;

/**
 * Per-tick budget for deaths that happened while the villager was not loaded. The budget is reset
 * at the start of every server tick so a large backlog is spread over ticks instead of stalling
 * one tick. Normal, observed deaths do not use this budget.
 */
public final class DeathSettlementBudget {
    private static int remaining;
    private static long lastAcquireTick = Long.MIN_VALUE;

    private DeathSettlementBudget() {
    }

    public static void reset() {
        remaining = 0;
        lastAcquireTick = Long.MIN_VALUE;
        currentTick = 0L;
    }

    public static void beginTick(long tick) {
        currentTick = tick;
        remaining = Math.max(1, ElderConfig.offlineDeathSettlePerTick);
    }

    public static boolean tryAcquire() {
        if (remaining <= 0) {
            return false;
        }
        remaining--;
        lastAcquireTick = currentTick;
        return true;
    }

    public static long lastAcquireTick() {
        return lastAcquireTick;
    }

    public static boolean recentlySettled(long now, long window) {
        return lastAcquireTick != Long.MIN_VALUE && now - lastAcquireTick <= window;
    }

    private static long currentTick;
}
