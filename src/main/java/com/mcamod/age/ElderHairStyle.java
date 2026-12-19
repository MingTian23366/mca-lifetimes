package com.mcamod.age;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.resources.data.skin.LayeredHair;

import java.util.Objects;

/**
 * One elder hairstyle assembled entirely from MCA 8.2's own hair sheets.
 *
 * <p>Custom elder sheets live in BASE/{@code HairBase}; {@code HairStyleId} carries MCA's
 * transparent {@code neutral/19.png} sentinel. That is exactly what 1.0.0 did. Leaving the style
 * id blank makes MCA fall back to a render path that treats the sheet as a full head texture,
 * so the transparent face pixels punch through and the background shows. The sentinel keeps the
 * sheet on the normal layered-hair path without adding a second hairstyle.</p>
 */
public record ElderHairStyle(String key, String base, String bangs, String back, String front,
                            String extra) {

    /** MCA 8.2.2's shared transparent sheet, used as the "no extra style" sentinel. */
    private static final String EMPTY_STYLE = "mca:skins/hair/neutral/19.png";

    public boolean matches(VillagerLike<?> villager) {
        String expectedStyle = styleId();
        return Objects.equals(expectedStyle, clean(villager.getHairStyleId()))
                && Objects.equals(clean(this.base), clean(villager.getHairBase()))
                && Objects.equals(clean(this.bangs), clean(villager.getHairBangs()))
                && Objects.equals(clean(this.back), clean(villager.getHairBack()))
                && Objects.equals(clean(this.front), clean(villager.getHairFront()))
                && Objects.equals(clean(this.extra), clean(villager.getHairExtra()));
    }

    public void apply(VillagerLike<?> villager) {
        villager.clearLayeredHair();
        setLayer(villager, LayeredHair.Category.BASE, this.base);
        setLayer(villager, LayeredHair.Category.BANGS, this.bangs);
        setLayer(villager, LayeredHair.Category.BACK, this.back);
        setLayer(villager, LayeredHair.Category.FRONT, this.front);
        setLayer(villager, LayeredHair.Category.EXTRA, this.extra);
        villager.setHairStyleId(styleId());
    }

    /**
     * Custom male elder sheets use MCA's transparent sentinel. Native sheets (female short hair)
     * keep a real style id so MCA's editor and renderer still recognise them.
     */
    public String styleId() {
        String sheet = clean(this.base);
        return sheet.startsWith("mca:skins/hair/male/elder_") ? EMPTY_STYLE : sheet;
    }

    /** The sheet that MCA will actually draw for this style. */
    public String worn() {
        return clean(this.base).isEmpty() ? "" : clean(this.base);
    }

    private static void setLayer(VillagerLike<?> villager, LayeredHair.Category category,
                                 String value) {
        String layer = clean(value);
        if (!layer.isEmpty()) {
            villager.setLayeredHair(category, layer);
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value;
    }
}
