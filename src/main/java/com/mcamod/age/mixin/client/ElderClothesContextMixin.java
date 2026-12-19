package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderRenderContext;
import com.mcamod.age.ElderVisualsAge;
import com.mojang.blaze3d.vertex.PoseStack;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.client.render.layer.ClothingLayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sets the clothing-tint age for the exact villager being drawn.
 *
 * <p>{@code SkinExporter.getClothes} is cached with the outfit texture and is not called on every
 * draw, so recording the age there leaked one villager's age into the next villager's layer pass.
 * The age must be taken from the render snapshot at the start of the layer draw and cleared when
 * that draw finishes.</p>
 */
@Mixin(ClothingLayer.class)
public class ElderClothesContextMixin {

    @Inject(method = "renderFinal", at = @At("HEAD"))
    private void mcaage$beginClothes(PoseStack pose, SubmitNodeCollector collector, int light,
                                     AvatarRenderState renderState, VillagerVisuals visuals,
                                     float partialTick, @Coerce Object visibility,
                                     CallbackInfo ci) {
        ElderRenderContext.clearClothesAge();
        if (ElderConfig.elderLook && visuals != null && !visuals.zombie()) {
            ElderRenderContext.setClothesAge(ElderVisualsAge.ageOf(visuals));
        }
    }

    @Inject(method = "renderFinal", at = @At("RETURN"))
    private void mcaage$endClothes(PoseStack pose, SubmitNodeCollector collector, int light,
                                   AvatarRenderState renderState, VillagerVisuals visuals,
                                   float partialTick, @Coerce Object visibility,
                                   CallbackInfo ci) {
        ElderRenderContext.clearClothesAge();
    }
}