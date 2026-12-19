package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * First-contact gate for 1.1.18.
 *
 * <p>A new villager's numeric clock does not start until a non-spectator player comes within the
 * configured radius. The check is intentionally cheap: one distance test per villager on a 20-tick
 * stagger, and only while the villager is still undiscovered.</p>
 */
public final class VillagerDiscovery {
    private VillagerDiscovery() {
    }

    public static void tick(VillagerEntityMCA villager, LifespanAccess access) {
        if (!ElderConfig.discoveryFreeze) {
            markDiscovered(villager, access);
            return;
        }
        if (access.mcaage$discovered() || villager.level().isClientSide()) {
            return;
        }
        int interval = Math.max(20, ElderConfig.discoveryCheckInterval);
        // Spread the first check across the interval by entity id. Using the shared tickCount
        // alone would make every villager in a loaded village scan players on the same tick.
        if (villager.tickCount > 1
                && Math.floorMod(villager.tickCount - villager.getId(), interval) != 0) {
            return;
        }
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        double radius = Math.max(8, ElderConfig.discoveryRadius);
        double limit = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            if (player.distanceToSqr(villager) <= limit) {
                markDiscovered(villager, access);
                McaAgeMod.debug("{} discovered {} at {} blocks",
                        player.getName().getString(), villager.getName().getString(),
                        Math.sqrt(player.distanceToSqr(villager)));
                return;
            }
        }
    }

    /** Marks a villager discovered once; the caller must pass the live access object. */
    public static boolean markDiscovered(VillagerEntityMCA villager, LifespanAccess access) {
        if (access.mcaage$discovered()) {
            return false;
        }
        long today = AgeClock.day(villager.level());
        long clock = AgeClock.clock(villager.level());
        access.mcaage$setDiscovered(true);
        access.mcaage$setAnchorDay(today);
        access.mcaage$setDeathAt(-1L);
        access.mcaage$setDeathAge(-1.0);
        access.mcaage$setHistoricalDeath(false);
        access.mcaage$setProtectUntilDay(-1L);
        access.mcaage$setSettlementFromDay(today);
        access.mcaage$setLastSeenClock(clock);
        return true;
    }

    /** Convenience overload for editor and conversion paths. */
    public static boolean markDiscovered(VillagerEntityMCA villager) {
        return markDiscovered(villager, (LifespanAccess) (Object) villager);
    }
}
