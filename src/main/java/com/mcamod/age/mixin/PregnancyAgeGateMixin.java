package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Pregnancy;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Pregnancy.class)
public abstract class PregnancyAgeGateMixin {
    @Shadow
    @Final
    private VillagerEntityMCA mother;

    @Shadow
    private Optional<VillagerEntityMCA> getFather() {
        throw new AssertionError();
    }

    /**
     * MCA calls this from both startProcreating and the actual procreate path. Blocking here
     * prevents both the success animation and a later pregnancy.
     */
    @Inject(method = "hasRoomForBabies", at = @At("HEAD"), cancellable = true)
    private void mcaage$checkParents(Entity partner, int count, CallbackInfoReturnable<Boolean> cir) {
        if (mother.level().isClientSide()) {
            return;
        }
        if (partner instanceof VillagerEntityMCA other) {
            if (!AgeRules.canProcreate(mother, other)) {
                cir.setReturnValue(false);
            }
        } else if (!AgeRules.canCarryPregnancy(mother)) {
            // Player-initiated pregnancy still has to respect the villager's own age limit.
            cir.setReturnValue(false);
        }
    }

    /**
     * Covers the native natural-gestation entry point, where no explicit partner is passed.
     * MCA reads the partner from the relationship here, so the father must be checked as well;
     * otherwise natural conception could bypass the age-gap and close-relative rules that the
     * gift/room path already enforces.
     */
    @Inject(method = "tryStartGestation", at = @At("HEAD"), cancellable = true)
    private void mcaage$checkGestation(CallbackInfoReturnable<Boolean> cir) {
        if (mother.level().isClientSide()) {
            return;
        }
        if (!AgeRules.canCarryPregnancy(mother)) {
            cir.setReturnValue(false);
            return;
        }
        this.getFather().ifPresent(father -> {
            if (!AgeRules.canProcreate(mother, father)) {
                cir.setReturnValue(false);
            }
        });
    }
}
