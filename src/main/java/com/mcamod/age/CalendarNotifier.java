package com.mcamod.age;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Announces the world date: one subtitle line at each new day, and a quiet action-bar line once the
 * client confirms that the world is on screen. Everything is derived from the world clock, so
 * nothing is persisted per player.
 */
public final class CalendarNotifier {
    /** Last announced world day; MIN_VALUE means "nothing announced in this session yet". */
    private static long lastDay = Long.MIN_VALUE;

    /** Players that already received the join line, so a respawn or reload does not repeat it. */
    private static final Set<UUID> GREETED = new HashSet<>();
    /** Players whose join line is being kept alive; value is the server tick of the first send. */
    private static final Map<UUID, Integer> REFRESHING = new HashMap<>();
    /** Repeat offsets after the client reports the world loaded; covers the loading fade. */
    private static final int[] REFRESH_OFFSETS = {20, 40, 80};
    /** Clients that never send the load packet still get the line after half a minute. */
    private static final int FALLBACK_TICK = 600;

    /** Players whose respawn date line is waiting for the twenty-tick respawn fade. */
    private static final Map<UUID, Integer> RESPAWNING = new HashMap<>();

    /** A dawn line that was due while the player was asleep; delivered when they wake. */
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(long day, ResourceKey<Level> dimension) {
    }

    private CalendarNotifier() {
    }

    public static void reset() {
        lastDay = Long.MIN_VALUE;
        GREETED.clear();
        REFRESHING.clear();
        RESPAWNING.clear();
        PENDING.clear();
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CalendarNotifier::tick);
    }

    /** Forget the session flags so the next login receives the join date line again. */
    public static void onDisconnect(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUUID();
        GREETED.remove(id);
        REFRESHING.remove(id);
        RESPAWNING.remove(id);
        PENDING.remove(id);
    }

    /** Called from the load-packet mixin once the client has the world on screen. */
    public static void onClientReady(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean firstReady = GREETED.add(player.getUUID());
        // Obituaries must arrive even when the calendar HUD is disabled.
        DeathNotice.tryFlush(player, 256.0);
        if (!ElderConfig.calendarHud || !firstReady) {
            return;
        }
        sendDateLine(player);
        McaAgeMod.debug("date line shown to {}", player.getName().getString());
        if (player.level() instanceof ServerLevel level && level.getServer() != null) {
            REFRESHING.put(player.getUUID(), level.getServer().getTickCount());
        }
    }

    /** Re-shows the date after a respawn without re-triggering the login-only obituary flush. */
    public static void onRespawn(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!ElderConfig.calendarHud) {
            return;
        }
        PENDING.remove(player.getUUID());
        if (player.level().getServer() != null) {
            RESPAWNING.put(player.getUUID(),
                    player.level().getServer().getTickCount() + 20);
        }
    }

    private static void tick(MinecraftServer server) {
        tickGreetings(server);
        if (!ElderConfig.calendarHud) {
            return;
        }
        ServerLevel level = server.overworld();
        if (level == null) {
            return;
        }
        long day = AgeClock.day(level);
        int timeOfDay = AgeClock.timeOfDay(level);
        if (lastDay == Long.MIN_VALUE) {
            // The join line already told the player the current date; the big line waits for dawn.
            lastDay = day;
            return;
        }
        if (day < lastDay) {
            // /time set moved the clock backwards; wait for the next real morning.
            lastDay = day;
            PENDING.clear();
            return;
        }
        if (day == lastDay) {
            return;
        }
        if (timeOfDay < AgeClock.NOTICE_DELAY) {
            // One second after sunrise, so the sleep fade does not hide the line.
            return;
        }
        if (server.getPlayerList().getPlayers().isEmpty()) {
            // Do not consume the new day while nobody is online; the next player to join should
            // still see the big date line for the current morning.
            return;
        }
        lastDay = day;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSleeping()) {
                // A sleeping player sees the line once, on the first tick after waking up.
                PENDING.put(player.getUUID(),
                        new Pending(day, player.level().dimension()));
            } else {
                sendTitleLine(player, day);
            }
        }
    }

    private static void tickGreetings(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!GREETED.contains(player.getUUID()) && player.tickCount >= FALLBACK_TICK) {
                onClientReady(player);
            }
        }
        if (!RESPAWNING.isEmpty()) {
            int now = server.getTickCount();
            Iterator<Map.Entry<UUID, Integer>> it = RESPAWNING.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> entry = it.next();
                if (now < entry.getValue()) {
                    continue;
                }
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null) {
                    sendDateLine(player);
                }
                it.remove();
            }
        }
        if (!PENDING.isEmpty()) {
            Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Pending> entry = it.next();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null || player.isSleeping()) {
                    continue;
                }
                Pending pending = entry.getValue();
                if (!player.level().dimension().equals(pending.dimension())) {
                    // A dimension change cancels the old morning line instead of moving it.
                    it.remove();
                    continue;
                }
                sendTitleLine(player, pending.day());
                it.remove();
            }
        }
        if (REFRESHING.isEmpty()) {
            return;
        }

        int now = server.getTickCount();
        Iterator<Map.Entry<UUID, Integer>> it = REFRESHING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            int age = now - entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || age > REFRESH_OFFSETS[REFRESH_OFFSETS.length - 1]) {
                it.remove();
                continue;
            }
            for (int offset : REFRESH_OFFSETS) {
                if (age == offset) {
                    sendDateLine(player);
                    break;
                }
            }
        }
    }

    private static void sendTitleLine(ServerPlayer player, long day) {
        Component line = Component.translatable("mcaage.calendar.title",
                Integer.toString(AgeClock.year(day)),
                Integer.toString(AgeClock.dayOfYear(day))).withStyle(ChatFormatting.GOLD);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 20));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        player.connection.send(new ClientboundSetSubtitleTextPacket(line));
    }

    private static void sendDateLine(ServerPlayer player) {
        long day = AgeClock.day(player.level());
        Component line = Component.translatable("mcaage.calendar.now",
                Integer.toString(AgeClock.year(day)),
                Integer.toString(AgeClock.dayOfYear(day))).withStyle(ChatFormatting.GOLD);
        player.connection.send(new ClientboundSetActionBarTextPacket(line));
    }
}
