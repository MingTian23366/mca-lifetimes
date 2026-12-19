package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderRule;
import com.mcamod.age.ElderVisualsAge;
import com.mojang.blaze3d.vertex.PoseStack;
import net.conczin.mca.client.render.VillagerLikeEntityMCARenderer;
import net.conczin.mca.client.render.VillagerVisuals;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the visual elder height after MCA has applied its own body scale. */
@Mixin(VillagerLikeEntityMCARenderer.class)
public class ElderScaleMixin {
    @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("TAIL"))
    private void mcaage$elderScale(AvatarRenderState state, PoseStack pose, CallbackInfo ci) {
        VillagerVisuals visuals;
        try {
            visuals = VillagerVisuals.require(state);
        } catch (RuntimeException ignored) {
            return;
        }
        if (visuals == null || visuals.baby() || visuals.zombie()
                || visuals.sleeping() || visuals.deadOrDying()) {
            return;
        }
        double scale = ElderRule.heightScale(ElderVisualsAge.ageOf(visuals));
        if (Math.abs(scale - 1.0) < 1.0E-6) {
            return;
        }
        // Only compress the vertical axis: an elder gets shorter, not narrower.
        pose.scale(1.0F, (float) scale, 1.0F);
    }
}