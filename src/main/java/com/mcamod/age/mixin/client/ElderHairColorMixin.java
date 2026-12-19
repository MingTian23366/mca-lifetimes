package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderRule;
import com.mcamod.age.ElderVisualsAge;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.client.resources.VillagerAppearance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Greys the natural hair colour; dyed or rainbow hair stays the player's own choice. */
@Mixin(VillagerAppearance.class)
public class ElderHairColorMixin {
    private static final int NATURAL = 0xFF000000;

    @Inject(method = "hairColor(Lnet/conczin/mca/client/render/VillagerVisuals;F)I",
            at = @At("RETURN"), cancellable = true)
    private static void mcaage$hairColor(VillagerVisuals visuals, float partial,
                                         CallbackInfoReturnable<Integer> cir) {
        if (!ElderConfig.elderVisuals || visuals == null || visuals.rainbowHair()
                || visuals.hairDye() != NATURAL) {
            return;
        }
        int years = ElderVisualsAge.ageOf(visuals);
        int color = cir.getReturnValue();
        int shaded = ElderRule.whitenHair(years, color);
        if (shaded != color) {
            cir.setReturnValue(shaded);
        }
    }
}
