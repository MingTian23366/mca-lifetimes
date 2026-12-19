package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.Gender;

/**
 * Elder hairstyles assembled from MCA 8.2's own male short-hair sheets.
 *
 * <p>Male ageing is a one-way hairline process. A stable tendency score decides whether a man
 * enters the elder pool at 80, 85 or 90; the score never changes, so a man cannot become bald and
 * then grow a full head of hair again. Within the pool the seven sheets are ordered by severity,
 * and a later age band may only keep or worsen the current stage.</p>
 *
 * <p>The seven textures are alpha-subtractions of MCA male sheets 0, 1, 2, 5 and 17. They are not
 * new drawings: the original UV layout, hair flow and pixel edges are kept, and only hair pixels
 * are removed. Female elders never go bald; they keep the existing 40/80/90 short-hair policy.</p>
 */
public final class ElderHairThin {

    private static final String MALE = "mca:skins/hair/male/";
    private static final String FEMALE = "mca:skins/hair/female/";
    private static final String NEUTRAL = "mca:skins/hair/neutral/";

    /** 1.1.6 and older shipped the sheets under our own namespace, which MCA 8.2 rejects. */
    private static final String LEGACY_OWN = "mca-age:skins/hair/male/";

    /** Chance of entering the elder pool, not the chance of becoming completely bald. */
    private static final int MALE_CHANCE_80 = 40;
    private static final int MALE_CHANCE_85 = 80;
    private static final int MALE_CHANCE_90 = 90;

    private static ElderHairStyle own(String key, String file) {
        return style(key, MALE + file + ".png", "", "", "", "");
    }

    /**
     * Sheets that older versions applied and that are no longer in the seven-sheet pool. They are
     * still recognised so old saves are replaced instead of being treated as player custom hair.
     */
    private static final String[] RETIRED = {
            "elder_recede_soft.png", "elder_recede_side.png", "elder_combover.png",
            "elder_side_tuft.png", "elder_back_band.png", "elder_side_island.png",
            "elder_crown_stubble.png", "elder_horseshoe_thin.png", "elder_sparse_all.png",
            "elder_bald_stubble.png", "elder_bald_recede.png", "elder_bald_mshape.png",
            "elder_bald_crown.png", "elder_bald_patch.png", "elder_bald_ring.png"
    };

    private static final ElderHairStyle FULL_WHITE = own("male_full_white", "elder_full_white");
    private static final ElderHairStyle FRINGE_SHORT = own("male_fringe_short", "elder_fringe_short");
    private static final ElderHairStyle WIDOW_PEAK = own("male_widow_peak", "elder_widow_peak");
    private static final ElderHairStyle M_SHAPE = own("male_m_shape", "elder_m_shape");
    private static final ElderHairStyle TOP_PATCH = own("male_top_patch", "elder_top_patch");
    private static final ElderHairStyle HORSESHOE = own("male_horseshoe_thick", "elder_horseshoe_thick");
    private static final ElderHairStyle NEAR_BALD = own("male_near_bald", "elder_near_bald");

    /**
     * Severity is monotonic: 0 is a full white head, 6 is almost bare. The weights are used inside
     * the pool only; the 40/80/90 entry chance is applied before a pool is selected.
     */
    private static final MaleStyle[] MALE_STYLES = {
            new MaleStyle(FULL_WHITE, 0, 20, 12, 8),
            new MaleStyle(FRINGE_SHORT, 1, 20, 12, 8),
            new MaleStyle(WIDOW_PEAK, 2, 20, 12, 8),
            new MaleStyle(M_SHAPE, 3, 20, 12, 8),
            new MaleStyle(TOP_PATCH, 4, 20, 12, 8),
            new MaleStyle(HORSESHOE, 5, 0, 20, 30),
            new MaleStyle(NEAR_BALD, 6, 0, 20, 30)
    };

    /** MCA's own short female sheets; 19 is transparent and deliberately absent. */
    private static final String[] FEMALE_SHORT = {
            FEMALE + "3.png", NEUTRAL + "7.png", FEMALE + "8.png", FEMALE + "9.png",
            FEMALE + "10.png", FEMALE + "11.png", FEMALE + "26.png", FEMALE + "27.png",
            FEMALE + "34.png", FEMALE + "37.png", FEMALE + "39.png"
    };

    private ElderHairThin() {
    }

