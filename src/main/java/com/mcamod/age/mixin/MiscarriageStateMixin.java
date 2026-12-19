package com.mcamod.age.mixin;

import com.mcamod.age.MiscarriageState;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Persists the miscarriage count, the recovery window and the last roll tick inside the villager
 * NBT. Keeping it here means copying a villager with a structure block carries the state along.
 */
@Mixin(VillagerEntityMCA.class)
public abstract class MiscarriageStateMixin implements MiscarriageState {
    @Unique
    private int mcaage$miscarriageCount;
    @Unique
    private long mcaage$recoveryUntil;
    @Unique
    private long mcaage$lastRoll = Long.MIN_VALUE;

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$saveMiscarriage(ValueOutput out, CallbackInfo ci) {
        if (this.mcaage$miscarriageCount > 0) {
            out.putInt("mcaAgeMiscarriageCount", this.mcaage$miscarriageCount);
        }
        if (this.mcaage$recoveryUntil != 0L) {
            out.putLong("mcaAgePregnancyRecovery", this.mcaage$recoveryUntil);
        }
        if (this.mcaage$lastRoll != Long.MIN_VALUE) {
            out.putLong("mcaAgeMiscarriageRoll", this.mcaage$lastRoll);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$loadMiscarriage(ValueInput in, CallbackInfo ci) {
        this.mcaage$miscarriageCount = Math.max(0, in.getIntOr("mcaAgeMiscarriageCount", 0));
        this.mcaage$recoveryUntil = in.getLongOr("mcaAgePregnancyRecovery", 0L);
        this.mcaage$lastRoll = in.getLongOr("mcaAgeMiscarriageRoll", Long.MIN_VALUE);
    }

    @Override
    public int mcaage$miscarriageCount() {
        return this.mcaage$miscarriageCount;
    }

    @Override
    public void mcaage$setMiscarriageCount(int count) {
        this.mcaage$miscarriageCount = Math.max(0, count);
    }

    @Override
    public long mcaage$recoveryUntil() {
        return this.mcaage$recoveryUntil;
    }

    @Override
    public void mcaage$setRecoveryUntil(long gameTime) {
        this.mcaage$recoveryUntil = gameTime;
    }

    @Override
    public long mcaage$lastRoll() {
        return this.mcaage$lastRoll;
    }

    @Override
    public void mcaage$setLastRoll(long gameTime) {
        this.mcaage$lastRoll = gameTime;
    }
}
