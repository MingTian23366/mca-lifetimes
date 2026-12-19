package com.mcamod.age;

import java.util.Arrays;

/**
 * Client side side table: entity id to the integer age the server synced. The MCA renderer only
 * hands out a {@link net.conczin.mca.client.render.VillagerVisuals} snapshot to its render
 * layers, so this is where those layers look the age up from.
 *
 * <p>Two flat arrays instead of a map: this is read several times per frame and per villager
 * (face, hair, skin, clothes, scale, pose), and a map boxes an {@code Integer} key on every
 * lookup. The 65536-slot table costs 512 KiB once and keeps lookups allocation-free; the one
 * entry that loses is the one whose entity id differs from another live villager by a multiple
 * of 65536, which is rare enough that a slightly stale age for one entity until its next sync
 * is cheaper than boxed keys per frame.</p>
 */
public final class ElderAgeCache {
    private static final int SLOTS = 1 << 16;
    private static final int MASK = SLOTS - 1;

    private static final int[] KEYS = new int[SLOTS];
    private static final int[] AGES = new int[SLOTS];

    static {
        Arrays.fill(KEYS, -1);
    }

    private ElderAgeCache() {
    }

    /** Drop all cached ages when leaving a world or reloading client resources. */
    public static void clear() {
        Arrays.fill(KEYS, -1);
        Arrays.fill(AGES, 0);
    }

    /** Stored as age + 1, so a slot nobody wrote yet reads back as "unknown" instead of age 0. */
    public static void put(int entityId, int years) {
        int slot = entityId & MASK;
        KEYS[slot] = entityId;
        AGES[slot] = Math.min(100, Math.max(0, years)) + 1;
    }

    /** 0 when the villager was never captured, which every caller treats as "young". */
    public static int get(int entityId) {
        int slot = entityId & MASK;
        return KEYS[slot] == entityId ? AGES[slot] - 1 : 0;
    }
}
