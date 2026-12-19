package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;

import java.util.HashMap;
import java.util.Map;

/**
 * A tiny, bounded cache for automatic village matchmaking. A rejected pair is skipped for thirty
 * seconds instead of being evaluated again on every marriage roll; the stream still moves on to
 * the next candidate, so one incompatible pair cannot freeze the whole village.
 */
public final class MarriageCooldown {
    private static final int TICKS = 600;
    private static final int MAX_ENTRIES = 512;
    private static final Map<Long, Long> UNTIL = new HashMap<>();

    private MarriageCooldown() {
    }

    /** A new server run has a fresh tick count, so every old deadline is meaningless. */
    public static void reset() {
        UNTIL.clear();
    }

    public static boolean blocked(VillagerEntityMCA first, VillagerEntityMCA second, long now) {
        long key = key(first, second);
        Long until = UNTIL.get(key);
        if (until == null) {
            return false;
        }
        if (now < until) {
            return true;
        }
        UNTIL.remove(key);
        return false;
    }

    public static void reject(VillagerEntityMCA first, VillagerEntityMCA second, long now) {
        if (UNTIL.size() >= MAX_ENTRIES) {
            UNTIL.clear();
        }
        UNTIL.put(key(first, second), now + TICKS);
    }

    private static long key(VillagerEntityMCA first, VillagerEntityMCA second) {
        long a = first.getUUID().getMostSignificantBits() ^ first.getUUID().getLeastSignificantBits();
        long b = second.getUUID().getMostSignificantBits() ^ second.getUUID().getLeastSignificantBits();
        return a <= b ? a * 31L + b : b * 31L + a;
    }
}
