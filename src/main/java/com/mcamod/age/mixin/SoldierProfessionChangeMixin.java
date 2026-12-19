package com.mcamod.age.mixin;

import com.mcamod.age.SoldierBuffs;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Any job change re-derives the rank buffs. Leaving the guard/archer job must strip them, and
 * coming back must restore them; doing it here covers every path, including MCA's own village
 * guard reassignment.
 */
@Mixin(VillagerEntityMCA.class)
public abstract class SoldierProfessionChangeMixin {

    @Inject(method = "setProfession", at = @At("RETURN"))
    private void mcaage$refreshBuffs(VillagerProfession profession, CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (self.level() == null || self.level().isClientSide()) {
            return;
        }
        SoldierBuffs.update(self);
    }
}
