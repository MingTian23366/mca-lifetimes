package com.mcamod.age;

/**
 * Life stages used as the stops of the villager editor's native age slider.
 * The four step buttons pick the exact year inside a stage.
 */
public enum AgeStage {
    BABY(1, 1, "baby"),
    TODDLER(2, 2, "toddler"),
    CHILD(3, 6, "child"),
    TEEN(7, 17, "teen"),
    ADULT(18, 18, "adult"),
    YOUNG(19, 44, "young"),
    MIDDLE_AGED(45, 74, "middle_aged"),
    ELDER(75, 89, "elder"),
    ANCIENT(90, 100, "ancient");

    public static final int MIN_AGE = 1;
    public static final int MAX_AGE = 100;

    private static final AgeStage[] STAGES = values();

    private final int from;
    private final int to;
    private final String key;

    AgeStage(int from, int to, String key) {
        this.from = from;
        this.to = to;
        this.key = key;
    }

    public static AgeStage of(int years) {
        if (years <= MIN_AGE) {
            return BABY;
        }
        if (years > MAX_AGE) {
            return ANCIENT;
        }
        for (AgeStage stage : STAGES) {
            if (years <= stage.to) {
                return stage;
            }
        }
        return ANCIENT;
    }

    public static int count() {
        return STAGES.length;
    }

    public static AgeStage at(int index) {
        int clamped = Math.max(0, Math.min(STAGES.length - 1, index));
        return STAGES[clamped];
    }

    public static int indexOf(int years) {
        return of(years).ordinal();
    }

    public int from() {
        return this.from;
    }

    public int to() {
        return this.to;
    }

    public String translationKey() {
        return "mcaage.stage." + this.key;
    }
}
