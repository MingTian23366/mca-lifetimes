package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import com.mcamod.age.MarriageCooldown;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.villageComponents.VillageMarriageManager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MCA's automatic village marriage broadcasts the marriage event after calling marry() twice,
 * even when both calls were rejected by the age gate. Cancelling the synthetic callback before
 * the first marry keeps the announcement and civil-registry entry in sync with the real state.
 */
@Mixin(VillageMarriageManager.class)
public abstract class VillageMarriageAgeGateMixin {
    @Inject(method = "lambda$marry$5", at = @At("HEAD"), cancellable = true)
    private static void mcaage$filterAutomaticCandidate(
            VillagerEntityMCA first,
            VillagerEntityMCA second,
            CallbackInfoReturnable<Boolean> cir) {
        if (first == null || second == null) {
            return;
        }
        long now = first.level().getGameTime();
        if (MarriageCooldown.blocked(first, second, now)) {
            cir.setReturnValue(false);
            return;
        }
        if (!AgeRules.canMarry(first, second)) {
            MarriageCooldown.reject(first, second, now);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "lambda$marry$6", at = @At("HEAD"), cancellable = true)
    private void mcaage$gateAutomaticMarriage(
            VillagerEntityMCA first,
            ServerLevel level,
            VillagerEntityMCA second,
            CallbackInfo ci) {
        if (!AgeRules.canMarry(first, second)) {
            ci.cancel();
        }
    }
}
