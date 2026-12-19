package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import com.mcamod.age.RomanceRule;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.EntityRelationship;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MCA's public relationship API has a default marry(Entity) method. Gating it here keeps
 * player-initiated and automatic villager marriages on the same age rule.
 */
@Mixin(EntityRelationship.class)
public interface MarriageAgeGateMixin {
    @Inject(method = {"marry", "engage", "promise"}, at = @At("HEAD"), cancellable = true)
    private void mcaage$gateRomance(Entity partner, CallbackInfo ci) {
        if ((Object) this instanceof VillagerEntityMCA self) {
            if (partner instanceof VillagerEntityMCA other) {
                AgeRules.Rejection rejection = AgeRules.checkMarriage(self, other);
                if (rejection.refused()) {
                    // A ring context still needs the refusal: MCA may have already decided to
                    // consume the ring, and finish() uses this flag to refund it.
                    RomanceRule.refuse(rejection);
                    ci.cancel();
                }
            } else if (partner instanceof Player && !AgeRules.canMarryPlayer(self)) {
                RomanceRule.refuse(AgeRules.checkPlayer(self));
                ci.cancel();
            }
        }
    }
}
