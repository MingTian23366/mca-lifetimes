package com.mcamod.age;

import net.minecraft.world.level.Level;

/**
 * Single source of truth for "what year/day is it".
 *
 * <p>The clock is the overworld's day counter. One Minecraft day is 24000 ticks and day 0 starts
 * at world creation, so the very first morning is {@code 第 1 年 · 第 1 天}. MCA's own pregnancy,
 * birth and growth timers already tick at dawn; this class only names that instant.</p>
 */
public final class AgeClock {
    public static final long TICKS_PER_DAY = 24_000L;
    /** 20:00, the last moment an elder may pass away. */
    public static final int DUSK_LIMIT = 14_000;

    /** One second after sunrise, so the sleep fade ends before the notice appears. */
    public static final int NOTICE_DELAY = 20;

    private AgeClock() {
    }

    public static long clock(Level level) {
        return level.getOverworldClockTime();
    }

    public static long day(Level level) {
        return Math.floorDiv(clock(level), TICKS_PER_DAY);
    }

    public static int timeOfDay(Level level) {
        return (int) Math.floorMod(clock(level), TICKS_PER_DAY);
    }

    public static int daysPerYear() {
        return Math.max(1, ElderConfig.daysPerYear);
    }

    /** 1-based year, matching the 第 1 年 label. */
    public static int year(long dayIndex) {
        return (int) Math.floorDiv(dayIndex, daysPerYear()) + 1;
    }

    /** 1-based day inside the current year. */
    public static int dayOfYear(long dayIndex) {
        return (int) Math.floorMod(dayIndex, daysPerYear()) + 1;
    }

    public static long absolute(long dayIndex, int timeOfDay) {
        return dayIndex * TICKS_PER_DAY + timeOfDay;
    }
}
