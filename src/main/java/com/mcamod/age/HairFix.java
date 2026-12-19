package com.mcamod.age;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.resources.HairStyleList;
import net.conczin.mca.resources.data.skin.HairStyle;
import net.minecraft.world.entity.Entity;

/**
 * Male short-hair policy.
 *
 * <p>MCA 8.2's neutral pool still contains medium, long and test layered styles, so a male can
 * roll waist-length hair. The policy only replaces the random pick; hair selected by a player in
 * the editor or the skin library is left alone.</p>
 */
public final class HairFix {
    /**
     * Policy revision stored per villager. Raising it makes existing saves run the long-hair check
     * once more instead of trusting the old one-shot flag forever.
     */
    public static final int HAIR_REV = 6;

    private static final String LONG_WHOLE_STYLE = "skins/hair/male/20";
    private static final String LAYERED_PREFIX = "hair_style/layered/";
    private static final String LAYERED_SHEET_PREFIX = "skins/layered_hair/";

    /**
     * The only layered styles whose texture set stops at the scalp. Every other entry, including
     * the ones MCA calls {@code short_1}, ships a front or back sheet that hangs down the chest.
     */
    private static final String[] HEAD_ONLY_LAYERED = {
            "mca:hair_style/layered/short_3",
            "mca:hair_style/layered/short_5"
    };

    /**
     * 8.2.2 moved the blank sheet to the shared neutral folder and keeps the old per-gender names
     * only in old saves. The old ids are still recognised so a not-yet-migrated save is repaired
     * too.
     */
    private static final String BLANK_NEUTRAL = "mca:skins/hair/neutral/19.png";
    private static final String BLANK_MALE = "mca:skins/hair/male/19.png";
    private static final String BLANK_FEMALE = "mca:skins/hair/female/19.png";

    private static final String LEGACY_MALE_SHORT = "mca:skins/hair/male/5.png";
    private static final String LEGACY_FEMALE_SHORT = "mca:skins/hair/female/7.png";
    private static final String NEUTRAL_SHORT = "mca:skins/hair/neutral/7.png";

    /** Native short cuts used when a blank sheet has to be replaced. */
    private static final String[] SHORT_FEMALE_STYLES = {
            "mca:skins/hair/female/3.png",
            "mca:skins/hair/neutral/7.png",
            "mca:skins/hair/female/8.png",
            "mca:skins/hair/female/9.png",
            "mca:skins/hair/female/10.png",
            "mca:skins/hair/female/11.png",
            "mca:skins/hair/female/26.png",
            "mca:skins/hair/female/27.png",
            "mca:skins/hair/female/34.png",
            "mca:skins/hair/female/37.png",
            "mca:skins/hair/female/39.png"
    };

    /**
     * Native styles that are clearly short. New 8.2 neutral short layers are included so male
     * villagers can use the new layered hair system instead of being limited to the old sheets.
     */
    private static final String[] SHORT_MALE_STYLES = {
            "mca:skins/hair/male/0.png",
            "mca:skins/hair/male/1.png",
            "mca:skins/hair/male/2.png",
            "mca:skins/hair/male/3.png",
            "mca:skins/hair/male/4.png",
            "mca:skins/hair/neutral/7.png",
            "mca:skins/hair/male/6.png",
            "mca:skins/hair/male/7.png",
            "mca:skins/hair/male/8.png",
            "mca:skins/hair/male/9.png",
            "mca:skins/hair/male/10.png",
            "mca:skins/hair/male/11.png",
            "mca:skins/hair/male/12.png",
            "mca:skins/hair/male/13.png",
            "mca:skins/hair/male/14.png",
            "mca:skins/hair/male/17.png",
            "mca:skins/hair/male/18.png",
            "mca:skins/hair/male/21.png",
            "mca:skins/hair/male/22.png",
            "mca:skins/hair/male/23.png",
            "mca:skins/hair/male/30.png",
            "mca:skins/hair/male/31.png",
            "mca:skins/hair/male/32.png",
            "mca:hair_style/layered/short_3",
            "mca:hair_style/layered/short_5"
    };

