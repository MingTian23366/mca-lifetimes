package com.mcamod.age;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Small, explicit configuration for the lifetime clock, the elder layer and the restored 1.1.2
 * interaction features.
 */
public final class ElderConfig {
    private static final String CONFIG_VERSION = "19";
    private static final String FILE_HEADER = "MCA Lifetimes 1.3.0+26.2 - config";

    /** Game days per numeric year after age 18. */
    public static int daysPerYear = 6;
    /** Pregnancy lasts this many full game days; birth happens at the start of the next one. */
    public static int pregnancyDays = 3;
    /** Show the egg icon and the day count on a pregnant villager's interaction screen. */
    public static boolean pregnancyIcon = true;

    /** Rescue babies that are stuck inside a wall and ignore IN_WALL damage. */
    public static boolean babyWallGuard = true;
    /** A mother's movement penalty on the day she successfully nursed; 0 disables it. */
    public static double babyNurseSpeedPenalty = 0.15;

    /** Relationship thresholds; read at call time so a config edit applies immediately. */
    public static int marriageAgeMale = 22;
    public static int marriageAgeFemale = 20;
    public static int romanceMaxAgeGap = 15;
    public static int lineageMarriageDepth = 3;

    /** Damage-triggered pregnancy loss, restored from the 1.0.x line. */
    public static boolean miscarriage = true;
    public static double miscarriageChance = 0.20;
    public static int miscarriageRecoveryDays = 1;
    public static int miscarriageInfertilityAfter = 3;
    public static int miscarriageNoticeRadius = 48;

    /** Prison system: 1/3/1y/5y/10y/life, stacking while serving, one bed per prisoner. */
    public static boolean prisonEnabled = true;
    public static double prisonSlowPenalty = 0.30;
    public static int prisonEscapeDistance = 64;

    public static boolean elderVisuals = true;
    public static boolean elderLook = true;

    public static int elderHairStart = 45;
    public static int elderHairFull = 90;
    /** 8.2 layered elder hair; seven male sheets are built by reducing MCA's own short cuts. */
    public static boolean elderHairThin = true;
    public static boolean maleShortHair = true;
    public static int elderHairThinAge = 80;
    public static int elderHairBaldAge = 85;
    public static int elderHairCrownAge = 90;
    public static boolean elderHairThinCustom = false;
    /** Female elders may switch to MCA's own short sheets; they never go bald. */
    public static boolean elderFemaleHair = true;
    public static int elderShrinkAge = 75;
    public static double elderHeightScale = 0.95;
    public static int elderLateAge = 90;
    public static double elderLateHeightScale = 0.92;
    /** 1.1.16 four-band slowdown: 65/75/85/95 years, five to thirty percent. */
    public static boolean elderSpeed = true;
    public static boolean elderNoSprint = true;

    /** 1.1.16 world clock: age keeps running while a villager is unloaded or out of view. */
    public static boolean offlineAgeCatchup = true;
    /** 0 means no cap on the days resolved in one go. */
    public static int offlineAgeCapDays = 0;

    /** 1.1.18 discovery freeze: villagers do not age until a player first comes within 32 blocks. */
    public static boolean discoveryFreeze = true;
    public static int discoveryRadius = 32;
    public static int discoveryCheckInterval = 20;
    public static boolean discoveryFreezeChildren = true;
    /** Old saves from 1.1.17 are treated as already discovered unless the player opts out. */
    public static boolean oldSaveDiscovered = true;

    /** 1.1.18 offline death settlement and the long-absence grace period. */
    public static boolean offlineDeathSettlement = true;
    public static int offlineDeathSettlePerTick = 4;
    public static int longOfflineDays = 30;
    public static int longOfflineGraceMinDays = 3;
    public static int longOfflineGraceMaxDays = 7;
    /** Natural deaths are spread over 0..N extra days; 0 disables the smoothing. */
    public static int naturalDeathRandomDays = 2;
    /** Login obituary delivery ignores dimensions when true. */
    public static boolean crossDimensionObituary = true;

