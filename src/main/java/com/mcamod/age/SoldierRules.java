package com.mcamod.age;

/** Thresholds and the wording keys shared by the service layer and the gravestone. */
public final class SoldierRules {

    /** Nobody may be recruited at or above this age, and active soldiers retire on reaching it. */
    public static final int RETIRE_AGE = 60;

    /** Infants below this age get 夭折 instead of an age figure. */
    private static final int INFANT_AGE = 3;

    /** Below this age the epitaph reads 年仅, above it 享年. */
    public static final int ADULT_AGE = 19;

    private SoldierRules() {
    }

    /** Gravestone header: battle death or a peaceful passing. */
    public static String headerKey(boolean battle) {
        return battle ? "mcaage.grave.header.battle" : "mcaage.grave.header.peace";
    }

    /** Age-banded key for the gravestone; null when the age is unknown. */
    public static String ageKey(int age) {
        if (age < 0) {
            return null;
        }
        if (age < INFANT_AGE) {
            return "mcaage.grave.age.died_young";
        }
        if (age < ADULT_AGE) {
            return "mcaage.grave.age.only";
        }
        return "mcaage.grave.age.enjoyed";
    }
}
