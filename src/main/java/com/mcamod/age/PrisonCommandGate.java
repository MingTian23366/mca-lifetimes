package com.mcamod.age;

import java.util.Locale;
import java.util.Set;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The prison submenu commands, resolved before MCA's interaction dispatcher runs them.
 *
 * <p>Shared by {@link com.mcamod.age.mixin.PrisonCommandMixin} and its villager counterpart:
 * {@code VillagerCommandHandler} overrides {@code handle} and consumes the social commands on its
 * own, so only the subclass injection actually guards a prisoner.</p>
 */
public final class PrisonCommandGate {
    /**
     * Buttons that would move a prisoner out of the cell, hand him a job that wanders off, hire
     * him as a despawnable mercenary, or let him be freed through MCA's own pardon/execute flow.
     * MCA's screen sends the button id with the {@code gui.button.} prefix stripped, so movement
     * arrives as {@code move}/{@code stay}/{@code follow} and chores as their work.json ids.
     */
    private static final Set<String> LOCKED = Set.of(
            "move",
            "stay",
            "follow",
            "none",
            "prospecting",
            "harvesting",
            "chopping",
            "hunting",
            "fishing",
            "sethome",
            "gohome",
            "setworkplace",
            "stay_in_village",
            "ridehorse",
            "pick_up",
            "infected",
            "stopworking",
            "procreate",
            "adopt",
            "execute",
            "pardon",
            "hire_short",
            "hire_long",
            "retire_soldier",
            "divorcepapers",
            "divorceconfirm"
    );

    private PrisonCommandGate() {
    }

    /**
     * @return the value MCA should return, or {@code null} when this command is not ours.
     */
    public static Boolean handle(Entity entity, ServerPlayer player, String command) {
        if (command == null || player == null) {
            return null;
        }
        String trimmed = command.trim();
        // Movement and chore lookups in MCA are case-insensitive. Compare lowercased keys so a
        // forged "MOVE" cannot bypass a list that only stores canonical button ids.
        String key = trimmed.toLowerCase(Locale.ROOT);
        // MCA sends sub-commands as "profession.guard"; the paper path uses a space instead.
        boolean professionCommand = "profession".equals(key)
                || key.startsWith("profession.") || key.startsWith("profession ");
        if (entity instanceof VillagerEntityMCA villager
                && villager instanceof PrisonerAccess access
                && access.mcaage$isPrisoner()
                && (LOCKED.contains(key) || professionCommand)) {
            player.sendOverlayMessage(Component.translatable("mcaage.prison.locked"));
            return Boolean.FALSE;
        }
        if ("release_prisoner".equals(key)) {
            return entity instanceof VillagerEntityMCA villager
                    ? PrisonManager.release(villager, player)
                    : null;
        }
        if (!key.startsWith("imprison_")) {
            return null;
        }
        int days = switch (key) {
            case "imprison_1" -> 1;
            case "imprison_3" -> 3;
            case "imprison_1y" -> AgeClock.daysPerYear();
            case "imprison_5y" -> AgeClock.daysPerYear() * 5;
            case "imprison_10y" -> AgeClock.daysPerYear() * 10;
            case "imprison_forever" -> -1;
            default -> 0;
        };
        if (days == 0) {
            return null;
        }
        if (!(entity instanceof VillagerEntityMCA villager)) {
            return null;
        }
        // Clicking a term on a serving prisoner stacks it; everyone else starts a sentence.
        return villager instanceof PrisonerAccess access && access.mcaage$isPrisoner()
                ? PrisonManager.extend(villager, player, days)
                : PrisonManager.imprison(villager, player, days);
    }
}