    public static boolean refresh(VillagerEntityMCA villager, int years, boolean grownUp) {
        if (villager == null) {
            return false;
        }
        ElderHairAccess access = access(villager);
        String claim = access.mcaage$elderHair();
        if (access.mcaage$hairOptOut()) {
            // A player-edited haircut wins until they deliberately choose one of our elder sheets.
            if (!HairFix.isElderSheet(clean(villager.getHairBase()))
                    && !HairFix.isElderSheet(clean(villager.getHairStyleId()))) {
                if (!claim.isEmpty()) {
                    access.mcaage$setElderHair("");
                    access.mcaage$setOriginalHair(null);
                }
                return false;
            }
            access.mcaage$setHairOptOut(false);
        }
        ElderHairStyle target = targetFor(villager, years, grownUp, claim);
        OriginalHair original = access.mcaage$originalHair();

        if (target == null) {
            if (claim.isEmpty()) {
                // Old saves can carry one of our sheets without a claim. A man who should keep his
                // own hair must not be left wearing an elder sheet just because the claim is empty.
                if (HairFix.isElderSheet(clean(villager.getHairBase()))
                        || HairFix.isElderSheet(clean(villager.getHairStyleId()))) {
                    if (original != null && !wrongGender(villager, original.worn())
                            && !HairFix.isElderSheet(original.worn())
                            && !original.matches(villager)) {
                        original.apply(villager);
                        access.mcaage$setOriginalHair(null);
                    } else {
                        HairFix.restoreYouthful(villager);
                    }
                    return true;
                }
                if (original != null && wrongGender(villager, original.worn())) {
                    access.mcaage$setOriginalHair(null);
                }
                if (!grownUp || years < ElderConfig.elderHairThinAge) {
                    HairFix.restoreYouthful(villager);
                }
                return false;
            }
            boolean restored = false;
            if (original != null && !wrongGender(villager, original.worn())
                    && !HairFix.isElderSheet(original.worn())
                    && !original.matches(villager)) {
                original.apply(villager);
                restored = true;
                McaAgeMod.log("{} hair restored to {} at {} years",
                        villager.getName().getString(), original.worn(), years);
            }
            access.mcaage$setElderHair("");
            access.mcaage$setOriginalHair(null);
            if (!restored) {
                HairFix.restoreYouthful(villager);
            }
            return true;
        }

        if (isCustomHair(villager) && !ElderConfig.elderHairThinCustom) {
            if (!claim.isEmpty()) {
                // A player changed the hair while old: stop claiming it instead of fighting the edit.
                access.mcaage$setElderHair("");
                access.mcaage$setOriginalHair(null);
            }
            return false;
        }

        if (target.matches(villager)) {
            if (!target.key().equals(claim)) {
                access.mcaage$setElderHair(target.key());
            }
            return false;
        }

        if (original == null || wrongGender(villager, original.worn())
                || HairFix.isElderSheet(original.worn())) {
            OriginalHair captured = OriginalHair.capture(villager);
            // A villager already wearing an elder sheet has no usable snapshot: storing that sheet
            // would "restore" him to a bald head once he is young again.
            original = HairFix.isElderSheet(captured.worn()) ? null : captured;
            access.mcaage$setOriginalHair(original);
        }
        target.apply(villager);
        access.mcaage$setElderHair(target.key());
        McaAgeMod.log("{} hair set to {} at {} years (base={}, style='{}', back={})",
                villager.getName().getString(), target.key(), years,
                villager.getHairBase(), villager.getHairStyleId(), villager.getHairBack());
        return true;
    }

    /** True when this mod currently owns the villager's head. */
    public static boolean hasClaim(VillagerEntityMCA villager) {
        return villager != null && !access(villager).mcaage$elderHair().isEmpty();
    }

    private static ElderHairStyle targetFor(VillagerEntityMCA villager, int years,
                                            boolean grownUp, String claim) {
        if (!grownUp || !ElderConfig.elderLook || !ElderConfig.elderHairThin
                || years < ElderConfig.elderHairThinAge) {
            return null;
        }
        if (villager.getGenetics() == null) {
            return null;
        }

        Gender gender = villager.getGenetics().getGender();
        int hash = villager.getUUID().hashCode() ^ (years * 0x9E3779B9);

        if (gender == Gender.FEMALE) {
            return femaleTarget(villager, years, hash, clean(villager.getHairBase()), claim);
        }
        if (gender == Gender.MALE) {
            return maleTarget(villager, years, claim);
        }
        return null;
    }

