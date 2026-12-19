package com.mcamod.age;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MCA Lifetimes 1.3.0+26.2 bootstrap: world-clock numeric age, the calendar line, the four elder speed
 * bands, the editor lifespan row, the 1.1.24 baby/romance rules and the 1.1.33 prison layer.
 * Requires MCA 8.2.2's four-argument graveyard lookup.
 */
public final class McaAgeMod implements ModInitializer {
    /** Fabric mod id. */
    public static final String MOD_ID = "lifetimes";
    /**
     * Kept as {@code mca-age} so existing assets, the baby_food tag, saved hair ids and old
     * texture references continue to resolve after the mod id change.
     */
    public static final String RESOURCE_NAMESPACE = "mca-age";

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static void log(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void debug(String message, Object... args) {
        LOGGER.debug(message, args);
    }

    @Override
    public void onInitialize() {
        ElderConfig.load();
        SetAgePayload.register();
        SetLifespanPayload.register();
        PrisonEligibilityQuery.register();
        PrisonEligibilityReply.register();
        SoldierKills.register();
        SoldierCommand.register();
        CalendarNotifier.register();
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            Lifetimes.beginServerTick();
            DeathSettlementBudget.beginTick(server.getTickCount());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            DeathNotice.tick(server);
            SilentDeath.tick(server);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                CalendarNotifier.onRespawn(newPlayer));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                CalendarNotifier.onDisconnect(handler.player));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            CalendarNotifier.reset();
            DeathNotice.reset();
            DeathSettlementBudget.reset();
            Lifetimes.resetSettlementFailures();
            SilentDeath.reset();
            BabyNotice.reset();
            MarriageCooldown.reset();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(DeathNotice::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            DeathNotice.flushWitness();
            DeathNotice.save();
        });
        log("MCA Lifetimes 1.3.0+26.2 loaded; {} days/year after age 18, pregnancy {} days, "
                        + "calendar {}, elder speed {}, discovery freeze {} ({} blocks), "
                        + "offline death settlement {} ({} per tick), pregnancy icon {}, "
                        + "baby wall guard {}, nurse penalty {}, marriage {}/{} gap {} lineage {}, "
                        + "prison {} (slow {}, escape {} blocks)",
                ElderConfig.daysPerYear, ElderConfig.pregnancyDays, ElderConfig.calendarHud,
                ElderConfig.elderSpeed, ElderConfig.discoveryFreeze, ElderConfig.discoveryRadius,
                ElderConfig.offlineDeathSettlement, ElderConfig.offlineDeathSettlePerTick,
                ElderConfig.pregnancyIcon, ElderConfig.babyWallGuard,
                ElderConfig.babyNurseSpeedPenalty, ElderConfig.marriageAgeMale,
                ElderConfig.marriageAgeFemale, ElderConfig.romanceMaxAgeGap,
                ElderConfig.lineageMarriageDepth, ElderConfig.prisonEnabled,
                ElderConfig.prisonSlowPenalty, ElderConfig.prisonEscapeDistance);
    }
}

