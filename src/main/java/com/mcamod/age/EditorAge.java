package com.mcamod.age;

import net.conczin.mca.client.gui.widget.GeneSliderWidget;

/**
 * Shared state between the editor screen mixin and MCA's age slider.
 *
 * <p>MCA's age slider stays where MCA puts it. Its own callback keeps running, so the editor's
 * breeding-age field always matches the handle; the screen mixin only reads the handle when the
 * player lets go of the mouse and maps it onto a life-stage start year. The four step buttons
 * around the slider then pick the exact year.</p>
 *
 * <p>Nothing here ever writes an age by itself. An earlier version intercepted MCA's
 * {@code applyValue}, which left the editor's own age field stale and let a slider reset during a
 * page rebuild look like a player edit.</p>
 */
public final class EditorAge {
    private static GeneSliderWidget slider;
    private static EditorAgeHost host;

    private EditorAge() {
    }

    public static void bind(GeneSliderWidget boundSlider, EditorAgeHost boundHost) {
        slider = boundSlider;
        host = boundHost;
    }

    public static void unbind() {
        slider = null;
        host = null;
    }

    public static GeneSliderWidget slider() {
        return slider;
    }

    public static EditorAgeHost host() {
        return host;
    }

    /** Maps a 0..1 slider position onto the first year of the life stage at that stop. */
    public static int yearsAt(double value) {
        int stops = Math.max(1, AgeStage.count() - 1);
        int index = (int) Math.round(value * stops);
        return index >= stops ? AgeStage.MAX_AGE : AgeStage.at(index).from();
    }
}
