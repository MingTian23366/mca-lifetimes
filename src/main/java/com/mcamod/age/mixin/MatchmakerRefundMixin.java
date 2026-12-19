package com.mcamod.age.mixin;

import com.mcamod.age.RomanceRule;
import net.conczin.mca.entity.ai.BreedableRelationship;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Counts the real main-hand stack around the whole special-gift call. MCA's ring shrinks once in
 * {@code handle} and once again when the result is {@code CONSUME}; only the outer method sees both
 * and can hand back exactly what was taken when the family-tree write was refused.
 */
@Mixin(BreedableRelationship.class)
public abstract class MatchmakerRefundMixin {
    @Inject(method = "handleSpecialCaseGift", at = @At("HEAD"))
    private void mcaage$recordRings(ServerPlayer player, ItemStack stack,
                                    CallbackInfoReturnable<Boolean> cir) {
        RomanceRule.recordRings(player, stack);
    }

    @Inject(method = "handleSpecialCaseGift", at = @At("RETURN"))
    private void mcaage$finishRings(ServerPlayer player, ItemStack stack,
                                    CallbackInfoReturnable<Boolean> cir) {
        RomanceRule.finish(player, stack);
    }
}
