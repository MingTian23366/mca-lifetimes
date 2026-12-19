package com.mcamod.age;

/**
 * Geometry of MCA's interaction text column. MCA starts the regular column at y=30 with a 17px
 * line height; the numeric age is inserted right under the name at y=47, and MCA's own lines
 * below it are shifted down by one line.
 */
public final class AgeLayout {
    public static final int LINE_HEIGHT = 17;
    public static final int COLUMN_BASE = 30;
    public static final int COLUMN_X = 10;
    public static final int ROW_HEIGHT = 16;

    private AgeLayout() {
    }

    public static int ageLineX() {
        return ElderConfig.ageTextX;
    }

    public static int ageLineY() {
        return ElderConfig.ageTextY > 0 ? ElderConfig.ageTextY : COLUMN_BASE + LINE_HEIGHT;
    }

    public static int shiftedY(int x, int y) {
        if (!ElderConfig.showAge || x != COLUMN_X) {
            return y;
        }
        if (y >= COLUMN_BASE + LINE_HEIGHT && y <= COLUMN_BASE + LINE_HEIGHT * 4) {
            return y + LINE_HEIGHT;
        }
        return y;
    }
}
