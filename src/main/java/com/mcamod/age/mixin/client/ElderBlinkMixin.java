package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderRenderContext;
import com.mcamod.age.ElderRule;
import com.mcamod.age.ElderVisualsAge;
import com.mcamod.age.McaAgeMod;
import com.mcamod.age.client.ElderBlinkTextures;
import com.mojang.blaze3d.vertex.PoseStack;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.client.render.layer.FaceLayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Binds the elder blink texture to the villager currently being drawn.
 *
 * <p>MCA asks for the blink sheet while it submits the face layer. The elder face pool used to be
 * recorded during {@code VillagerVisuals.capture}, which can run for several villagers before any
 * of them is drawn; the last captured pool then decided everyone's blink sheet. Recomputing the
 * pool from the render snapshot inside {@code renderFinal} and clearing it on return keeps every
 * blink sheet on the right villager and gender.</p>
 */
@Mixin(FaceLayer.class)
public class ElderBlinkMixin {

    @Inject(method = "renderFinal", at = @At("HEAD"))
    private void mcaage$beginFace(PoseStack pose, SubmitNodeCollector collector, int light,
                                  AvatarRenderState renderState, VillagerVisuals visuals,
                                  float partialTick, @Coerce Object visibility,
                                  CallbackInfo ci) {
        ElderRenderContext.setPool(null);
        if (!ElderConfig.elderLook || visuals == null || visuals.zombie()) {
            return;
        }
        var eyes = visuals.eyes();
        if (eyes == null || eyes.texture() == null) {
            return;
        }
        Identifier texture = eyes.texture();
        if (!McaAgeMod.RESOURCE_NAMESPACE.equals(texture.getNamespace())) {
            return;
        }
        String pool = ElderRule.elderFacePool(ElderVisualsAge.ageOf(visuals), visuals.female());
        if (pool == null || !texture.getPath().startsWith("skins/face/" + pool + "/")) {
            return;
        }
        ElderRenderContext.setPool(pool);
    }

    @Inject(method = "renderFinal", at = @At("RETURN"))
    private void mcaage$endFace(PoseStack pose, SubmitNodeCollector collector, int light,
                                AvatarRenderState renderState, VillagerVisuals visuals,
                                float partialTick, @Coerce Object visibility,
                                CallbackInfo ci) {
        ElderRenderContext.setPool(null);
    }

    @Inject(method = "getBlinkSkin(I)Lnet/minecraft/resources/Identifier;",
            at = @At("HEAD"), cancellable = true)
    private void mcaage$elderBlink(int faceHeight, CallbackInfoReturnable<Identifier> cir) {
        Identifier blink = ElderBlinkTextures.get(ElderRenderContext.pool());
        if (blink != null) {
            cir.setReturnValue(blink);
        }
    }
}