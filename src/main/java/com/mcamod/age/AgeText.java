package com.mcamod.age;

import net.minecraft.network.chat.Component;

/** Text shown for a numeric age in the interaction screen and the editor. */
public final class AgeText {
    private AgeText() {
    }

    /** "年龄：20岁" / "Age: 20" */
    public static Component of(int years) {
        return Component.translatable("mcaage.label.age", Integer.toString(Math.max(0, years)));
    }

    /** "年龄段：青年" / "Age group: Young adult", shown while the age line is hovered. */
    public static Component stage(int years) {
        return Component.translatable("mcaage.label.stage",
                Component.translatable(AgeStage.of(Math.max(AgeStage.MIN_AGE, years)).translationKey()));
    }

    /** The part of the age label before the number, used to find MCA's native age slider. */
    public static String labelPrefix() {
        String raw = Component.translatable("mcaage.label.age", "%s").getString();
        int index = raw.indexOf("%s");
        return index >= 0 ? raw.substring(0, index) : raw;
    }
}
