package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import com.mcamod.age.RomanceRule;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.MatchmakersRingItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The matchmaker ring is the one MCA item that chooses a partner by itself. A too-young target or
 * a five-block circle with no legal candidate must fail before MCA consumes the ring; a gate
 * refusal further inside is caught by {@link MatchmakerRefundMixin}.
 */
@Mixin(MatchmakersRingItem.class)
public abstract class MatchmakerRingMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void mcaage$precheck(ServerPlayer player, VillagerEntityMCA target,
                                 CallbackInfoReturnable<InteractionResult> cir) {
        RomanceRule.begin(player, target);

        // MCA's own two shortcuts stay native: not enough rings, then an already married target.
        if (player.getMainHandItem().getCount() < 2 || target.getRelationships().isMarried()) {
            RomanceRule.abort();
            return;
        }

        AgeRules.Rejection self = AgeRules.checkPlayer(target);
        if (self.refused()) {
            RomanceRule.refuse(self);
            RomanceRule.abort();
            cir.setReturnValue(InteractionResult.FAIL);
            return;
        }

        AgeRules.Rejection nearby = RomanceRule.nearbyRefusal(target);
        if (nearby != null) {
            RomanceRule.refuse(nearby);
            RomanceRule.abort();
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /** A refused wedding must not show the heart or green-villager burst. */
    @Redirect(method = "handle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V"))
    private void mcaage$heartsOnlyForWeddings(ServerLevel level, Entity entity, byte event) {
        if (RomanceRule.refused() && (event == 12 || event == 14)) {
            return;
        }
        level.broadcastEntityEvent(entity, event);
    }
}
