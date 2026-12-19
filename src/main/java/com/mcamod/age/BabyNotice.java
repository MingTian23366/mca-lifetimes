package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Chat reminders restored from 1.0.1, compressed into MCA's four-day BABY stage.
 *
 * <p>Scheme A: birth day state 1, next day state 2, next day state 3, next day starvation.
 * The mother's automatic nursing attempt runs before the reminder; a successful feed cancels
 * that day's request.</p>
 */
public final class BabyNotice {
    private static final int BUSY_RADIUS = 24;
    private static final int DIGEST_CACHE_LIMIT = 800;
    private static final Set<String> DIGEST_SENT = new HashSet<>();

    private BabyNotice() {
    }

    /** A new server run must not inherit yesterday's digest keys from another world. */
    public static void reset() {
        DIGEST_SENT.clear();
    }

    /** Called once per hungry baby per tick; throttled internally to one scan per second. */
    public static void tick(VillagerEntityMCA baby, int state) {
        if (state <= 0 || state > ElderConfig.babyStarveDays) {
            return;
        }
        if (baby.tickCount % 20 != 0 || !(baby.level() instanceof ServerLevel level)) {
            return;
        }

        BabyFeedAccess access = (BabyFeedAccess) (Object) baby;
        long today = BabyFeed.day(baby);
        if (access.mcaage$lastNoticeDay() == today) {
            return;
        }

        List<ServerPlayer> players = playersNear(level, baby, ElderConfig.babyNoticeRadius);
        if (players.isEmpty()) {
            return;
        }

        access.mcaage$setLastNoticeDay(today);

        int group = unfedBabiesNear(level, baby, ElderConfig.babyNoticeRadius);
        if (ElderConfig.babyDigest && group > 1) {
            Component digest = Component.translatable("mcaage.baby.digest", group)
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer player : players) {
                if (firstDigestToday(level, player, today)) {
                    player.sendSystemMessage(digest);
                }
            }
            return;
        }

        ChatFormatting color = state == 1 ? ChatFormatting.YELLOW
                : state == 2 ? ChatFormatting.GOLD : ChatFormatting.RED;
        Component line = Component.empty()
                .append(Component.literal(baby.getName().getString() + " "))
                .append(Component.translatable("mcaage.baby.need" + state).withStyle(color));
        for (ServerPlayer player : players) {
            player.sendSystemMessage(line);
        }
    }

    /** Called by the mother's failed/occupied nursing attempt. */
    public static void motherBusy(VillagerEntityMCA mother, VillagerEntityMCA baby) {
        if (!ElderConfig.babyNotices || !(baby.level() instanceof ServerLevel level)) {
            return;
        }
        Component line = Component.translatable("mcaage.baby.busy",
                        Component.literal(mother.getName().getString()).withStyle(ChatFormatting.WHITE),
                        Component.literal(baby.getName().getString()).withStyle(ChatFormatting.YELLOW))
                .withStyle(ChatFormatting.WHITE);
        for (ServerPlayer player : playersNear(level, baby, BUSY_RADIUS)) {
            player.sendSystemMessage(line);
        }
    }

    /** Broadcast once at the moment the baby dies of hunger. */
    public static void announceStarved(VillagerEntityMCA baby) {
        if (!(baby.level() instanceof ServerLevel level)) {
            return;
        }
        Component line = Component.translatable("mcaage.baby.starved",
                        Component.literal(baby.getName().getString()))
                .withStyle(ChatFormatting.RED);
        for (ServerPlayer player : playersNear(level, baby, ElderConfig.babyNoticeRadius)) {
            player.sendSystemMessage(line);
        }
    }

    private static List<ServerPlayer> playersNear(ServerLevel level, Entity center, double radius) {
        List<ServerPlayer> result = new ArrayList<>();
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && player.distanceToSqr(center) <= radiusSqr) {
                result.add(player);
            }
        }
        return result;
    }

    private static int unfedBabiesNear(ServerLevel level, VillagerEntityMCA baby, double radius) {
        int count = 1;
        for (VillagerEntityMCA other : level.getEntitiesOfClass(VillagerEntityMCA.class,
                baby.getBoundingBox().inflate(radius),
                candidate -> candidate != baby && BabyFeed.isBaby(candidate)
                        && BabyFeed.state(candidate) > 0)) {
            count++;
        }
        return count;
    }

    private static boolean firstDigestToday(ServerLevel level, ServerPlayer player, long today) {
        if (DIGEST_SENT.size() > DIGEST_CACHE_LIMIT) {
            DIGEST_SENT.clear();
        }
        String key = level.dimension() + "/" + today + "/" + player.getUUID();
        return DIGEST_SENT.add(key);
    }
}
