package com.mcamod.age.mixin;

import com.mcamod.age.ElderRule;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Old villagers cannot sprint; their movement is already slowed by {@code ElderRule}. */
@Mixin(LivingEntity.class)
public class ElderSprintMixin {
    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void mcaage$blockElderSprint(boolean sprinting, CallbackInfo ci) {
        if (!sprinting) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof VillagerEntityMCA villager)) {
            return;
        }
        if (ElderRule.noSprint(VillagerAgeSync.currentYears(villager))) {
            ci.cancel();
        }
    }
}
