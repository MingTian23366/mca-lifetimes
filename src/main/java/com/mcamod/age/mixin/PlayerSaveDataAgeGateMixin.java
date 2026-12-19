package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * PlayerSaveData overrides EntityRelationship.marry, so the interface-level gate alone does
 * not cover a direct player-villager marriage call.
 */
@Mixin(PlayerSaveData.class)
public abstract class PlayerSaveDataAgeGateMixin {
    @Inject(method = "marry", at = @At("HEAD"), cancellable = true)
    private void mcaage$gatePlayerMarriage(Entity partner, CallbackInfo ci) {
        if (partner instanceof VillagerEntityMCA villager
                && !AgeRules.canMarryPlayer(villager)) {
            ci.cancel();
        }
    }
}
