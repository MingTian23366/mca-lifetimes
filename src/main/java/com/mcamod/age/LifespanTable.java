package com.mcamod.age;

import net.minecraft.util.RandomSource;

/**
 * Final 1.1.16 lifespan distribution. Weights are out of 100, so they are also percentages:
 *
 * <pre>
 *   55-59   1%      75-79  11%      95-99  14%
 *   60-64   2%      80-84  20%      100     5%
 *   65-69   4%      85-89  20%
 *   70-74   7%      90-94  16%
 * </pre>
 *
 * 25% of villagers die before 80, the average lifespan is 85.1 and one in twenty reaches 100.
 */
public final class LifespanTable {
    public static final int MAX = 100;

    private static final int[] LOWER_BOUND = {55, 60, 65, 70, 75, 80, 85, 90, 95, 100};
    private static final int[] WEIGHT = {1, 2, 4, 7, 11, 20, 20, 16, 14, 5};
    private static final int TOTAL = 100;

    private LifespanTable() {
    }

    public static int roll(RandomSource random) {
        int ticket = random.nextInt(TOTAL);
        int cursor = 0;
        for (int i = 0; i < WEIGHT.length; i++) {
            cursor += WEIGHT[i];
            if (ticket < cursor) {
                int lower = LOWER_BOUND[i];
                if (lower >= MAX) {
                    return MAX;
                }
                return lower + random.nextInt(5);
            }
        }
        return 85;
    }
}
