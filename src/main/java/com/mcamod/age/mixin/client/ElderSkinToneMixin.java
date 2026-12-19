package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderRule;
import com.mcamod.age.ElderVisualsAge;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.client.resources.SkinExporter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dulls the generated skin tone without replacing any skin texture. */
@Mixin(SkinExporter.class)
public class ElderSkinToneMixin {
    private static final int NATURAL = 0xFF000000;

    @Inject(method = "getSkinColor(Lnet/conczin/mca/client/render/VillagerVisuals;)I",
            at = @At("RETURN"), cancellable = true)
    private static void mcaage$skinColor(VillagerVisuals visuals,
                                         CallbackInfoReturnable<Integer> cir) {
        if (!ElderConfig.elderLook || visuals == null || visuals.skinDye() != NATURAL) {
            return;
        }
        int years = ElderVisualsAge.ageOf(visuals);
        int color = cir.getReturnValue();
        int shaded = ElderRule.shadeSkin(years, color);
        if (shaded != color) {
            cir.setReturnValue(shaded);
        }
    }
}