    private HairFix() {
    }

    /** True for the transparent sheets MCA hands out at random or keeps in old saves. */
    public static boolean isBlank(String id) {
        String sheet = clean(id);
        return BLANK_NEUTRAL.equals(sheet) || BLANK_MALE.equals(sheet) || BLANK_FEMALE.equals(sheet);
    }

    /** Maps the hair-sheet ids removed in 8.2.2 to their neutral replacements. */
    public static String normalizeLegacy(String id) {
        String sheet = clean(id);
        if (LEGACY_MALE_SHORT.equals(sheet) || LEGACY_FEMALE_SHORT.equals(sheet)) {
            return NEUTRAL_SHORT;
        }
        if (BLANK_MALE.equals(sheet) || BLANK_FEMALE.equals(sheet)) {
            return BLANK_NEUTRAL;
        }
        return sheet;
    }

    /** True for the elder sheets this mod ships inside MCA's own namespace. */
    public static boolean isElderSheet(String id) {
        String sheet = clean(id);
        return sheet.startsWith("mca:skins/hair/male/elder_")
                || sheet.startsWith("mca-age:skins/hair/male/elder_");
    }

    /**
     * Gives a normal short cut to a villager stuck on an elder sheet or a blank sheet.
     *
     * <p>Saves written before the original-hair snapshot existed cannot restore what a villager
     * wore, and a gender flip invalidates the snapshot. Both used to leave the elder sheet on a
     * villager who is no longer old, which reads as a bald young villager.</p>
     */
    public static boolean restoreYouthful(VillagerLike<?> villager) {
        if (villager == null || villager.getGenetics() == null) {
            return false;
        }
        Entity entity = villager.asEntity();
        if (entity == null) {
            // Data-only wrapper with no entity behind it yet; nothing to rewrite.
            return false;
        }
        String style = clean(villager.getHairStyleId());
        String base = clean(villager.getHairBase());
        if (!isElderSheet(style) && !isElderSheet(base) && !isBlank(style) && !isBlank(base)) {
            return false;
        }

        Gender gender = villager.getGenetics().getGender();
        int seed = Math.floorMod(entity.getUUID().hashCode(), 1024);
        String replacement = gender == Gender.FEMALE
                ? SHORT_FEMALE_STYLES[Math.floorMod(seed, SHORT_FEMALE_STYLES.length)]
                : shortMaleStyle(seed);
        applySheet(villager, replacement);
        McaAgeMod.log("{} wore a hair sheet that does not fit their age ({}/{}), switched to {}",
                entity.getName().getString(), style, base, replacement);
        return true;
    }

    private static boolean applySheet(VillagerLike<?> villager, String replacement) {
        villager.clearLayeredHair();
        HairStyleList list = HairStyleList.getInstance();
        HairStyle target = list == null ? null : list.get(replacement);
        if (target != null) {
            villager.setHairStyle(target);
        } else {
            villager.setHairStyleId(replacement);
        }
        return true;
    }

    /**
     * Replaces a blank sheet on any villager, whatever the age. Runs before the long-hair policy so
     * a freshly spawned villager never keeps the bald roll, and old saves are repaired the first
     * time the villager is ticked.
     */
    public static boolean repairBlank(VillagerLike<?> villager) {
        if (villager == null || villager.getGenetics() == null) {
            return false;
        }
        // Elder hair deliberately uses male/19.png as its "no extra style" sentinel. Treating
        // that sentinel as a blank roll would replace the claimed elder sheet every slow tick,
        // which flickers the head and keeps re-sending hair data. Claimed hair is owned by
        // ElderHairThin, not by the blank-sheet repair.
        if (villager instanceof ElderHairAccess claim
                && !clean(claim.mcaage$elderHair()).isEmpty()) {
            return false;
        }
        String style = clean(villager.getHairStyleId());
        String base = clean(villager.getHairBase());
        String hair = clean(villager.getHair());
        // Old saves reach this point before ElderHairThin has written a claim. An elder sheet is
        // never a blank roll: it may be the transparent near-bald sheet or a retired 1.0.0 sheet.
        // Leaving it to ElderHairThin avoids one visible short-hair flicker on first load.
        if (isElderSheet(base) || isElderSheet(style)) {
            return false;
        }
        if (!isBlank(style) && !isBlank(base) && !isBlank(hair)) {
            return false;
        }

        var entity = villager.asEntity();
        if (entity == null) {
            return false;
        }
        Gender gender = villager.getGenetics().getGender();
        int seed = Math.floorMod(entity.getUUID().hashCode(), 1024);
        String replacement = gender == Gender.FEMALE
                ? SHORT_FEMALE_STYLES[Math.floorMod(seed, SHORT_FEMALE_STYLES.length)]
                : shortMaleStyle(seed);
        applySheet(villager, replacement);
        McaAgeMod.log("{} had a blank hair sheet ({}/{}/{}), switched to {}",
                entity.getName().getString(), hair, style, base, replacement);
        return true;
    }

