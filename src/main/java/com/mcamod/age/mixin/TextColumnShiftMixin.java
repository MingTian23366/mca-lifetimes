package com.mcamod.age.mixin;

import com.mcamod.age.AgeLayout;
import net.conczin.mca.client.gui.AbstractDynamicScreen;
import net.conczin.mca.client.gui.InteractScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/** Shifts MCA's own text column down so the inserted numeric age line does not overlap it. */
@Mixin(AbstractDynamicScreen.class)
public abstract class TextColumnShiftMixin {
    @ModifyVariable(
            method = "drawTooltip(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ljava/util/List;II)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 1)
    private int mcaage$shiftTooltipY(int y) {
        if (!((Object) this instanceof InteractScreen)) {
            return y;
        }
        return AgeLayout.shiftedY(AgeLayout.COLUMN_X, y);
    }
}
