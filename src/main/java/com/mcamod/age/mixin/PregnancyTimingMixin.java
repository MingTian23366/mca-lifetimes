package com.mcamod.age.mixin;

import java.util.Optional;

import com.mcamod.age.ElderConfig;
import net.conczin.mca.Config;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Pregnancy;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stretches MCA's pregnancy to the configured number of days.
 *
 * <p>MCA calls {@code Pregnancy.tick()} once a second (every 20 game ticks) and advances the
 * synced baby age by 60 each call. The 24000 threshold is therefore reached in 400 calls, or
 * 8000 game ticks (a third of a day). Instead of changing {@code babyItemGrowUpTime} (which also
 * controls baby-item growth), this holds back most calls and lets one through every
 * {@code callsPerStep} calls. With {@code pregnancy-days=3} the native progress reaches term
 * after 72000 ticks, so birth happens at the start of the fourth day.</p>
 */
@Mixin(Pregnancy.class)
public class PregnancyTimingMixin {
    @Shadow
    @Final
    private VillagerEntityMCA mother;

    @Shadow
    private Optional<VillagerEntityMCA> getFather() {
        throw new AssertionError();
    }

    /** Server calls accumulated towards the next native pregnancy tick. */
    @Unique
    private double mcaage$due;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mcaage$stretchGestation(CallbackInfo ci) {
        if (this.mother == null) {
            return;
        }
        // The client only mirrors the synced baby age; simulating here would race the server.
        if (this.mother.level().isClientSide()) {
            ci.cancel();
            return;
        }
        Pregnancy self = (Pregnancy) (Object) this;
        if (!self.isPregnant()) {
            this.mcaage$due = 0.0;
            return;
        }
        int days = ElderConfig.pregnancyDays;
        if (days <= 0) {
            return;
        }
        double callsPerStep = mcaage$callsPerStep(days);
        if (callsPerStep <= 1.0) {
            return;
        }
        this.mcaage$due += 1.0;
        if (this.mcaage$due >= callsPerStep) {
            this.mcaage$due -= callsPerStep;
            int threshold = mcaage$threshold();
            boolean hasConception = ((RelationshipConceptionAccessor) (Object) this.mother
                    .getRelationships()).mcaage$conception() != null;
            if (!hasConception && self.getBabyAge() + 60 >= threshold
                    && this.getFather().isEmpty()) {
                // MCA can only birth without a loaded father when it stored a conception snapshot
                // at procreation time. Without that snapshot the native tick returns forever at
                // term, leaving the pregnancy icon stuck; end it here and say so out loud.
                mcaage$announceLost(this.mother);
                self.setBabyAge(0);
                self.setPregnant(false);
                ci.cancel();
                return;
            }
            return;
        }
        ci.cancel();
    }

    @Unique
    private static double mcaage$callsPerStep(int days) {
        return Math.max(1.0, 72000.0 * days / mcaage$threshold());
    }

    @Unique
    private static int mcaage$threshold() {
        try {
            return Math.max(1, Config.getInstance().babyItemGrowUpTime);
        } catch (Throwable ignored) {
            return 24000;
        }
    }

    @Unique
    private static void mcaage$announceLost(VillagerEntityMCA mother) {
        if (!(mother.level() instanceof ServerLevel level)) {
            return;
        }
        Component line = Component.translatable("mcaage.pregnancy.noFather", mother.getName())
                .withStyle(ChatFormatting.GRAY);
        for (ServerPlayer player : level.getPlayers(candidate -> !candidate.isSpectator()
                && candidate.distanceToSqr(mother) <= 2304.0)) {
            player.sendSystemMessage(line);
        }
    }
}