    /** True for styles that draw hair over the body instead of only on the head. */
    public static boolean isLongStyle(String style) {
        if (style == null || style.isEmpty()) {
            return false;
        }
        return style.contains(LONG_WHOLE_STYLE)
                || style.contains(LAYERED_PREFIX + "medium_")
                || style.contains(LAYERED_PREFIX + "long_")
                || style.contains(LAYERED_PREFIX + "test_");
    }

    /** Full identifier of a short male style, chosen by a stable number. */
    public static String shortMaleStyle(int seed) {
        int index = Math.floorMod(seed, SHORT_MALE_STYLES.length);
        return SHORT_MALE_STYLES[index];
    }

    /** True for layered styles whose sheets stop at the scalp. */
    public static boolean isHeadOnlyLayered(String id) {
        String style = clean(id);
        for (String allowed : HEAD_ONLY_LAYERED) {
            if (allowed.equals(style)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Fixes a male villager that already has long hair. Custom hair from the skin library is
     * deliberately skipped, and the caller only runs this once per save so a player can later
     * choose a different style without the mod overriding it.
     *
     * <p>A long male cut is not only the legacy whole sheet: MCA's layered "short" styles also
     * carry a front sheet that reaches the chest, and random layered picks can add a back sheet
     * behind the shoulders. Both are replaced with a style that stops at the scalp.</p>
     */
    public static boolean apply(VillagerLike<?> villager) {
        if (villager == null || !ElderConfig.maleShortHair) {
            return false;
        }
        Entity entity = villager.asEntity();
        if (entity == null) {
            return false;
        }
        repairBlank(villager);
        if (villager.getGenetics() == null
                || villager.getGenetics().getGender() != Gender.MALE) {
            return false;
        }

        String style = clean(villager.getHairStyleId());
        String base = clean(villager.getHairBase());
        if (!isNative(style) || !isNative(base)) {
            return false;
        }

        String front = clean(villager.getHairFront());
        String back = clean(villager.getHairBack());
        boolean layeredWithSideHair = style.startsWith("mca:" + LAYERED_PREFIX)
                && !isHeadOnlyLayered(style)
                && (!front.isEmpty() || !back.isEmpty());
        if (!isLongStyle(style) && !isLongStyle(base) && !layeredWithSideHair) {
            return false;
        }

        String replacement = shortMaleStyle(entity.getUUID().hashCode());
        villager.clearLayeredHair();
        HairStyleList list = HairStyleList.getInstance();
        HairStyle target = list == null ? null : list.get(replacement);
        if (target != null) {
            villager.setHairStyle(target);
        } else {
            villager.setHairStyleId(replacement);
        }
        McaAgeMod.log("{} wore a long male cut ({}, front={}, back={}), switched to {}",
                entity.getName().getString(), style, front, back, replacement);
        return true;
    }

    private static boolean isNative(String id) {
        return id.isEmpty()
                || id.startsWith("mca:skins/hair/")
                || id.startsWith("mca:" + LAYERED_SHEET_PREFIX)
                || id.startsWith("mca:hair_style/");
    }

    private static String clean(String value) {
        return value == null ? "" : value;
    }
}
