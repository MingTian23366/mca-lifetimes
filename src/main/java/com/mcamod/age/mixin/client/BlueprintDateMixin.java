package com.mcamod.age.mixin.client;

import com.mcamod.age.AgeClock;
import com.mcamod.age.ElderConfig;
import net.conczin.mca.client.gui.BlueprintScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the current date one line above the rank ("身份") line of the blueprint screen.
 *
 * <p>MCA draws the four stats at {@code y = layoutBaseY() - 50}, then 11 pixels per row. Drawing
 * at the same x with y-11 puts the date immediately above 身份 without changing MCA's layout or
 * moving any of its widgets.</p>
 */
@Mixin(BlueprintScreen.class)
public abstract class BlueprintDateMixin {
    @Shadow
    private String page;

    @Unique
    private long mcaage$dateDay = Long.MIN_VALUE;

    @Unique
    private String mcaage$dateLocale = "";

    @Unique
    private Component mcaage$dateLine;

    @Shadow
    private int mapHalfSize() {
        throw new AssertionError();
    }

    @Shadow
    private int layoutBaseY() {
        throw new AssertionError();
    }

    @Inject(method = "renderStats", at = @At("HEAD"))
    private void mcaage$renderDateAboveRank(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (!ElderConfig.calendarHud || level == null) {
            return;
        }

        long day = AgeClock.day(level);
        String locale = minecraft.getLanguageManager().getSelected();
        if (mcaage$dateLine == null || mcaage$dateDay != day
                || !locale.equals(mcaage$dateLocale)) {
            mcaage$dateDay = day;
            mcaage$dateLocale = locale;
            mcaage$dateLine = Component.translatable("mcaage.calendar.title",
                            Integer.toString(AgeClock.year(day)),
                            Integer.toString(AgeClock.dayOfYear(day)))
                    .withStyle(ChatFormatting.GOLD);
        }
        int x = ((Screen) (Object) this).width / 2
                + ("rank".equals(page) ? -70 : mapHalfSize() + 30);
        int y = layoutBaseY() - 50 - 11;
        graphics.text(minecraft.font, mcaage$dateLine, x, y, 0xFFFFAA00);
    }
}
