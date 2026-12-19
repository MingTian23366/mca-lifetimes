package com.mcamod.age.mixin;

import com.mcamod.age.AgeRules;
import com.mcamod.age.RomanceRule;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.MatchmakersRingItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MCA's ring picks the nearest single, unrelated adult. This filter is the only candidate gate:
 * it keeps a promised or engaged villager out, and it keeps our age / gap / lineage rules inside
 * MCA's own stream so the nearest legal candidate is the one that actually marries.
 */
@Mixin(MatchmakersRingItem.class)
public abstract class MatchmakersRingAgeGateMixin {
    @Inject(method = "lambda$handle$1", at = @At("HEAD"), cancellable = true)
    private static void mcaage$filterCandidate(VillagerEntityMCA candidate,
                                               CallbackInfoReturnable<Boolean> cir) {
        VillagerEntityMCA target = RomanceRule.target();
        if (target == null) {
            return;
        }
        if (candidate.getRelationships().isMarried() || !AgeRules.canMarry(target, candidate)) {
            cir.setReturnValue(false);
            return;
        }
        if (candidate.getRelationships().isPromised()
                && !candidate.getRelationships().isPromisedTo(target.getUUID())) {
            cir.setReturnValue(false);
            return;
        }
        if (candidate.getRelationships().isEngaged()
                && !candidate.getRelationships().isEngagedWith(target.getUUID())) {
            cir.setReturnValue(false);
        }
    }
}
