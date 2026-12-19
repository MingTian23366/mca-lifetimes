package com.mcamod.age.mixin;

import com.mcamod.age.VillagerDiscovery;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Direct contact (right-click, melee, or a player's projectile) is an explicit discovery. */
@Mixin(VillagerEntityMCA.class)
public abstract class VillagerDiscoveryContactMixin {
    @Inject(method = "mobInteract", at = @At("HEAD"))
    private void mcaage$discoverOnInteract(Player player, InteractionHand hand,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof ServerPlayer serverPlayer && !serverPlayer.isSpectator()) {
            VillagerDiscovery.markDiscovered((VillagerEntityMCA) (Object) this);
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void mcaage$discoverOnAttack(ServerLevel level, DamageSource source, float amount,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (source.getEntity() instanceof ServerPlayer serverPlayer
                && !serverPlayer.isSpectator()) {
            VillagerDiscovery.markDiscovered((VillagerEntityMCA) (Object) this);
        }
    }
}