    /** Dawn subtitle 「第 X 年 · 第 Y 天」 and the login hint. */
    public static boolean calendarHud = true;
    /** The editor shows and edits the lifespan chosen at birth. */
    public static boolean editorShowLifespan = true;

    public static int elderSkinToneStart = 55;
    public static int elderSkinToneFull = 85;
    public static double elderSkinToneStrength = 0.16;
    public static int elderFaceStart = 70;
    public static int elderFaceMid = 80;
    public static int elderFaceLate = 90;
    public static int elderClothesFadeStart = 60;
    public static double elderClothesFadeStrength = 0.30;

    /** Voice pitch: 1.0 until elder-pitch-start, linear to the minimum at elder-pitch-full. */
    public static boolean elderPitch = true;
    public static int elderPitchStart = 60;
    public static int elderPitchFull = 90;
    public static double elderPitchMin = 0.75;

    /** Interaction-screen numeric age line. */
    public static boolean showAge = true;
    public static int ageTextX = 10;
    /** 0 means the automatic y=47 line under MCA's name. */
    public static int ageTextY = 0;

    /** Baby milk: BABY stage only, one milk per game day. */
    public static boolean babyFeeding = true;
    public static int babyStarveDays = 3;
    public static int babyFeedHeartsMin = 15;
    public static int babyFeedHeartsMax = 35;
    public static boolean babyMilkReturnsBucket = true;
    public static boolean babyQuickFeed = true;

    /** Chat reminders restored from 1.0.1. */
    public static boolean babyNotices = true;
    public static int babyNoticeRadius = 50;
    public static boolean babyDigest = true;
    public static boolean babyNursing = true;
    public static double babyNurseChance = 0.75;
    public static int babyNurseRadius = 50;
    public static boolean babyStarveAnnounce = true;

    /** Upper bound accepted by the editor packet. */
    public static int maxEditableAge = 100;

    /** auto = game language, chinese = force Chinese, english = force MCA's English names. */
    public static String chineseNamesMode = "auto";

    private ElderConfig() {
    }

    public static int rollFeedHearts() {
        int min = Math.max(0, Math.min(babyFeedHeartsMin, babyFeedHeartsMax));
        int max = Math.max(min, babyFeedHeartsMax);
        return min == max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    /**
     * Called only by the config screen's Save button. The static mode is updated only after the
     * file was written, so cancelling or a failed write cannot change the running session.
     */
    public static boolean saveChineseNamesMode(String mode) {
        if (!"auto".equals(mode) && !"chinese".equals(mode) && !"english".equals(mode)) {
            return false;
        }

        Path file = FabricLoader.getInstance().getConfigDir().resolve("mca-age.properties");
        Properties props = new Properties();
        try {
            if (Files.isRegularFile(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    props.load(in);
                }
            }
            props.setProperty("config-version", CONFIG_VERSION);
            props.setProperty("chinese-names", mode);
            writeAtomically(file, props);
            chineseNamesMode = mode;
            return true;
        } catch (IOException e) {
            McaAgeMod.log("Could not save Chinese name mode to {}: {}", file, e.toString());
            return false;
        }
    }

    public static void load() {
        load(FabricLoader.getInstance().getConfigDir().resolve("mca-age.properties"));
    }

    public static void load(Path file) {
        Properties props = new Properties();
        boolean existed = Files.isRegularFile(file);
        if (existed) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                McaAgeMod.log("Could not read {}: {}", file, e.toString());
            }
        }

        boolean migrated = false;
        int configVersion;
        try {
            configVersion = Integer.parseInt(props.getProperty("config-version", "0").trim());
        } catch (NumberFormatException ignored) {
            configVersion = 0;
        }
        if (configVersion < 4) {
            // 1.0.3 used 8 days/year and 4 pregnancy days. 1.0.4 changes both once, to
            // 6 days/year after adulthood and 3 pregnancy days, then the file is user-owned.
            props.setProperty("days-per-year", "6");
            props.setProperty("pregnancy-days", "3");
            props.remove("baby-days-per-year");
            migrated = true;
        }
        if (configVersion < Integer.parseInt(CONFIG_VERSION)) {
            // Older files are rewritten once so any newly added keys appear with their defaults.
            migrated = true;
        }
        if (props.remove("pregnancy-speed") != null) {
            migrated = true;
        }
        props.setProperty("config-version", CONFIG_VERSION);

