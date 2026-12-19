package com.mcamod.age;

import net.minecraft.network.chat.Component;

/** Sentence arithmetic shared by the server tick and the client badge. */
public final class PrisonClock {

    private PrisonClock() {
    }

    /** -1 for life, 0 once due, otherwise whole days rounded up. */
    public static int remainingDays(long releaseAt, long now) {
        if (releaseAt < 0L) {
            return -1;
        }
        if (releaseAt <= now) {
            return 0;
        }
        long left = releaseAt - now;
        // Divide first so a forged huge stamp cannot overflow the ceiling add.
        long days = left / AgeClock.TICKS_PER_DAY;
        if (left % AgeClock.TICKS_PER_DAY != 0L) {
            days++;
        }
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, days));
    }

    /** A duration label that follows the configured year length instead of always using days. */
    public static Component duration(int days) {
        if (days < 0) {
            return Component.translatable("mcaage.prison.duration.life");
        }
        int perYear = AgeClock.daysPerYear();
        if (days == 0) {
            return Component.translatable("mcaage.prison.duration.days", 0);
        }
        if (days % perYear == 0) {
            return Component.translatable("mcaage.prison.duration.years", days / perYear);
        }
        return Component.translatable("mcaage.prison.duration.days", days);
    }

    /** Adds whole days without letting a forged value wrap the clock into the past. */
    public static long addDays(long base, int days) {
        long delta = (long) days * AgeClock.TICKS_PER_DAY;
        long sum = base + delta;
        if (delta > 0L && sum < base) {
            return Long.MAX_VALUE;
        }
        if (delta < 0L && sum > base) {
            return Long.MIN_VALUE;
        }
        return sum;
    }
}
