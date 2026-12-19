package com.mcamod.age;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.server.world.data.Village;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * {@code /mcaage troops}: the village war record, highest kill count first. Serving soldiers only;
 * the dead and the retired are left off the board.
 */
public final class SoldierCommand {

    private SoldierCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mcaage")
                .then(Commands.literal("troops").executes(SoldierCommand::troops)));
    }

    private static int troops(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = context.getSource().getLevel();

        Optional<Village> found = Village.findNearest(player);
        if (found.isEmpty() || !found.get().isWithinBorder(player)) {
            player.sendSystemMessage(Component.translatable("mcaage.troops.outside")
                    .withStyle(ChatFormatting.GRAY));
            return 0;
        }

        List<VillagerEntityMCA> soldiers = new ArrayList<>();
        for (VillagerEntityMCA villager : found.get().getResidents(level)) {
            if (SoldierService.isSoldier(villager)) {
                soldiers.add(villager);
            }
        }
        soldiers.sort(Comparator.comparingInt(SoldierService::kills).reversed());

        player.sendSystemMessage(Component.translatable("mcaage.troops.title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (soldiers.isEmpty()) {
            player.sendSystemMessage(Component.translatable("mcaage.troops.empty")
                    .withStyle(ChatFormatting.GOLD));
            return 0;
        }
        for (int i = 0; i < soldiers.size(); i++) {
            VillagerEntityMCA soldier = soldiers.get(i);
            player.sendSystemMessage(Component.translatable("mcaage.troops.line",
                            Integer.toString(i + 1),
                            soldier.getName(),
                            Integer.toString(SoldierService.kills(soldier)))
                    .withStyle(ChatFormatting.GOLD));
        }
        return soldiers.size();
    }
}
