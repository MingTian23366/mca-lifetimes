package com.mcamod.age.mixin;

import com.mcamod.age.BabyFeed;
import com.mcamod.age.BabyWallGuard;
import com.mcamod.age.ElderConfig;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A baby in a wall is moved out first, and the suffocation hit is always ignored. */
@Mixin(VillagerEntityMCA.class)
public abstract class BabyWallGuardMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void mcaage$ignoreWallDamage(ServerLevel level, DamageSource source, float amount,
                                         CallbackInfoReturnable<Boolean> cir) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!ElderConfig.babyWallGuard || !BabyFeed.isBaby(self)
                || !source.is(DamageTypes.IN_WALL)) {
            return;
        }
        if (self.tickCount % 20 == 0) {
            BabyWallGuard.rescue(self);
        }
        cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mcaage$checkWall(CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (self.tickCount % 20 != 0 || !ElderConfig.babyWallGuard
                || !BabyFeed.isBaby(self) || !self.isInWall()) {
            return;
        }
        BabyWallGuard.rescue(self);
    }
}
