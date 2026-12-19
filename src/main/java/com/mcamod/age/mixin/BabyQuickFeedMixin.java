package com.mcamod.age.mixin;

import com.mcamod.age.BabyFeed;
import com.mcamod.age.BabyFeedAccess;
import com.mcamod.age.BabyFeeding;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.VillagerDiscovery;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sneak + milk in hand feeds the baby directly. Normal right clicks still open MCA's interaction
 * screen; only the explicit sneak shortcut is consumed here.
 */
@Mixin(VillagerEntityMCA.class)
public class BabyQuickFeedMixin {
    @Inject(
            method = "interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void mcaage$quickFeedInteract(Player player, InteractionHand hand, Vec3 hit,
                                          CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = this.mcaage$tryFeed(player, hand);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }

    @Inject(
            method = "mobInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void mcaage$quickFeedMob(Player player, InteractionHand hand,
                                     CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = this.mcaage$tryFeed(player, hand);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }

    @Unique
    private InteractionResult mcaage$tryFeed(Player player, InteractionHand hand) {
        if (!ElderConfig.babyFeeding || !ElderConfig.babyQuickFeed
                || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || player.isSpectator()) {
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        if (!BabyFeed.isMilk(stack)) {
            return null;
        }
        VillagerEntityMCA baby = (VillagerEntityMCA) (Object) this;
        if (!BabyFeed.isBaby(baby)) {
            return null;
        }
        if (!(player instanceof ServerPlayer server)) {
            return InteractionResult.SUCCESS;
        }
        // A sneak feed is real contact. Without this the baby can stay undiscovered and keep its
        // age/hunger frozen even though the player already fed it.
        VillagerDiscovery.markDiscovered(baby);
        BabyFeedAccess access = (BabyFeedAccess) (Object) baby;
        long last = access.mcaage$lastFedDay();
        if (last != Long.MIN_VALUE && BabyFeed.stateAt(last, BabyFeed.day(baby)) == 0) {
            BabyFeeding.full(server, baby);
        } else {
            BabyFeeding.feed(server, baby, hand);
        }
        return InteractionResult.SUCCESS;
    }
}
