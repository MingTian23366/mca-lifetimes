package com.mcamod.age.mixin;

import com.mcamod.age.BabyFeed;
import com.mcamod.age.BabyFeedAccess;
import com.mcamod.age.BabyFeedSync;
import com.mcamod.age.BabyFeeding;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.McaAgeMod;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.BreedableRelationship;
import net.conczin.mca.entity.ai.Memories;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.conczin.mca.entity.interaction.gifts.GiftType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Milk for babies: one per day, fed through MCA's normal gift flow. */
@Mixin(BreedableRelationship.class)
public abstract class BabyMilkMixin {
    @Unique
    private int mcaage$milkCount;

    @Unique
    private int mcaage$heartsBefore;

    @Inject(method = "giveGift", at = @At("HEAD"), cancellable = true)
    private void mcaage$blockSecondMilk(ServerPlayer player, Memories memories, CallbackInfo ci) {
        if (!ElderConfig.babyFeeding || !BabyFeed.isMilk(player.getMainHandItem())) {
            return;
        }
        VillagerEntityMCA villager = mcaage$villager(memories);
        if (villager == null || !BabyFeed.isBaby(villager)) {
            return;
        }
        BabyFeedAccess access = (BabyFeedAccess) (Object) villager;
        long last = access.mcaage$lastFedDay();
        if (last != Long.MIN_VALUE && BabyFeed.stateAt(last, BabyFeed.day(villager)) == 0) {
            BabyFeeding.full(player, villager);
            ci.cancel();
        }
    }

    @Inject(method = "acceptGift", at = @At("HEAD"))
    private void mcaage$noteMilk(ItemStack stack, GiftType type, ServerPlayer player,
                                 Memories memories, CallbackInfo ci) {
        this.mcaage$milkCount = 0;
        this.mcaage$heartsBefore = memories.getHearts();
        if (!ElderConfig.babyFeeding || !BabyFeed.isMilk(stack)) {
            return;
        }
        VillagerEntityMCA villager = mcaage$villager(memories);
        if (villager != null && BabyFeed.isBaby(villager)) {
            this.mcaage$milkCount = stack.getCount();
        }
    }

    @Inject(method = "acceptGift", at = @At("RETURN"))
    private void mcaage$feedBaby(ItemStack stack, GiftType type, ServerPlayer player,
                                 Memories memories, CallbackInfo ci) {
        int offered = this.mcaage$milkCount;
        this.mcaage$milkCount = 0;
        VillagerEntityMCA villager = mcaage$villager(memories);
        if (villager == null) {
            return;
        }
        int gained = memories.getHearts() - this.mcaage$heartsBefore;
        // MCA only takes the item when it accepted the gift; a full inventory or a refused gift
        // leaves the stack untouched, and nothing is recorded in that case.
        if (offered <= 0 || stack.getCount() >= offered || !BabyFeed.isBaby(villager)) {
            return;
        }
        ((BabyFeedAccess) (Object) villager).mcaage$setLastFedDay(BabyFeed.day(villager));
        ((BabyFeedAccess) (Object) villager).mcaage$setFeedAttempted(false);
        int missing = ElderConfig.rollFeedHearts() - gained;
        if (missing > 0) {
            memories.modHearts(missing);
            gained += missing;
        }
        BabyFeedSync.set(villager, 0);
        BabyFeeding.cheerUp(villager, BabyFeeding.MILK_MOOD_LEVELS);
        BabyFeeding.fed(player, villager);
        villager.level().playSound(null, villager.blockPosition(), SoundEvents.GENERIC_DRINK.value(),
                SoundSource.NEUTRAL, 0.5F, 1.5F);
        villager.swing(InteractionHand.MAIN_HAND, true);
        if (ElderConfig.babyMilkReturnsBucket && stack.getItem() == Items.MILK_BUCKET) {
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET));
        }
        McaAgeMod.log("{} fed milk to {} (+{} hearts)", player.getName().getString(),
                villager.getName().getString(), gained);
    }

    @Unique
    private static VillagerEntityMCA mcaage$villager(Memories memories) {
        VillagerBrain<?> brain = ((MemoriesAccessor) memories).mcaage$brain();
        Mob owner = ((VillagerBrainAccessor) brain).mcaage$entity();
        return owner instanceof VillagerEntityMCA villager ? villager : null;
    }
}
