package com.mcamod.age;

import net.minecraft.ChatFormatting;

/** Five soldier ranks awarded by lifetime kills. No manual promotion, no extra state. */
public enum SoldierRank {

    ROOKIE(0, 9, ChatFormatting.WHITE),
    SOLDIER(10, 49, ChatFormatting.GREEN),
    ELITE(50, 99, ChatFormatting.LIGHT_PURPLE),
    GENERAL(100, 199, ChatFormatting.YELLOW),
    HERO(200, Integer.MAX_VALUE, ChatFormatting.GOLD);

    private final int from;
    private final int to;
    private final ChatFormatting color;

    SoldierRank(int from, int to, ChatFormatting color) {
        this.from = from;
        this.to = to;
        this.color = color;
    }

    public static SoldierRank of(int kills) {
        if (kills <= 0) {
            return ROOKIE;
        }
        for (SoldierRank rank : values()) {
            if (kills <= rank.to) {
                return rank;
            }
        }
        return HERO;
    }

    public String langKey() {
        return "mcaage.rank." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Full hover sentence, e.g. {@code 英雄：不朽传说}. Kept per locale so the colon fits. */
    public String hoverKey() {
        return langKey() + ".hover";
    }

    public ChatFormatting color() {
        return color;
    }

    public int from() {
        return from;
    }
}
