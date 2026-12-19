package com.mcamod.age.mixin;

import com.mcamod.age.Lifetimes;
import com.mcamod.age.LifespanAccess;
import com.mcamod.age.PrisonerAccess;
import com.mcamod.age.SoldierRules;
import com.mcamod.age.SoldierService;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.interaction.VillagerCommandHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/**
 * Refuses guard/archer recruitment for villagers who must not serve: minors, pregnant women and
 * anyone past the service limit. Rejection happens before MCA flips the profession, so the
 * villager keeps his old job and hears why.
 */
@Mixin(VillagerCommandHandler.class)
public abstract class SoldierRecruitGateMixin {

    /**
     * Both of our commands enter through MCA's single interaction entry point, so they are handled
     * in one head inject. Splitting them into two HEAD injections made every interaction split the
     * command string twice and left the firing order to chance.
     */
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void mcaage$handle(ServerPlayer player, String command,
                               CallbackInfoReturnable<Boolean> cir) {
        if (command == null) {
            return;
        }
        String trimmed = command.trim();

        // The 退伍 button rides MCA's existing interaction packet. The distance guard mirrors the
        // interaction range so a forged packet cannot retire a soldier from across the map.
        if ("retire_soldier".equals(trimmed.toLowerCase(Locale.ROOT))) {
            if (((EntityCommandAccessor) this).mcaage$entityRaw() instanceof VillagerEntityMCA villager
                    && ((PrisonerAccess) villager).mcaage$isPrisoner()) {
                // The prison gate returns FALSE and shows the locked message.
                return;
            }
            if (((EntityCommandAccessor) this).mcaage$entityRaw() instanceof VillagerEntityMCA villager
                    && player.distanceToSqr(villager) <= 64.0
                    && SoldierService.retire(villager)) {
                // The screen closes on the client right after this packet, so the actionbar is
                // the only confirmation the player gets that the job actually ended.
                player.connection.send(new ClientboundSetActionBarTextPacket(
                        Component.translatable("mcaage.soldier.retired", villager.getName())));
            }
            cir.setReturnValue(true);
            return;
        }

        // MCA 8.2 sends "profession.guard" from its profession grid; older packets and the paper
        // command path use a space. Accept both separators or the gate silently misses every GUI
        // recruit and the RETURN hook below never stamps the veteran flag.
        String role = mcaage$professionRole(command);
        if (role == null) {
            return;
        }
        if (!(((EntityCommandAccessor) this).mcaage$entityRaw() instanceof VillagerEntityMCA villager)) {
            return;
        }
        if (((PrisonerAccess) villager).mcaage$isPrisoner()) {
            // Let the prison gate answer with its own locked message instead of an age complaint.
            return;
        }
        // Switching between guard and archer is a re-post, not a new enlistment.
        if (SoldierService.isSoldier(villager)) {
            return;
        }
        String rejection;
        if (villager.getAgeState() != AgeState.ADULT) {
            rejection = "mcaage.soldier.too_young";
        } else if (pregnant(villager)) {
            rejection = "mcaage.soldier.pregnant";
        } else {
            double shown = Lifetimes.shownYears(villager);
            if (!Double.isFinite(shown) || shown < 0.0) {
                Lifetimes.ensureAdultYears(villager, (LifespanAccess) villager);
                shown = Lifetimes.shownYears(villager);
            }
            rejection = shown >= SoldierRules.RETIRE_AGE ? "mcaage.soldier.too_old" : null;
        }
        if (rejection != null) {
            villager.sendChatMessage(Component.translatable(rejection), player);
            cir.setReturnValue(true);
        }
    }

    @Unique
    private static String mcaage$professionRole(String command) {
        if (command == null) {
            return null;
        }
        String normalized = command.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("gui.button.")) {
            normalized = normalized.substring("gui.button.".length());
        }
        String[] parts = normalized.split("[.\\s]+");
        if (parts.length < 2 || !"profession".equals(parts[0])) {
            return null;
        }
        return "guard".equals(parts[1]) || "archer".equals(parts[1]) ? parts[1] : null;
    }

    private static boolean pregnant(VillagerEntityMCA villager) {
        var relationship = villager.getRelationships();
        if (relationship == null) {
            return false;
        }
        var pregnancy = relationship.getPregnancy();
        return pregnancy != null && pregnancy.isPregnant();
    }

    /**
     * Only a successful player recruitment stamps the service flag; village guards assigned by
     * MCA's own manager never pass through here and must not be born veterans.
     */
    @Inject(method = "handle", at = @At("RETURN"))
    private void mcaage$markService(ServerPlayer player, String command,
                                    CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) || mcaage$professionRole(command) == null) {
            return;
        }
        if (((EntityCommandAccessor) this).mcaage$entityRaw() instanceof VillagerEntityMCA villager
                && SoldierService.isSoldier(villager)) {
            SoldierService.markService(villager);
        }
    }
}
