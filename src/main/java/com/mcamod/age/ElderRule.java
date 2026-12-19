package com.mcamod.age;

/**
 * Pure age-to-appearance/behaviour rules. Kept free of client-only classes so the server can
 * share the same thresholds with the movement modifier.
 */
public final class ElderRule {
    private static final int WHITE_HAIR = 0xEDEDED;
    private static final String[] FACE_POOL_MALE = {
            null, "elder_male_70", "elder_male_80", "elder_male_90",
    };
    private static final String[] FACE_POOL_FEMALE = {
            null, "elder_female_70", "elder_female_80", "elder_female_90",
    };

    private ElderRule() {
    }

    public static double hairWhiteness(int years) {
        if (!ElderConfig.elderVisuals) {
            return 0.0;
        }
        int start = ElderConfig.elderHairStart;
        int full = Math.max(start + 1, ElderConfig.elderHairFull);
        if (years <= start) {
            return 0.0;
        }
        double t = (double) (years - start) / (double) (full - start);
        return Math.min(1.0, t);
    }

    public static int whitenHair(int years, int color) {
        double t = hairWhiteness(years);
        if (t <= 0.0) {
            return color;
        }
        int alpha = color & 0xFF000000;
        int r = blend((color >> 16) & 0xFF, (WHITE_HAIR >> 16) & 0xFF, t);
        int g = blend((color >> 8) & 0xFF, (WHITE_HAIR >> 8) & 0xFF, t);
        int b = blend(color & 0xFF, WHITE_HAIR & 0xFF, t);
        return alpha | (r << 16) | (g << 8) | b;
    }

    public static double heightScale(int years) {
        if (!ElderConfig.elderVisuals) {
            return 1.0;
        }
        if (years >= ElderConfig.elderLateAge) {
            return ElderConfig.elderLateHeightScale;
        }
        if (years >= ElderConfig.elderShrinkAge) {
            return ElderConfig.elderHeightScale;
        }
        return 1.0;
    }

    /**
     * 1.1.16 four bands, highest matching band only:
     * 65-74 -5%, 75-84 -15%, 85-94 -20%, 95+ -30%.
     */
    public static double speedPenalty(int years) {
        if (!ElderConfig.elderSpeed) {
            return 0.0;
        }
        if (years >= 95) {
            return 0.30;
        }
        if (years >= 85) {
            return 0.20;
        }
        if (years >= 75) {
            return 0.15;
        }
        if (years >= 65) {
            return 0.05;
        }
        return 0.0;
    }

    public static boolean noSprint(int years) {
        return ElderConfig.elderVisuals && ElderConfig.elderNoSprint
                && years >= ElderConfig.elderShrinkAge;
    }

    /** 1.0 before the start age, then a short linear fall to the configured minimum. */
    public static float voicePitch(int years) {
        if (!ElderConfig.elderVisuals || !ElderConfig.elderPitch) {
            return 1.0F;
        }
        int start = ElderConfig.elderPitchStart;
        int full = Math.max(start + 1, ElderConfig.elderPitchFull);
        if (years <= start) {
            return 1.0F;
        }
        float min = (float) ElderConfig.elderPitchMin;
        if (years >= full) {
            return min;
        }
        double t = (double) (years - start) / (double) (full - start);
        return (float) (1.0 - (1.0 - min) * t);
    }

    public static double ramp(int years, int start, int full) {
        if (years <= start) {
            return 0.0;
        }
        if (full <= start) {
            return 1.0;
        }
        return Math.min(1.0, (double) (years - start) / (double) (full - start));
    }

    public static int shadeSkin(int years, int color) {
        if (!ElderConfig.elderLook || color == 0) {
            return color;
        }
        double t = ramp(years, ElderConfig.elderSkinToneStart, ElderConfig.elderSkinToneFull)
                * ElderConfig.elderSkinToneStrength;
        if (t <= 0.0) {
            return color;
        }
        int alpha = color & 0xFF000000;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int lum = (r * 30 + g * 59 + b * 11) / 100;
        double wash = Math.min(1.0, t * 3.0);
        r = (int) Math.round((r + (lum - r) * wash) * (1.0 - t * 0.45));
        g = (int) Math.round((g + (lum - g) * wash) * (1.0 - t * 0.50));
        b = (int) Math.round((b + (lum - b) * wash) * (1.0 - t * 0.55));
        return alpha | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int shadeClothes(int years, int color) {
        if (!ElderConfig.elderLook || color == 0) {
            return color;
        }
        double t = ramp(years, ElderConfig.elderClothesFadeStart,
                ElderConfig.elderClothesFadeStart + 30)
                * ElderConfig.elderClothesFadeStrength;
        if (t <= 0.0) {
            return color;
        }
        int alpha = color & 0xFF000000;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int lum = (r * 30 + g * 59 + b * 11) / 100;
        double wash = Math.min(1.0, t * 2.4);
        r = (int) Math.round((r + (lum - r) * wash) * (1.0 - t * 0.30));
        g = (int) Math.round((g + (lum - g) * wash) * (1.0 - t * 0.55));
        b = (int) Math.round((b + (lum - b) * wash) * (1.0 - t * 0.90));
        return alpha | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    /** 0 = young face, 1 = first wrinkles, 2 = old, 3 = very old. */
    public static int elderFaceLevel(int years) {
        if (!ElderConfig.elderLook || years < ElderConfig.elderFaceStart) {
            return 0;
        }
        if (years >= ElderConfig.elderFaceLate) {
            return 3;
        }
        if (years >= ElderConfig.elderFaceMid) {
            return 2;
        }
        return 1;
    }

    public static String elderFacePool(int years, boolean female) {
        int level = elderFaceLevel(years);
        if (level <= 0) {
            return null;
        }
        return female ? FACE_POOL_FEMALE[level] : FACE_POOL_MALE[level];
    }

    private static int blend(int from, int to, double t) {
        return (int) Math.round(from + (to - from) * t);
    }

    private static int clamp(int channel) {
        return channel < 0 ? 0 : (channel > 255 ? 255 : channel);
    }
}
