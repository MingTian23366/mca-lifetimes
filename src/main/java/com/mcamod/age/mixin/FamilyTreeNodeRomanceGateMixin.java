package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import com.mcamod.age.RomanceRule;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.RelationshipState;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The family tree is the final writer for promise, engagement and marriage. Existing entries that
 * rewrite the same state with the same partner are allowed for old saves; clearing a relation is
 * never blocked. A new illegal relation is cancelled without touching the old one.
 */
@Mixin(FamilyTreeNode.class)
public abstract class FamilyTreeNodeRomanceGateMixin {
    @Inject(method = "updatePartner(Lnet/minecraft/world/entity/Entity;Lnet/conczin/mca/entity/ai/relationship/RelationshipState;)V",
            at = @At("HEAD"), cancellable = true)
    private void mcaage$gateFamilyWrite(Entity partner, RelationshipState state, CallbackInfo ci) {
        FamilyTreeNode self = (FamilyTreeNode) (Object) this;
        if (!AgeRules.allowsRomance(self, partner, state)) {
            if (partner instanceof VillagerEntityMCA other) {
                Entity selfEntity = partner.level() instanceof ServerLevel level
                        ? level.getEntity(self.id()) : null;
                if (selfEntity instanceof VillagerEntityMCA selfVillager) {
                    RomanceRule.refuseFromGate(AgeRules.checkMarriage(selfVillager, other),
                            selfVillager, partner);
                }
            } else if (partner != null && partner.level() instanceof ServerLevel level) {
                Entity selfEntity = level.getEntity(self.id());
                if (selfEntity instanceof VillagerEntityMCA selfVillager) {
                    RomanceRule.refuseFromGate(AgeRules.checkPlayer(selfVillager),
                            selfVillager, partner);
                }
            }
            ci.cancel();
        }
    }
}
