package com.mcamod.age.mixin;

import com.mcamod.age.PrisonManager;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Relationship;
import net.conczin.mca.server.world.data.GraveyardManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.Predicate;

/** Keeps a prisoner's tombstone out of the cell without touching ordinary deaths. */
@Mixin(Relationship.class)
public abstract class PrisonTombstoneMixin {

    @Shadow
    @Final
    protected Mob entity;

    /**
     * MCA normally reuses any empty tombstone within ten blocks before calling placeTombstone.
     * A prison can have an empty grave inside the cell, which would bypass the relocation below.
     * Prisoners always ask for a fresh grave at the safe outside spot instead.
     */
    @Redirect(method = "finalizeDeath",
            at = @At(value = "INVOKE",
                    target = "Lnet/conczin/mca/server/world/data/GraveyardManager;findNearest(Lnet/minecraft/core/BlockPos;Lnet/conczin/mca/server/world/data/GraveyardManager$TombstoneState;ILjava/util/function/Predicate;)Ljava/util/Optional;"))
    private Optional<BlockPos> mcaage$skipCellTombstoneReuse(GraveyardManager manager, BlockPos pos,
                                                             GraveyardManager.TombstoneState state, int radius,
                                                             Predicate<BlockPos> predicate) {
        if (entity instanceof VillagerEntityMCA villager
                && PrisonManager.hasPrisonDeath(villager)) {
            return Optional.empty();
        }
        return manager.findNearest(pos, state, radius, predicate);
    }

    @ModifyVariable(method = "placeTombstone", at = @At("HEAD"), argsOnly = true, index = 2)
    private BlockPos mcaage$tombstoneOutsideCell(BlockPos pos) {
        if (entity instanceof VillagerEntityMCA villager
                && villager.level() instanceof ServerLevel level) {
            BlockPos spot = PrisonManager.tombstoneSpot(villager, level, pos);
            if (spot != null) {
                return spot;
            }
        }
        return pos;
    }

    @Inject(method = "placeTombstone", at = @At("HEAD"), cancellable = true)
    private void mcaage$skipTombstoneWithoutSpot(ServerLevel level, BlockPos pos,
                                                  CallbackInfoReturnable<Optional<BlockPos>> cir) {
        if (entity instanceof VillagerEntityMCA villager
                && PrisonManager.hasPrisonDeath(villager)
                && PrisonManager.tombstoneSpot(villager, level, pos) == null) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