        daysPerYear = readInt(props, "days-per-year", daysPerYear, 1, 1000);
        pregnancyDays = readInt(props, "pregnancy-days", pregnancyDays, 0, 60);
        pregnancyIcon = readBool(props, "pregnancy-icon", pregnancyIcon);
        miscarriage = readBool(props, "miscarriage", miscarriage);
        miscarriageChance = readDouble(props, "miscarriage-chance", miscarriageChance, 0.0, 1.0);
        miscarriageRecoveryDays = readInt(props, "miscarriage-recovery-days",
                miscarriageRecoveryDays, 0, 30);
        miscarriageInfertilityAfter = readInt(props, "miscarriage-infertility-after",
                miscarriageInfertilityAfter, 0, 100);
        miscarriageNoticeRadius = readInt(props, "miscarriage-notice-radius",
                miscarriageNoticeRadius, 1, 128);
        prisonEnabled = readBool(props, "prison-enabled", prisonEnabled);
        prisonSlowPenalty = readDouble(props, "prison-slow-penalty",
                prisonSlowPenalty, 0.0, 0.95);
        prisonEscapeDistance = readInt(props, "prison-escape-distance",
                prisonEscapeDistance, 16, 256);
        elderVisuals = readBool(props, "elder-visuals", elderVisuals);
        elderLook = readBool(props, "elder-look", elderLook);

        elderHairStart = readInt(props, "elder-hair-start", elderHairStart, 0, 200);
        elderHairFull = readInt(props, "elder-hair-full", elderHairFull, elderHairStart, 200);
        elderHairThin = readBool(props, "elder-hair-thin", elderHairThin);
        maleShortHair = readBool(props, "male-short-hair", maleShortHair);
        elderHairThinAge = readInt(props, "elder-hair-thin-age", elderHairThinAge, 0, 200);
        elderHairBaldAge = readInt(props, "elder-hair-bald-age", elderHairBaldAge,
                elderHairThinAge, 200);
        elderHairCrownAge = readInt(props, "elder-hair-crown-age", elderHairCrownAge,
                elderHairBaldAge, 200);
        elderHairThinCustom = readBool(props, "elder-hair-thin-custom", elderHairThinCustom);
        elderFemaleHair = readBool(props, "elder-female-hair", elderFemaleHair);
        elderShrinkAge = readInt(props, "elder-shrink-age", elderShrinkAge, 0, 200);
        elderHeightScale = readDouble(props, "elder-height-scale", elderHeightScale, 0.5, 1.0);
        elderLateAge = readInt(props, "elder-late-age", elderLateAge, 0, 200);
        elderLateHeightScale = readDouble(props, "elder-late-height-scale",
                elderLateHeightScale, 0.5, 1.0);
        elderSpeed = readBool(props, "elder-speed", elderSpeed);
        elderNoSprint = readBool(props, "elder-no-sprint", elderNoSprint);
        offlineAgeCatchup = readBool(props, "offline-age-catchup", offlineAgeCatchup);
        offlineAgeCapDays = readInt(props, "offline-age-cap-days", offlineAgeCapDays, 0, 10000);
        discoveryFreeze = readBool(props, "discovery-freeze", discoveryFreeze);
        discoveryRadius = readInt(props, "discovery-radius", discoveryRadius, 8, 64);
        discoveryCheckInterval = readInt(props, "discovery-check-interval",
                discoveryCheckInterval, 20, 100);
        discoveryFreezeChildren = readBool(props, "discovery-freeze-children",
                discoveryFreezeChildren);
        oldSaveDiscovered = readBool(props, "old-save-discovered", oldSaveDiscovered);
        offlineDeathSettlement = readBool(props, "offline-death-settlement",
                offlineDeathSettlement);
        offlineDeathSettlePerTick = readInt(props, "offline-death-settle-per-tick",
                offlineDeathSettlePerTick, 1, 32);
        longOfflineDays = readInt(props, "long-offline-days", longOfflineDays, 0, 3650);
        longOfflineGraceMinDays = readInt(props, "long-offline-grace-min-days",
                longOfflineGraceMinDays, 1, 30);
        longOfflineGraceMaxDays = readInt(props, "long-offline-grace-max-days",
                longOfflineGraceMaxDays, longOfflineGraceMinDays, 60);
        naturalDeathRandomDays = readInt(props, "natural-death-random-days",
                naturalDeathRandomDays, 0, 7);
        crossDimensionObituary = readBool(props, "cross-dimension-obituary",
                crossDimensionObituary);
        calendarHud = readBool(props, "calendar-hud", calendarHud);
        editorShowLifespan = readBool(props, "editor-show-lifespan", editorShowLifespan);