    private static ElderHairStyle maleTarget(VillagerEntityMCA villager, int years, String claim) {
        int band = maleBand(years);
        // 1.0.0 saves have no claim and still wear the retired elder_bald_* sheets. Adopting the
        // stage already on their head keeps the one-way rule; re-rolling the band chance here
        // would give a formerly bald man his hair back on the first load.
        if (claim.isEmpty()) {
            int worn = severityOf(clean(villager.getHairBase()));
            if (worn < 0) {
                worn = severityOf(clean(villager.getHairStyleId()));
            }
            if (worn < 0 && isEmptySheet(clean(villager.getHairBase()))) {
                worn = 6;
            }
            if (worn >= 0) {
                return styleAtSeverity(worn);
            }
            int tendency = Math.floorMod(villager.getUUID().hashCode(), 100);
            if (tendency >= maleChance(band)) {
                return null;
            }
        }

        // A claim means the entry roll already succeeded (or was inherited from 1.0.0), so the
        // chance is not evaluated again. Otherwise an inherited claim could be cleared on the
        // very next refresh when the UUID happens to sit outside the band chance.
        int minSeverity = currentSeverity(villager, claim);
        int seed = villager.getUUID().hashCode()
                ^ (band * 0x9E3779B9)
                ^ 0x165667B1;
        ElderHairStyle picked = pickMale(band, seed, 0);
        // The band roll must stay stable for as long as the man is in that band. Using the
        // current severity as the picker's lower bound made a 90-year-old climb one stage on
        // every refresh until he reached near-bald. Pick from the whole band once, then only
        // enforce the one-way rule against the stage he already has.
        if (picked == null || severityOf(picked.key()) < minSeverity) {
            return styleAtSeverity(minSeverity);
        }
        return picked;
    }

    private static int maleBand(int years) {
        if (years >= ElderConfig.elderHairCrownAge) {
            return 2;
        }
        if (years >= ElderConfig.elderHairBaldAge) {
            return 1;
        }
        return 0;
    }

    private static int maleChance(int band) {
        if (band >= 2) {
            return MALE_CHANCE_90;
        }
        if (band == 1) {
            return MALE_CHANCE_85;
        }
        return MALE_CHANCE_80;
    }

    private static int currentSeverity(VillagerEntityMCA villager, String claim) {
        int severity = severityOf(claim);
        if (severity < 0) {
            severity = severityOf(clean(villager.getHairBase()));
        }
        if (severity < 0) {
            severity = severityOf(clean(villager.getHairStyleId()));
        }
        return Math.max(0, severity);
    }

    private static ElderHairStyle styleAtSeverity(int severity) {
        for (MaleStyle style : MALE_STYLES) {
            if (style.severity() == severity) {
                return style.style();
            }
        }
        return NEAR_BALD;
    }

    private static ElderHairStyle pickMale(int band, int seed, int minSeverity) {
        int total = 0;
        for (MaleStyle style : MALE_STYLES) {
            if (style.severity() >= minSeverity) {
                total += style.weight(band);
            }
        }
        if (total <= 0) {
            return NEAR_BALD;
        }

        int roll = Math.floorMod(seed, total);
        for (MaleStyle style : MALE_STYLES) {
            if (style.severity() < minSeverity) {
                continue;
            }
            int weight = style.weight(band);
            if (roll < weight) {
                return style.style();
            }
            roll -= weight;
        }
        return NEAR_BALD;
    }

    private static int severityOf(String id) {
        String sheet = clean(id);
        if (sheet.isEmpty()) {
            return -1;
        }
        for (MaleStyle style : MALE_STYLES) {
            if (style.style().key().equals(sheet)) {
                return style.severity();
            }
        }
        if (sheet.endsWith("elder_bald_stubble.png")) {
            return 0;
        }
        if (sheet.endsWith("elder_bald_recede.png")) {
            return 1;
        }
        if (sheet.endsWith("elder_bald_mshape.png")) {
            return 2;
        }
        if (sheet.endsWith("elder_bald_crown.png")) {
            return 3;
        }
        if (sheet.endsWith("elder_bald_patch.png")) {
            return 4;
        }
        if (sheet.endsWith("elder_bald_ring.png")) {
            return 5;
        }
        if (sheet.endsWith("elder_full_white.png")) {
            return 0;
        }
        if (sheet.endsWith("elder_fringe_short.png") || sheet.endsWith("elder_recede_soft.png")) {
            return 1;
        }
        if (sheet.endsWith("elder_widow_peak.png") || sheet.endsWith("elder_recede_side.png")) {
            return 2;
        }
        if (sheet.endsWith("elder_m_shape.png") || sheet.endsWith("elder_combover.png")) {
            return 3;
        }
        if (sheet.endsWith("elder_top_patch.png") || sheet.endsWith("elder_crown_stubble.png")) {
            return 4;
        }
        if (sheet.endsWith("elder_horseshoe_thick.png")
                || sheet.endsWith("elder_horseshoe_thin.png")
                || sheet.endsWith("elder_back_band.png")
                || sheet.endsWith("elder_side_island.png")
                || sheet.endsWith("elder_side_tuft.png")) {
            return 5;
        }
        if (sheet.endsWith("elder_near_bald.png") || sheet.endsWith("elder_sparse_all.png")) {
            return 6;
        }
        return -1;
    }

