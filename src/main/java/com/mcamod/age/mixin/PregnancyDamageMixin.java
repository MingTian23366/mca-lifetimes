package com.mcamod.age.mixin;

import com.mcamod.age.MiscarriageRules;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rolls pregnancy loss only when a hit actually removed health. Comparing the snapshot keeps
 * armour, shields and creative-mode hits from triggering it, and the 20-tick cooldown in
 * {@link MiscarriageRules} keeps a multi-part attack from rolling several times.
 */
@Mixin(VillagerEntityMCA.class)
public abstract class PregnancyDamageMixin {
    @Unique
    private float mcaage$healthBeforeDamage;

    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void mcaage$captureHealth(ServerLevel level, DamageSource source, float amount,
                                      CallbackInfoReturnable<Boolean> cir) {
        this.mcaage$healthBeforeDamage = ((VillagerEntityMCA) (Object) this).getHealth();
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void mcaage$afterDamage(ServerLevel level, DamageSource source, float amount,
                                    CallbackInfoReturnable<Boolean> cir) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!cir.getReturnValueZ() || self.isDeadOrDying()) {
            return;
        }
        if (self.getHealth() < this.mcaage$healthBeforeDamage) {
            MiscarriageRules.onDamage(self);
        }
    }
}
