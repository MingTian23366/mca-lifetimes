package com.mcamod.age;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.resources.data.skin.LayeredHair;

import java.util.Objects;

/**
 * The seven hair fields a villager wore before the elder style was applied.
 *
 * <p>MCA 8.2 records hair as a style plus five independent layers. The editor can clear an
 * unknown style but keeps known layer identifiers, so the original has to be stored separately
 * instead of being reconstructed from the current style id.</p>
 */
public record OriginalHair(String hair, String style, String base, String bangs, String back,
                           String front, String extra) {

    public static OriginalHair capture(VillagerLike<?> villager) {
        return new OriginalHair(clean(villager.getHair()), clean(villager.getHairStyleId()),
                clean(villager.getHairBase()), clean(villager.getHairBangs()),
                clean(villager.getHairBack()), clean(villager.getHairFront()),
                clean(villager.getHairExtra()));
    }

    public boolean matches(VillagerLike<?> villager) {
        return equals(capture(villager));
    }

    /**
     * True when the five layered sheets still match, ignoring a HairStyle sentinel that MCA 8.2.2
     * cleared during editor normalization.
     */
    public boolean sameHairLayers(VillagerLike<?> villager) {
        return Objects.equals(HairFix.normalizeLegacy(clean(this.base)),
                        HairFix.normalizeLegacy(clean(villager.getHairBase())))
                && Objects.equals(HairFix.normalizeLegacy(clean(this.bangs)),
                        HairFix.normalizeLegacy(clean(villager.getHairBangs())))
                && Objects.equals(HairFix.normalizeLegacy(clean(this.back)),
                        HairFix.normalizeLegacy(clean(villager.getHairBack())))
                && Objects.equals(HairFix.normalizeLegacy(clean(this.front)),
                        HairFix.normalizeLegacy(clean(villager.getHairFront())))
                && Objects.equals(HairFix.normalizeLegacy(clean(this.extra)),
                        HairFix.normalizeLegacy(clean(villager.getHairExtra())));
    }

    public void apply(VillagerLike<?> villager) {
        String style = HairFix.normalizeLegacy(clean(this.style));
        String hair = HairFix.normalizeLegacy(clean(this.hair));
        if (style.isEmpty() && !hair.isEmpty()) {
            // Legacy saves can have a HAIR path without a HAIR_STYLE. Setting HAIR keeps the
            // visible hair; MCA's 8.2 migration will move it to BASE on the next load.
            villager.setHair(hair);
        } else {
            villager.setHairStyleId(style);
        }
        villager.clearLayeredHair();
        setLayer(villager, LayeredHair.Category.BASE, this.base);
        setLayer(villager, LayeredHair.Category.BANGS, this.bangs);
        setLayer(villager, LayeredHair.Category.BACK, this.back);
        setLayer(villager, LayeredHair.Category.FRONT, this.front);
        setLayer(villager, LayeredHair.Category.EXTRA, this.extra);
    }

    /** The sheet MCA actually draws when this snapshot is worn. */
    public String worn() {
        return HairFix.normalizeLegacy(clean(this.base).isEmpty() ? clean(this.style) : clean(this.base));
    }

    private static void setLayer(VillagerLike<?> villager, LayeredHair.Category category,
                                 String value) {
        String layer = HairFix.normalizeLegacy(clean(value));
        if (!layer.isEmpty()) {
            villager.setLayeredHair(category, layer);
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value;
    }
}
