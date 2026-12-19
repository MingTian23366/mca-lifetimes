package com.mcamod.age.mixin;

import com.mcamod.age.SoldierService;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.villageComponents.VillageGuardsManager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps a discharged soldier out of the village's automatic draft.
 *
 * <p>MCA tops up its guard roster by handing the job to a random jobless resident with no XP. A
 * villager the player just retired fits that description exactly, so the very next roster pass
 * would press him back into service and the 卸甲 button would look broken. Discharged veterans are
 * skipped; a player may still recruit them by hand, which is the whole point of leaving them
 * jobless. Serving guards are left to MCA even though they are veterans too.</p>
 */
@Mixin(VillageGuardsManager.class)
public abstract class VillageGuardsManagerMixin {

    @Redirect(method = "spawnGuards", at = @At(value = "INVOKE",
            target = "Lnet/conczin/mca/entity/VillagerEntityMCA;setProfession(Lnet/minecraft/world/entity/npc/villager/VillagerProfession;)V"))
    private void mcaage$skipDischarged(VillagerEntityMCA villager, VillagerProfession profession) {
        // Every soldier becomes a veteran when the player first meets him, so the check must not
        // be "veteran" alone: active guards still belong to MCA's roster management. Only a man
        // who already left the job is protected from being drafted back in.
        if (SoldierService.veteran(villager) && !SoldierService.isSoldier(villager)) {
            return;
        }
        villager.setProfession(profession);
    }
}
