package com.mcamod.age.mixin;

import com.mcamod.age.ChineseNames;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the surname of Chinese-named children aligned with their parents. */
@Mixin(VillagerEntityMCA.class)
public abstract class ChineseNameFixMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void mcaage$inheritChineseSurname(ServerLevelAccessor level, DifficultyInstance difficulty,
                                               EntitySpawnReason reason, SpawnGroupData spawnData,
                                               CallbackInfoReturnable<SpawnGroupData> cir) {
        mcaage$apply((VillagerEntityMCA) (Object) this);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$repairChineseSurname(ValueInput input, CallbackInfo ci) {
        mcaage$apply((VillagerEntityMCA) (Object) this);
    }

    private static void mcaage$apply(VillagerEntityMCA villager) {
        if (villager.level().isClientSide()) {
            return;
        }
        var relationships = villager.getRelationships();
        if (relationships == null) {
            return;
        }
        FamilyTreeNode self = relationships.getFamilyEntry();
        if (self == null) {
            return;
        }
        ChineseNames.applySurname(villager, relationships, self);
    }
}
