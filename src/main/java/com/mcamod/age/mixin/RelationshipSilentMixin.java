package com.mcamod.age.mixin;

import com.mcamod.age.LifespanAccess;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Relationship;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A historical death is settled without a visible death performance. The entity still goes through
 * MCA's finalizeDeath for the grave/family cleanup, but the "tragedy" broadcast to nearby villagers
 * is suppressed to avoid a second village-wide death message.
 */
@Mixin(Relationship.class)
public class RelationshipSilentMixin {
    @Shadow
    @Final
    protected Mob entity;

    @Inject(method = "onTragedy(Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/core/BlockPos;)V",
            at = @At("HEAD"), cancellable = true)
    private void mcaage$suppressSilentTragedy(DamageSource cause, BlockPos burialSite,
                                              CallbackInfo ci) {
        if (this.entity instanceof VillagerEntityMCA villager
                && ((LifespanAccess) (Object) villager).mcaage$silentDeath()) {
            ci.cancel();
        }
    }
}