        elderSkinToneStart = readInt(props, "elder-skin-tone-start",
                elderSkinToneStart, 0, 200);
        elderSkinToneFull = readInt(props, "elder-skin-tone-full",
                elderSkinToneFull, elderSkinToneStart, 200);
        elderSkinToneStrength = readDouble(props, "elder-skin-tone-strength",
                elderSkinToneStrength, 0.0, 1.0);
        elderFaceStart = readInt(props, "elder-face-start", elderFaceStart, 0, 200);
        elderFaceMid = readInt(props, "elder-face-mid", elderFaceMid, elderFaceStart, 200);
        elderFaceLate = readInt(props, "elder-face-late", elderFaceLate, elderFaceMid, 200);
        elderClothesFadeStart = readInt(props, "elder-clothes-fade-start",
                elderClothesFadeStart, 0, 200);
        elderClothesFadeStrength = readDouble(props, "elder-clothes-fade-strength",
                elderClothesFadeStrength, 0.0, 1.0);

        elderPitch = readBool(props, "elder-pitch", elderPitch);
        elderPitchStart = readInt(props, "elder-pitch-start", elderPitchStart, 0, 200);
        elderPitchFull = readInt(props, "elder-pitch-full", elderPitchFull, elderPitchStart, 200);
        elderPitchMin = readDouble(props, "elder-pitch-min", elderPitchMin, 0.5, 1.0);

        showAge = readBool(props, "show-age", showAge);
        ageTextX = readInt(props, "age-text-x", ageTextX, 0, 500);
        ageTextY = readInt(props, "age-text-y", ageTextY, 0, 500);
        babyFeeding = readBool(props, "baby-feeding", babyFeeding);
        // warning strings only cover states 1..3; clamp so a hand-edited file cannot ask for a
        // translation key that does not exist.
        babyStarveDays = readInt(props, "baby-starve-days", babyStarveDays, 1, 3);
        babyFeedHeartsMin = readInt(props, "baby-feed-hearts-min", babyFeedHeartsMin, 0, 100);
        babyFeedHeartsMax = readInt(props, "baby-feed-hearts-max", babyFeedHeartsMax,
                babyFeedHeartsMin, 100);
        babyMilkReturnsBucket = readBool(props, "baby-milk-returns-bucket", babyMilkReturnsBucket);
        babyQuickFeed = readBool(props, "baby-quick-feed", babyQuickFeed);
        babyNotices = readBool(props, "baby-notices", babyNotices);
        babyNoticeRadius = readInt(props, "baby-notice-radius", babyNoticeRadius, 1, 128);
        babyDigest = readBool(props, "baby-digest", babyDigest);
        babyNursing = readBool(props, "baby-nursing", babyNursing);
        babyNurseChance = readDouble(props, "baby-nurse-chance", babyNurseChance, 0.0, 1.0);
        babyNurseRadius = readInt(props, "baby-nurse-radius", babyNurseRadius, 1, 128);
        babyStarveAnnounce = readBool(props, "baby-starve-announce", babyStarveAnnounce);
        babyWallGuard = readBool(props, "baby-wall-guard", babyWallGuard);
        babyNurseSpeedPenalty = readDouble(props, "baby-nurse-speed-penalty",
                babyNurseSpeedPenalty, 0.0, 0.5);
        maxEditableAge = readInt(props, "max-editable-age", maxEditableAge, 1, 100);
        marriageAgeMale = readInt(props, "marriage-age-male", marriageAgeMale, 1, 100);
        marriageAgeFemale = readInt(props, "marriage-age-female", marriageAgeFemale, 1, 100);
        romanceMaxAgeGap = readInt(props, "romance-max-age-gap", romanceMaxAgeGap, 0, 100);
        lineageMarriageDepth = readInt(props, "lineage-marriage-depth",
                lineageMarriageDepth, 1, 6);
        chineseNamesMode = readMode(props, "chinese-names", chineseNamesMode);