    private static ElderHairStyle femaleTarget(VillagerEntityMCA villager, int years, int hash,
                                               String base, String claim) {
        if (!ElderConfig.elderFemaleHair) {
            return null;
        }
        // Stale claim from a male sheet (editor gender flip) or a transparent sheet must not
        // survive: give her a plain short native cut instead of a bald head.
        boolean stale = base.startsWith(MALE) || base.startsWith(LEGACY_OWN) || isEmptySheet(base);
        if (!claim.isEmpty() && !stale) {
            // A claimed short cut must stay on her head. Re-rolling the yearly hash even with a
            // live claim used to restore her old hair for a year and cut it again the next year.
            return style("female_short", base, "", "", "", "");
        }
        int percent;
        if (years >= ElderConfig.elderHairCrownAge) {
            percent = 90;
        } else if (years >= ElderConfig.elderHairBaldAge) {
            percent = 80;
        } else {
            percent = 40;
        }
        if (!stale && Math.floorMod(hash, 100) >= percent) {
            // Keep whatever the villager already wears; only the colour is aged.
            return null;
        }
        String sheet = FEMALE_SHORT[Math.floorMod(hash, FEMALE_SHORT.length)];
        return style("female_short", sheet, "", "", "", "");
    }

    /** A hair snapshot taken before an editor gender flip must never be restored. */
    private static boolean wrongGender(VillagerEntityMCA villager, String sheet) {
        if (villager.getGenetics() == null) {
            return false;
        }
        Gender gender = villager.getGenetics().getGender();
        String id = clean(sheet);
        if (gender == Gender.FEMALE) {
            return id.startsWith(MALE);
        }
        if (gender == Gender.MALE) {
            return id.startsWith(FEMALE);
        }
        return false;
    }

    /** 8.2 ships male/19.png and female/19.png as fully transparent sheets. */
    private static boolean isEmptySheet(String id) {
        String sheet = clean(id);
        return sheet.endsWith("/19.png") || sheet.endsWith("/19.PNG");
    }

    private static ElderHairStyle style(String key, String base) {
        return new ElderHairStyle(key, base, "", "", "", "");
    }

    private static boolean isCustomHair(VillagerEntityMCA villager) {
        String style = clean(villager.getHairStyleId());
        String base = clean(villager.getHairBase());
        if (base.startsWith(LEGACY_OWN) || isRetired(base) || isRetired(style)) {
            // A sheet we no longer ship: treat it as ours so the next refresh re-picks.
            return false;
        }
        return (!style.isEmpty() && !isNative(style))
                || (!base.isEmpty() && !isNative(base));
    }

    /** A retired sheet is still referenced by old saves; it must be replaced, not kept. */
    private static boolean isRetired(String id) {
        String sheet = clean(id);
        if (sheet.isEmpty()) {
            return false;
        }
        for (String retired : RETIRED) {
            if (sheet.endsWith(retired)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNative(String id) {
        return id.startsWith(MALE)
                || id.startsWith(FEMALE)
                || id.startsWith(NEUTRAL)
                || id.startsWith("mca:skins/layered_hair/")
                || id.startsWith("mca:hair_style/");
    }

    private static ElderHairAccess access(VillagerEntityMCA villager) {
        return (ElderHairAccess) (Object) villager;
    }

    private static ElderHairStyle style(String key, String base, String bangs, String back,
                                        String front, String extra) {
        return new ElderHairStyle(key, base, bangs, back, front, extra);
    }

    private static String clean(String value) {
        return value == null ? "" : value;
    }

    private record MaleStyle(ElderHairStyle style, int severity, int weight80, int weight85,
                             int weight90) {
        int weight(int band) {
            if (band >= 2) {
                return weight90;
            }
            if (band == 1) {
                return weight85;
            }
            return weight80;
        }
    }
}