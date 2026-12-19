package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.RelationshipItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The wedding/engagement/bouquet item path validates before changing any player or villager
 * relationship state. Blocking here also prevents the item being consumed and a false success
 * message being sent for an under-age villager.
 */
@Mixin(RelationshipItem.class)
public abstract class RelationshipItemAgeGateMixin {
    @Inject(method = "validate", at = @At("HEAD"), cancellable = true)
    private void mcaage$gatePlayerRelationship(
            ServerPlayer player,
            VillagerEntityMCA villager,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!AgeRules.canMarryPlayer(villager)) {
            villager.sendChatMessage(Component.translatable("interaction.mcaage.fail.too_young"), player);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