        // Obsolete keys are deleted once; mark the file for rewrite even when its version was
        // already current so hand-edited leftovers do not survive forever.
        String[] obsolete = {
                "school-enabled", "kindergarten-enabled", "education-enabled",
                "elder-hunch-start", "elder-hunch-full", "elder-hunch-degrees",
                "elder-slowdown", "elder-late-slowdown"
        };
        for (String key : obsolete) {
            if (props.remove(key) != null) {
                migrated = true;
            }
        }

        if (!existed || migrated) {
            save(file, props);
        }
    }

    private static void save(Path file, Properties props) {
        try {
            writeAtomically(file, props);
        } catch (IOException e) {
            McaAgeMod.log("Could not write {}: {}", file, e.toString());
        }
    }

    /** Write through a sibling temp file so a crash cannot leave a truncated config behind. */
    private static void writeAtomically(Path file, Properties props) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temporary)) {
                props.store(out, FILE_HEADER);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailure) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // Keep the original error; the temp file is harmless and will be overwritten.
            }
            throw e;
        }
    }

    private static int readInt(Properties props, String key, int fallback, int min, int max) {
        int value = fallback;
        String raw = props.getProperty(key);
        if (raw != null) {
            try {
                value = Integer.parseInt(raw.trim());
            } catch (NumberFormatException ignored) {
                // keep the default
            }
        }
        value = Math.max(min, Math.min(max, value));
        props.setProperty(key, Integer.toString(value));
        return value;
    }

    private static double readDouble(Properties props, String key, double fallback,
                                     double min, double max) {
        double value = Double.isFinite(fallback) ? fallback : min;
        String raw = props.getProperty(key);
        if (raw != null) {
            try {
                double parsed = Double.parseDouble(raw.trim());
                // "NaN" and "Infinity" parse successfully but poison every later clamp.
                if (Double.isFinite(parsed)) {
                    value = parsed;
                }
            } catch (NumberFormatException ignored) {
                // keep the default
            }
        }
        value = Math.max(min, Math.min(max, value));
        props.setProperty(key, Double.toString(value));
        return value;
    }

    private static boolean readBool(Properties props, String key, boolean fallback) {
        boolean value = fallback;
        String raw = props.getProperty(key);
        if (raw != null) {
            String trimmed = raw.trim();
            if ("true".equalsIgnoreCase(trimmed)) {
                value = true;
            } else if ("false".equalsIgnoreCase(trimmed)) {
                value = false;
            }
        }
        props.setProperty(key, Boolean.toString(value));
        return value;
    }

    private static String readMode(Properties props, String key, String fallback) {
        String value = fallback;
        String raw = props.getProperty(key);
        if (raw != null) {
            String trimmed = raw.trim().toLowerCase(Locale.ROOT);
            if (trimmed.equals("auto") || trimmed.equals("chinese") || trimmed.equals("english")) {
                value = trimmed;
            }
        }
        props.setProperty(key, value);
        return value;
    }
}

