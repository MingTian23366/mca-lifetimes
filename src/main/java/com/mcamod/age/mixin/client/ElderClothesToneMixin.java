package com.mcamod.age.mixin.client;

import net.conczin.mca.client.render.layer.ClothingLayer;
import com.mcamod.age.ElderRenderContext;
import com.mcamod.age.ElderRule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** 8.2 has no clothing-colour getter, so tint the hard-coded renderModel argument. */
@Mixin(ClothingLayer.class)
public class ElderClothesToneMixin {
    @ModifyArg(method = "renderFinal",
            at = @At(value = "INVOKE",
                    target = "Lnet/conczin/mca/client/render/layer/ClothingLayer;"
                            + "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
                            + "ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
                            + "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
                            + "ILnet/minecraft/resources/Identifier;I"
                            + "Lnet/conczin/mca/client/render/layer/VillagerLayer$Visibility;)V"),
            index = 5)
    private int mcaage$tintClothes(int color) {
        return ElderRule.shadeClothes(ElderRenderContext.clothesAge(), color);
    }
}
