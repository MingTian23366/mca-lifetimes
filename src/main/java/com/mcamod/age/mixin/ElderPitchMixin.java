package com.mcamod.age.mixin;

import com.mcamod.age.ElderRule;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.entity.VillagerEntityMCA;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lowers MCA's own villager voice pitch with numeric age; no custom sounds are added. */
@Mixin(VillagerEntityMCA.class)
public class ElderPitchMixin {
    @Inject(method = "getVoicePitch()F", at = @At("RETURN"), cancellable = true)
    private void mcaage$elderPitch(CallbackInfoReturnable<Float> cir) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        float multiplier = ElderRule.voicePitch(VillagerAgeSync.currentYears(self));
        if (multiplier < 1.0F) {
            cir.setReturnValue(cir.getReturnValueF() * multiplier);
        }
    }
}
