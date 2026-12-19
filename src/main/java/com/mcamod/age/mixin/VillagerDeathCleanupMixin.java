package com.mcamod.age.mixin;

import com.mcamod.age.DeathNotice;
import com.mcamod.age.Lifetimes;
import com.mcamod.age.LifespanAccess;
import com.mcamod.age.PregnancyCleanup;
import com.mcamod.age.PrisonManager;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Any death, not only an old-age death, must clear the tracked pregnancy state.
 *
 * <p>This is also the only place a violent death passes through. Old age settles itself inside
 * {@code Lifetimes}, but a creeper or a raid does not, so the notice for a battle death has to be
 * queued here or the battle wording would never appear.</p>
 */
@Mixin(VillagerEntityMCA.class)
public abstract class VillagerDeathCleanupMixin {
    @Inject(method = "die", at = @At("HEAD"))
    private void mcaage$clearPregnancyOnDeath(DamageSource cause, CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!self.level().isClientSide()) {
            try {
                PregnancyCleanup.clear(self);
            } catch (Throwable ignored) {
                // A cleanup failure must never stop MCA's death and tombstone path.
            }
        }
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void mcaage$clearPrisonAfterDeath(DamageSource cause, CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!self.level().isClientSide()) {
            try {
                // MCA's die already called Residency.leaveVillage, so only the prison state is
                // left to clear. Record the cell bounds transiently before clearing so the
                // delayed finalizeDeath/tombstone pass can still relocate the grave outside.
                PrisonManager.onDeath(self);
            } catch (Throwable ignored) {
                // Prison cleanup must never stop MCA's death and tombstone path.
            }
        }
    }

    /**
     * Queues the obituary for every death that did not come from the age clock. The dying flag is
     * raised by the old-age settler before it kills the villager, so checking it here keeps the
     * two paths from announcing the same death twice.
     */
    @Inject(method = "die", at = @At("TAIL"))
    private void mcaage$noticeViolentDeath(DamageSource cause, CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (self.level().isClientSide() || !(self instanceof LifespanAccess access)) {
            return;
        }
        if (access.mcaage$dying() || access.mcaage$silentDeath()) {
            return;
        }
        try {
            // Lifetimes.shownYears fills in the starting age of an adult that was never discovered
            // and applies the same birthday offset the HUD showed, so the obituary agrees with it.
            double years = Lifetimes.shownYears(self);
            int age = Double.isFinite(years) && years >= 0.0 ? (int) Math.floor(years) : 0;
            // Classify before the entity is removed. Hostile kills split into battle and monster
            // pools; non-hostile living attackers are murders; everything else is an accident.
            DeathNotice.Cause deathCause = DeathNotice.causeOf(self, cause);
            DeathNotice.record(self, age, access.mcaage$lifespan(), -1L, false, deathCause, cause);
        } catch (Throwable ignored) {
            // A malformed notice must never block the vanilla death pipeline.
        }
    }
}
