package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.MemoryModuleTypeMCA;
import net.conczin.mca.entity.ai.MoveState;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.server.world.data.Building;
import net.conczin.mca.server.world.data.Village;
import net.conczin.mca.server.world.data.VillageManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side prison rules. MCA already defines the {@code prison} building type; this class only
 * finds that building, assigns one real bed to one prisoner, and keeps the sentence on the loaded
 * prisoner. There is deliberately no global prisoner list and no {@code getAllEntities()} scan.
 */
public final class PrisonManager {

    /** One prison bed is one slot. */
    private static final int MAX_SCAN_VOLUME = 32_768;
    private static final int VILLAGE_SEARCH_RADIUS = 256;
    private static final int BED_REPAIR_INTERVAL = 100;
    private static final double INTERACT_RANGE_SQR = 64.0;

    private PrisonManager() {
    }

    /**
     * The same admission rules as {@link #imprison}, without reserving a bed or touching state.
     * Used by the client eligibility query so a non-resident adult never gets a dead button.
     */
    public static boolean canImprison(VillagerEntityMCA villager, ServerPlayer player) {
        if (!(villager.level() instanceof ServerLevel level) || !villager.isAlive()) {
            return false;
        }
        if (player == null || player.isSpectator() || player.level() != level
                || player.distanceToSqr(villager) > INTERACT_RANGE_SQR) {
            return false;
        }
        if (!ElderConfig.prisonEnabled || !isAdult(villager) || isPregnant(villager)) {
            return false;
        }
        PrisonerAccess access = access(villager);
        if (access.mcaage$isPrisoner()) {
            return false;
        }
        Village village = villageForResident(level, villager);
        if (village == null || !isResident(village, villager.getUUID())) {
            return false;
        }
        // Intake scans beds and standing spots; a village without a finished prison can never pass
        // that scan, so the button must not appear there in the first place.
        return village.getBuildingsOfType("prison").anyMatch(Building::isComplete);
    }

    public static boolean imprison(VillagerEntityMCA villager, ServerPlayer player, int days) {
        return imprison(villager, player, days, false);
    }

    /** Adds days to a running sentence; a life prisoner cannot be extended by any option. */
    public static boolean extend(VillagerEntityMCA villager, ServerPlayer player, int days) {
        return imprison(villager, player, days, true);
    }

    private static boolean imprison(VillagerEntityMCA villager, ServerPlayer player, int days,
                                    boolean extend) {
        if (!(villager.level() instanceof ServerLevel level) || !villager.isAlive()) {
            return false;
        }
        if (player == null || player.isSpectator() || player.level() != level
                || player.distanceToSqr(villager) > INTERACT_RANGE_SQR) {
            if (player != null) {
                actionBar(player, "mcaage.prison.too_far");
            }
            return false;
        }
        if (!ElderConfig.prisonEnabled) {
            player.sendSystemMessage(Component.translatable("mcaage.prison.disabled"));
            return false;
        }

        PrisonerAccess access = access(villager);
        if (access.mcaage$isPrisoner()) {
            if (extend) {
                return extendSentence(villager, player, access, days);
            }
            player.sendSystemMessage(Component.translatable("mcaage.prison.already", villager.getName()));
            return false;
        }
        if (!isAdult(villager)) {
            actionBar(player, "mcaage.prison.adult_only");
            return false;
        }
        if (isPregnant(villager)) {
            player.sendSystemMessage(Component.translatable("mcaage.prison.pregnant"));
            return false;
        }

        Village village = villageForResident(level, villager);
        if (village == null) {
            player.sendSystemMessage(Component.translatable("mcaage.prison.no_prison"));
            return false;
        }
        if (!isResident(village, villager.getUUID())) {
            player.sendSystemMessage(Component.translatable("mcaage.prison.not_resident"));
            return false;
        }

        Building prison = null;
        BlockPos bed = null;
        BlockPos spot = null;
        int lastBeds = 0;
        int lastOccupied = 0;
        boolean sawBeds = false;
        boolean sawFreeBed = false;
        for (Building candidate : prisonsByDistance(village, villager.blockPosition())) {
            List<BlockPos> beds = beds(level, candidate);
            if (beds.isEmpty()) {
                continue;
            }
            sawBeds = true;
            lastBeds = Math.max(lastBeds, beds.size());
            Set<BlockPos> occupied = occupiedBeds(level, candidate, villager);
            lastOccupied = Math.max(lastOccupied, occupied.size());
            BlockPos free = findFreeBed(beds, occupied);
            if (free == null) {
                continue;
            }
            sawFreeBed = true;
            BlockPos safe = findInsideSpot(level, candidate, villager, free);
            if (safe == null) {
                continue;
            }
            prison = candidate;
            bed = free;
            spot = safe;
            break;
        }
        if (prison == null) {
            if (!sawBeds) {
                player.sendSystemMessage(Component.translatable("mcaage.prison.no_prison"));
            } else if (sawFreeBed) {
                player.sendSystemMessage(Component.translatable("mcaage.prison.no_spot"));
            } else {
                actionBar(player, "mcaage.prison.beds_full", lastOccupied, lastBeds);
            }
            return false;
        }

        // -1 means life; every other value is a fixed number of days. sendSystemMessage below
        // reports the chosen term, never the raw pile of ticks, so no clamping is needed.
        long releaseAt = days < 0 ? -1L : PrisonClock.addDays(AgeClock.clock(level), days);
        GlobalPos oldHome = villager.getMCABrain()
                .getMemoryInternal(MemoryModuleType.HOME)
                .orElse(null);
        if (oldHome != null
                && oldHome.dimension().equals(level.dimension())
                && insideBounds(prison, oldHome.pos())) {
            oldHome = null;
        }

        access.mcaage$setPrison(level.dimension(), prison.getId(), spot,
                prison.getPos0(), prison.getPos1(), releaseAt, oldHome);
        access.mcaage$setPrisonBed(bed);

        villager.getNavigation().stop();
        villager.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        villager.setDeltaMovement(Vec3.ZERO);
        villager.setPersistenceRequired();
        villager.setTarget(null);
        villager.getVillagerBrain().setMoveState(MoveState.MOVE, player);
        // MCA's leave-job routes were the reason a jailed guard kept pacing at the bars: the job
        // stays on him, so the patrol behaviour still runs. Dropping the profession instead would
        // make the next roster pass promote a replacement, and the village would end up with one
        // guard more after every sentence. Staying memory is the narrow lever: it stops the walk
        // target without touching the roster.
        villager.getBrain().setMemory(MemoryModuleTypeMCA.STAYING, true);

        // The bed is the temporary home, not a village-wide bed claim. A bed already owned by a
        // normal resident was excluded above, so nobody is evicted to make room.
        villager.getMCABrain().setMemory(
                MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed));
        village.updateResident(villager);
        // A prison is deliberately `noBeds`; the normal resident-home claim can reject it. The
        // authoritative claim records the one bed this prisoner owns without assigning any other
        // building or evicting a normal resident.
        village.recordHomeClaim(villager.getUUID(), GlobalPos.of(level.dimension(), bed));

        SpeedRule.refresh(villager, VillagerAgeSync.currentYears(villager));
        if (days < 0 || days >= 20) {
            MoodShift.minimum(villager);
        } else {
            MoodShift.shift(villager, days <= 1 ? -1 : -2);
        }

        level.playSound(null, spot, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendSystemMessage(days < 0
                ? Component.translatable("mcaage.prison.arrested_forever", villager.getName())
                : Component.translatable("mcaage.prison.arrested", villager.getName(), PrisonClock.duration(days)));
        return true;
    }

    /** Adds to the live release stamp; the bed, home and mood are deliberately left alone. */
    private static boolean extendSentence(VillagerEntityMCA villager, ServerPlayer player,
                                          PrisonerAccess access, int days) {
        long now = AgeClock.clock(villager.level());
        long releaseAt = access.mcaage$prisonReleaseGameTime();
        if (releaseAt == 0L) {
            releaseAt = now;
        }
        if (releaseAt < 0L) {
            player.sendSystemMessage(Component.translatable(
                    "mcaage.prison.already_forever", villager.getName()));
            return false;
        }
        if (days < 0) {
            access.mcaage$setPrisonRelease(-1L);
            player.sendSystemMessage(Component.translatable(
                    "mcaage.prison.extended_forever"));
            return true;
        }
        long next = PrisonClock.addDays(Math.max(releaseAt, now), days);
        access.mcaage$setPrisonRelease(next);
        player.sendSystemMessage(Component.translatable("mcaage.prison.extended",
                villager.getName(), PrisonClock.duration(days), PrisonClock.remainingDays(next, now)));
        return true;
    }

    public static boolean release(VillagerEntityMCA villager, ServerPlayer actor) {
        return release(villager, actor, ReleaseReason.MANUAL, true);
    }

    private static boolean release(VillagerEntityMCA villager, ServerPlayer actor, ReleaseReason reason) {
        return release(villager, actor, reason, true);
    }

    private static boolean release(VillagerEntityMCA villager, ServerPlayer actor, ReleaseReason reason,
                                   boolean allowDimensionReturn) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return false;
        }
        PrisonerAccess access = access(villager);
        if (!access.mcaage$isPrisoner()) {
            if (actor != null) {
                actor.sendSystemMessage(Component.translatable("mcaage.prison.not_prisoner", villager.getName()));
            }
            return false;
        }
        if (actor != null && (actor.level() != level
                || actor.distanceToSqr(villager) > INTERACT_RANGE_SQR)) {
            actionBar(actor, "mcaage.prison.too_far");
            return false;
        }

        GlobalPos oldHome = access.mcaage$oldHome();
        int buildingId = access.mcaage$prisonBuildingId();
        BlockPos prisonPos = access.mcaage$prisonPos();
        BlockPos min = access.mcaage$prisonMin();
        BlockPos max = access.mcaage$prisonMax();
        ResourceKey<Level> prisonDimension = access.mcaage$prisonDimension();
        boolean sameDimension = prisonDimension == null || prisonDimension.equals(level.dimension());

        Building prison = sameDimension
                ? findPrisonInLevel(level, prisonPos != null ? prisonPos : villager.blockPosition(), buildingId)
                : null;
        if (prison != null) {
            min = prison.getPos0();
            max = prison.getPos1();
        }

        // A prisoner who ended up in another dimension is returned to the prison first, so the
        // normal release path can restore the original village and home in the right level.
        if (!sameDimension && allowDimensionReturn
                && reason != ReleaseReason.DEATH && prisonDimension != null) {
            MinecraftServer server = level.getServer();
            ServerLevel prisonLevel = server == null ? null : server.getLevel(prisonDimension);
            if (prisonLevel == null || prisonPos == null) {
                return returnFailed(villager, actor, reason);
            }
            boolean moved = villager.teleportTo(prisonLevel,
                    prisonPos.getX() + 0.5, prisonPos.getY(), prisonPos.getZ() + 0.5,
                    Set.of(), villager.getYRot(), villager.getXRot(), false);
            if (moved) {
                // One retry only. If a broken teleport leaves the entity in the old level,
                // finish the release locally instead of recursing forever.
                access.mcaage$setPrisonReturnFailures(0);
                return release(villager, null, reason, false);
            }
            return returnFailed(villager, actor, reason);
        }

        // Lock the village before teleporting. The old home can be outside the normal village
        // search radius; re-finding the village after the teleport used to lose the resident-home
        // cleanup and leave the prison bed occupied forever.
        Village prisonVillage = villageForRelease(villager, level, prisonDimension, prisonPos, buildingId);
        if (prisonVillage == null) {
            // Last-resort cleanup: a moved/rebuilt prison can lose its building id. Resolve the
            // current village after teleporting so a stale bed claim is still released.
            prisonVillage = Village.findNearest(villager).orElse(null);
        }

        access.mcaage$clearPrison();
        SpeedRule.refresh(villager, VillagerAgeSync.currentYears(villager));
        if (reason != ReleaseReason.DEATH) {
            MoodShift.overjoyed(villager);
        }
        villager.setTarget(null);
        villager.getNavigation().stop();

        // The old home may be in another dimension. Move there before picking an exit so the
        // villager is not released next to the prison in a dimension they no longer live in.
        ServerLevel releaseLevel = level;
        boolean movedHome = false;
        if (reason != ReleaseReason.DEATH
                && oldHome != null
                && !oldHome.dimension().equals(level.dimension())) {
            MinecraftServer server = level.getServer();
            ServerLevel homeLevel = server == null ? null : server.getLevel(oldHome.dimension());
            if (homeLevel != null && !insideBounds(min, max, oldHome.pos())) {
                BlockPos safeHome = homeSpot(homeLevel, villager, oldHome.pos());
                if (safeHome != null && villager.teleportTo(homeLevel,
                        safeHome.getX() + 0.5, safeHome.getY(), safeHome.getZ() + 0.5,
                        Set.of(), villager.getYRot(), villager.getXRot(), false)) {
                    releaseLevel = homeLevel;
                    movedHome = true;
                }
            }
        }

        // A released villager should go back to the bed it had before intake. Only when that home
        // is gone do we step just outside the prison, then fall back to the player or the square.
        boolean homeInPrison = oldHome != null
                && oldHome.dimension().equals(releaseLevel.dimension())
                && oldHome.dimension().equals(level.dimension())
                && insideBounds(min, max, oldHome.pos());
        BlockPos exit = null;
        if (!movedHome
                && oldHome != null
                && oldHome.dimension().equals(releaseLevel.dimension())
                && !homeInPrison) {
            exit = homeSpot(releaseLevel, villager, oldHome.pos());
        }
        if (!movedHome
                && exit == null
                && releaseLevel.dimension().equals(level.dimension())
                && insideBounds(min, max, villager.blockPosition())) {
            exit = findOutsideSpot(releaseLevel, min, max, villager);
        }
        if (!movedHome
                && exit == null
                && actor != null
                && actor.level() == releaseLevel
                && !(releaseLevel.dimension().equals(level.dimension())
                && insideBounds(min, max, actor.blockPosition()))) {
            exit = actor.blockPosition();
        }

        Village membershipVillage = movedHome
                ? Village.findNearest(villager).orElse(prisonVillage)
                : prisonVillage;
        BlockPos villageCenter = membershipVillage == null ? null : new BlockPos(
                membershipVillage.getCenter().getX(),
                membershipVillage.getCenter().getY(),
                membershipVillage.getCenter().getZ());
        if (!movedHome
                && exit == null
                && releaseLevel.dimension().equals(level.dimension())
                && villageCenter != null
                && !insideBounds(min, max, villageCenter)) {
            exit = villageCenter;
        }
        if (!movedHome && exit != null) {
            villager.teleportTo(releaseLevel,
                    exit.getX() + 0.5, exit.getY(), exit.getZ() + 0.5,
                    Set.of(), villager.getYRot(), villager.getXRot(), false);
            villager.setDeltaMovement(Vec3.ZERO);
            villager.getNavigation().stop();
        } else if (reason != ReleaseReason.DEATH && !movedHome) {
            McaAgeMod.log("Prison release found no safe exit for {} at {} (bounds {}..{})",
                    villager.getName().getString(), villager.blockPosition(), min, max);
        }

        boolean restoredHome = oldHome != null
                && oldHome.dimension().equals(releaseLevel.dimension())
                && !homeInPrison;
        if (restoredHome) {
            villager.getMCABrain().setMemory(MemoryModuleType.HOME, oldHome);
        } else {
            villager.getMCABrain().eraseMemory(MemoryModuleType.HOME);
        }
        villager.getVillagerBrain().setMoveState(MoveState.MOVE, actor);
        villager.getBrain().eraseMemory(MemoryModuleTypeMCA.STAYING);

        if (prisonVillage != null) {
            if (movedHome && membershipVillage != null && membershipVillage != prisonVillage) {
                // The old home is in another village: do not leave a second roster entry behind.
                prisonVillage.removeResident(villager);
            } else if (!prisonVillage.updateResident(villager) && restoredHome) {
                // Another villager took the old bed while this one was locked up. Do not leave a
                // brain HOME that no longer belongs to this villager.
                villager.getMCABrain().eraseMemory(MemoryModuleType.HOME);
            }
        }
        if (membershipVillage != null && membershipVillage != prisonVillage) {
            membershipVillage.updateResident(villager);
        }

        Component message = switch (reason) {
            case DISABLED -> Component.translatable(
                    "mcaage.prison.disabled_release", villager.getName());
            case EXPIRED -> Component.translatable(
                    "mcaage.prison.expired", villager.getName());
            default -> Component.translatable("mcaage.prison.released", villager.getName());
        };
        if (reason != ReleaseReason.DISABLED) {
            message = message.copy().withStyle(ChatFormatting.GREEN);
        }
        if (actor != null) {
            actor.sendSystemMessage(message);
        } else if (reason != ReleaseReason.DEATH) {
            notifyNearby(releaseLevel, villager, message);
        }
        if (reason != ReleaseReason.DEATH) {
            releaseLevel.playSound(null, villager.blockPosition(), SoundEvents.IRON_DOOR_OPEN,
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }

    /**
     * Keep the prison state intact when the cross-dimension return cannot be completed. The
     * loaded-prisoner tick will retry; clearing here would strand the villager in the wrong level.
     */
    private static boolean returnFailed(VillagerEntityMCA villager, ServerPlayer actor,
                                        ReleaseReason reason) {
        PrisonerAccess access = access(villager);
        int failures = access.mcaage$prisonReturnFailures() + 1;
        access.mcaage$setPrisonReturnFailures(failures);
        if (actor != null) {
            actor.sendSystemMessage(Component.translatable("mcaage.prison.return_failed"));
        }
        if (failures == 1 || Math.floorMod(failures, 5) == 0) {
            McaAgeMod.log("Prison return failed for {} (attempt {}); state kept for retry",
                    villager.getName().getString(), failures);
        }
        if (failures >= 3 && actor == null) {
            // A manual release keeps retrying; a background release must not stay stuck forever.
            // Try the old home dimension first, then release in place as the last safe fallback.
            GlobalPos oldHome = access.mcaage$oldHome();
            MinecraftServer server = villager.level().getServer();
            ServerLevel homeLevel = oldHome == null || server == null
                    ? null : server.getLevel(oldHome.dimension());
            if (homeLevel != null) {
                BlockPos spot = homeSpot(homeLevel, villager, oldHome.pos());
                if (spot != null && villager.teleportTo(homeLevel,
                        spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5,
                        Set.of(), villager.getYRot(), villager.getXRot(), false)) {
                    access.mcaage$setPrisonReturnFailures(0);
                    return release(villager, null, reason, false);
                }
            }
            McaAgeMod.log("Prison return fallback released {} in place after {} attempts",
                    villager.getName().getString(), failures);
            access.mcaage$setPrisonReturnFailures(0);
            return release(villager, null, reason, false);
        }
        return false;
    }

    /**
     * Called once every 20 ticks for a loaded prisoner. The normal MCA brain still handles
     * movement; this only repairs expiry, pregnancy, a broken bed/building, and a real escape.
     */
    public static void tick(VillagerEntityMCA villager) {
        if (!(villager.level() instanceof ServerLevel level) || !villager.isAlive()) {
            return;
        }
        PrisonerAccess access = access(villager);
        if (!access.mcaage$isPrisoner()) {
            return;
        }
        if (!ElderConfig.prisonEnabled) {
            release(villager, null, ReleaseReason.DISABLED);
            return;
        }
        ResourceKey<Level> prisonDimension = access.mcaage$prisonDimension();
        if (prisonDimension != null && !prisonDimension.equals(level.dimension())) {
            release(villager, null, ReleaseReason.INVALID);
            return;
        }

        long releaseAt = access.mcaage$prisonReleaseGameTime();
        if (releaseAt == 0L || (releaseAt > 0L && AgeClock.clock(level) >= releaseAt)) {
            release(villager, null, ReleaseReason.EXPIRED);
            return;
        }
        if (isPregnant(villager)) {
            release(villager, null, ReleaseReason.PREGNANT);
            return;
        }

        BlockPos bed = access.mcaage$prisonBed();
        if (bed == null || !isBedHead(level, bed)) {
            if (!repairBed(villager, access, level)) {
                release(villager, null, ReleaseReason.INVALID);
            }
            return;
        }

        // The full building check is the 100-tick pass. The 20-tick path only checks the bed block
        // and keeps the prisoner's home/slow state, so a loaded prison costs a handful of ops.
        if (Math.floorMod(villager.tickCount, BED_REPAIR_INTERVAL) == 0) {
            BlockPos anchor = access.mcaage$prisonPos();
            Building prison = findPrisonInLevel(level,
                    anchor != null ? anchor : villager.blockPosition(),
                    access.mcaage$prisonBuildingId());
            if (prison == null || !insideBounds(prison, bed)) {
                if (!repairBed(villager, access, level)) {
                    release(villager, null, ReleaseReason.INVALID);
                }
                return;
            }
            if (!insideBounds(prison, villager.blockPosition())) {
                BlockPos spot = access.mcaage$prisonPos();
                double escape = Math.max(16, ElderConfig.prisonEscapeDistance);
                if (spot == null || spot.distSqr(villager.blockPosition()) > escape * escape) {
                    release(villager, null, ReleaseReason.INVALID);
                } else {
                    villager.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                    villager.setDeltaMovement(Vec3.ZERO);
                    villager.getNavigation().stop();
                }
                return;
            }
        }

        if (villager.getVillagerBrain().getMoveState() != MoveState.MOVE) {
            villager.getVillagerBrain().setMoveState(MoveState.MOVE, null);
        }
        // Re-asserted because MCA clears the memory on some command paths; a prisoner that loses
        // it starts pacing the cell again.
        villager.getBrain().setMemory(MemoryModuleTypeMCA.STAYING, true);
        SpeedRule.refresh(villager, VillagerAgeSync.currentYears(villager));

        GlobalPos home = GlobalPos.of(level.dimension(), bed);
        Optional<GlobalPos> current = villager.getMCABrain()
                .getMemoryInternal(MemoryModuleType.HOME);
        if (current.isEmpty() || !current.get().equals(home)) {
            villager.getMCABrain().setMemory(MemoryModuleType.HOME, home);
        }

        BlockPos spot = access.mcaage$prisonPos();
        if (spot == null) {
            release(villager, null, ReleaseReason.INVALID);
            return;
        }
        double escape = Math.max(16, ElderConfig.prisonEscapeDistance);
        if (spot.distSqr(villager.blockPosition()) > escape * escape) {
            villager.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            villager.setDeltaMovement(Vec3.ZERO);
            villager.getNavigation().stop();
        } else if (villager.distanceToSqr(bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5) > 4.0) {
            villager.getNavigation().moveTo(
                    bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5, 0.6);
        }
    }

    /** Death cleanup only clears the prison state. MCA's own {@code die} path calls
     * {@code Residency.leaveVillage}, which removes the resident and its home claim. */
    public static void onDeath(VillagerEntityMCA villager) {
        if (!(villager.level() instanceof ServerLevel)) {
            return;
        }
        PrisonerAccess access = access(villager);
        if (!access.mcaage$isPrisoner()) {
            return;
        }
        // MCA schedules finalizeDeath for the next server tick, after this entity NBT has already
        // been cleared. Retain the cell bounds transiently so the tombstone relocation still sees
        // them, without leaving prison NBT inside the resurrectable tombstone snapshot.
        access.mcaage$markPrisonDeath(access.mcaage$prisonMin(), access.mcaage$prisonMax());
        access.mcaage$clearPrison();
        SpeedRule.refresh(villager, VillagerAgeSync.currentYears(villager));
    }

    /** A prisoner who dies inside the cell gets a tombstone outside it, or no tombstone at all. */
    public static BlockPos tombstoneSpot(VillagerEntityMCA villager, ServerLevel level, BlockPos fallback) {
        if (!(villager instanceof PrisonerAccess access)) {
            return fallback;
        }
        boolean prisoner = access.mcaage$isPrisoner();
        BlockPos min = prisoner ? access.mcaage$prisonMin() : access.mcaage$deathPrisonMin();
        BlockPos max = prisoner ? access.mcaage$prisonMax() : access.mcaage$deathPrisonMax();
        if (min == null || max == null || !insideBounds(min, max, villager.blockPosition())) {
            return fallback;
        }
        return findOutsideSpot(level, min, max, villager);
    }

    /** True while a dead prisoner still needs the delayed tombstone relocation. */
    public static boolean hasPrisonDeath(VillagerEntityMCA villager) {
        return villager instanceof PrisonerAccess access
                && (access.mcaage$isPrisoner()
                || (access.mcaage$deathPrisonMin() != null && access.mcaage$deathPrisonMax() != null));
    }

    private static boolean repairBed(VillagerEntityMCA villager, PrisonerAccess access,
                                       ServerLevel level) {
        BlockPos anchor = access.mcaage$prisonPos();
        Building prison = findPrisonInLevel(level,
                anchor != null ? anchor : villager.blockPosition(),
                access.mcaage$prisonBuildingId());
        if (prison == null) {
            return false;
        }
        Village village = villageAt(level, anchor != null ? anchor : villager.blockPosition());
        BlockPos bed = findFreeBed(beds(level, prison), occupiedBeds(level, prison, villager));
        if (bed == null) {
            return false;
        }
        access.mcaage$setPrisonBed(bed);
        villager.getMCABrain().setMemory(
                MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed));
        if (village != null) {
            village.updateResident(villager);
            village.recordHomeClaim(villager.getUUID(), GlobalPos.of(level.dimension(), bed));
        }
        return true;
    }

    private static PrisonerAccess access(VillagerEntityMCA villager) {
        return (PrisonerAccess) (Object) villager;
    }

    private static List<Building> prisonsByDistance(Village village, BlockPos anchor) {
        return village.getBuildingsOfType("prison")
                .filter(Building::isComplete)
                .sorted(Comparator.comparingDouble(building ->
                        building.getCenter().distSqr(anchor)))
                .toList();
    }

    private static Village villageForRelease(VillagerEntityMCA villager, ServerLevel currentLevel,
                                             ResourceKey<Level> prisonDimension, BlockPos prisonPos,
                                             int buildingId) {
        ServerLevel targetLevel = currentLevel;
        if (prisonDimension != null && !prisonDimension.equals(currentLevel.dimension())) {
            MinecraftServer server = currentLevel.getServer();
            targetLevel = server == null ? null : server.getLevel(prisonDimension);
            if (targetLevel == null) {
                return null;
            }
        }
        BlockPos anchor = prisonPos != null ? prisonPos : villager.blockPosition();
        Village nearest = villageAt(targetLevel, anchor);
        if (buildingId >= 0) {
            boolean known = nearest != null
                    && nearest.getBuilding(buildingId)
                    .filter(PrisonManager::isPrisonBuilding)
                    .isPresent();
            if (!known) {
                Village found = VillageManager.get(targetLevel).findVillages(village ->
                                village.getBuilding(buildingId)
                                        .filter(PrisonManager::isPrisonBuilding)
                                        .isPresent())
                        .findFirst()
                        .orElse(null);
                if (found != null) {
                    return found;
                }
            }
        }
        return nearest;
    }

    private static Building findPrisonInLevel(ServerLevel level, BlockPos anchor, int buildingId) {
        VillageManager manager = VillageManager.get(level);
        Building nearest = manager.findNearestVillage(anchor, VILLAGE_SEARCH_RADIUS)
                .flatMap(village -> village.getBuilding(buildingId))
                .filter(building -> isPrisonBuilding(building) && insideBounds(building, anchor))
                .orElse(null);
        if (nearest != null) {
            return nearest;
        }
        // A prison built just outside the village search radius still belongs to the village by
        // resident list. Fall back to a tiny all-village lookup instead of losing the building.
        return manager.findVillages(village -> village.getBuilding(buildingId)
                        .filter(building -> isPrisonBuilding(building) && insideBounds(building, anchor))
                        .isPresent())
                .map(village -> village.getBuilding(buildingId).orElse(null))
                .filter(building -> building != null && insideBounds(building, anchor))
                .findFirst()
                .orElse(null);
    }

    private static boolean isPrisonBuilding(Building building) {
        return building.isComplete() && "prison".equals(building.getType());
    }

    private static Village villageAt(ServerLevel level, BlockPos anchor) {
        return VillageManager.get(level)
                .findNearestVillage(anchor, VILLAGE_SEARCH_RADIUS)
                .orElse(null);
    }

    private static boolean isResident(Village village, UUID uuid) {
        return village.getResidentsUUIDs().anyMatch(uuid::equals);
    }

    /**
     * Bed positions in the prison. A vanilla bed occupies two positions; only the head half is
     * counted as one slot. The full AABB scan is capped; oversized buildings use MCA's recorded
     * bed blocks instead.
     */
    private static List<BlockPos> beds(ServerLevel level, Building prison) {
        BlockPos a = prison.getPos0();
        BlockPos b = prison.getPos1();
        if (a == null || b == null) {
            return List.of();
        }
        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX());
        int maxY = Math.max(a.getY(), b.getY());
        int maxZ = Math.max(a.getZ(), b.getZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_SCAN_VOLUME) {
            return recordedBeds(level, prison);
        }

        List<BlockPos> heads = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    if (insideBounds(prison, cursor) && isBedHead(level, cursor)) {
                        heads.add(cursor.immutable());
                    }
                }
            }
        }
        if (heads.isEmpty()) {
            return recordedBeds(level, prison);
        }
        return heads;
    }

    private static List<BlockPos> recordedBeds(ServerLevel level, Building prison) {
        List<BlockPos> heads = new ArrayList<>();
        for (Map.Entry<Identifier, List<BlockPos>> entry : prison.getBlocks().entrySet()) {
            Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(entry.getKey());
            if (block.isEmpty() || !(block.get() instanceof BedBlock)) {
                continue;
            }
            for (BlockPos pos : entry.getValue()) {
                if (pos != null && insideBounds(prison, pos) && isBedHead(level, pos)) {
                    heads.add(pos.immutable());
                }
            }
        }
        return heads;
    }

    private static boolean isBedHead(ServerLevel level, BlockPos bed) {
        if (bed == null || !level.isLoaded(bed)) {
            return false;
        }
        BlockState state = level.getBlockState(bed);
        return state.getBlock() instanceof BedBlock
                && state.getValue(BedBlock.PART) == BedPart.HEAD;
    }

    private static BlockPos findFreeBed(List<BlockPos> beds, Set<BlockPos> occupied) {
        for (BlockPos bed : beds) {
            if (!occupied.contains(bed)) {
                return bed;
            }
        }
        return null;
    }

    /**
     * Only prisoners occupy cell beds. A prison is registered with {@code "noBeds"}, so MCA never
     * hands its beds out as homes; a leftover home claim from an already released villager is
     * stale data and must not lock the cell shut.
     */
    private static Set<BlockPos> occupiedBeds(ServerLevel level, Building prison,
                                               VillagerEntityMCA self) {
        Set<BlockPos> occupied = new HashSet<>();
        BlockPos a = prison.getPos0();
        BlockPos b = prison.getPos1();
        if (a == null || b == null) {
            return occupied;
        }
        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX());
        int maxY = Math.max(a.getY(), b.getY());
        int maxZ = Math.max(a.getZ(), b.getZ());
        AABB box = new AABB(minX, minY - 1, minZ, maxX + 1, maxY + 2, maxZ + 1);
        for (VillagerEntityMCA other : level.getEntitiesOfClass(VillagerEntityMCA.class, box)) {
            if (other == self || !other.isAlive()) {
                continue;
            }
            if (other instanceof PrisonerAccess prisoner && prisoner.mcaage$isPrisoner()) {
                BlockPos otherBed = prisoner.mcaage$prisonBed();
                if (otherBed != null && insideBounds(a, b, otherBed)) {
                    occupied.add(otherBed.immutable());
                }
            }
        }
        return occupied;
    }

    private static BlockPos findInsideSpot(ServerLevel level, Building prison, VillagerEntityMCA villager,
                                           BlockPos preferred) {
        BlockPos origin = villager.blockPosition();
        BlockPos a = prison.getPos0();
        BlockPos b = prison.getPos1();
        if (a == null || b == null) {
            return null;
        }
        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX());
        int maxY = Math.max(a.getY(), b.getY());
        int maxZ = Math.max(a.getZ(), b.getZ());

        // The assigned bed is the cell anchor. Searching three blocks around it keeps a prisoner in
        // the same cell as the bed even when the prison has several floors or an outside corridor.
        if (preferred != null) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        BlockPos feet = preferred.offset(dx, dy, dz);
                        if (!insideBounds(prison, feet) || !isStandingSpot(level, villager, feet)) {
                            continue;
                        }
                        double distance = feet.distSqr(origin);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = feet;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }

        // A hand-built palace can be larger than the bed scan budget. Do not walk a million
        // positions on the server thread; a missing spot is safer than a multi-second freeze.
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_SCAN_VOLUME) {
            return null;
        }

        // Prefer the lowest safe floor. This avoids picking the prison roof when the villager is
        // standing outside at roof height.
        for (int y = minY; y <= maxY; y++) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos feet = new BlockPos(x, y, z);
                    if (insideBounds(prison, feet) && isStandingSpot(level, villager, feet)) {
                        double distance = feet.distSqr(origin);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = feet;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * A bed block itself is not a standing position. Look at the bed cell and its immediate
     * neighbours so the released villager lands beside the bed instead of inside it.
     */
    private static BlockPos homeSpot(ServerLevel level, VillagerEntityMCA villager, BlockPos home) {
        if (home == null) {
            return null;
        }
        if (!level.isLoaded(home)) {
            return home;
        }
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos feet = home.offset(dx, dy, dz);
                    if (isStandingSpot(level, villager, feet)) {
                        return feet;
                    }
                }
            }
        }
        // Loaded but no safe cell next to the bed (for example the bed is sealed in a wall). Do not
        // teleport the villager into the bed block; let the caller pick an outside spot instead.
        return null;
    }

    private static boolean insideBounds(Building building, BlockPos pos) {
        if (building == null) {
            return false;
        }
        return insideBounds(building.getPos0(), building.getPos1(), pos);
    }

    private static boolean insideBounds(BlockPos a, BlockPos b, BlockPos pos) {
        if (a == null || b == null || pos == null) {
            return false;
        }
        return pos.getX() >= Math.min(a.getX(), b.getX()) && pos.getX() <= Math.max(a.getX(), b.getX())
                && pos.getY() >= Math.min(a.getY(), b.getY()) && pos.getY() <= Math.max(a.getY(), b.getY())
                && pos.getZ() >= Math.min(a.getZ(), b.getZ()) && pos.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    /**
     * Nearest safe block just outside a prison, used when a released villager is still behind a
     * closed iron door. Only the outer rings are scanned, so this stays cheap even for a large
     * building. Three blocks below the floor and two above it are included because a hillside prison
     * often has its only walkable ground a terrace lower; the sky check keeps releases out of caves.
     */
    private static BlockPos findOutsideSpot(ServerLevel level, BlockPos a, BlockPos b,
                                            VillagerEntityMCA villager) {
        if (a == null || b == null) {
            return null;
        }
        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX());
        int maxZ = Math.max(a.getZ(), b.getZ());
        BlockPos origin = villager.blockPosition();

        for (int ring = 1; ring <= 6; ring++) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = minX - ring - 1; x <= maxX + ring + 1; x++) {
                for (int z = minZ - ring - 1; z <= maxZ + ring + 1; z++) {
                    // Skip the interior and the one-block shell. A roof block directly above the
                    // shell must never count as "outside"; otherwise a released prisoner can be
                    // teleported onto the prison roof.
                    if (insideFootprint(a, b, x, z, 1)) {
                        continue;
                    }
                    for (int y = minY - 3; y <= minY + 2; y++) {
                        BlockPos feet = new BlockPos(x, y, z);
                        if (insideBounds(a, b, feet)
                                || !level.canSeeSky(feet)
                                || !isStandingSpot(level, villager, feet)) {
                            continue;
                        }
                        double distance = feet.distSqr(origin);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = feet;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static boolean insideFootprint(BlockPos a, BlockPos b, int x, int z, int margin) {
        if (a == null || b == null) {
            return false;
        }
        return x >= Math.min(a.getX(), b.getX()) - margin
                && x <= Math.max(a.getX(), b.getX()) + margin
                && z >= Math.min(a.getZ(), b.getZ()) - margin
                && z <= Math.max(a.getZ(), b.getZ()) + margin;
    }

    private static boolean isStandingSpot(ServerLevel level, VillagerEntityMCA villager, BlockPos feet) {
        if (!level.isLoaded(feet) || !level.isLoaded(feet.above()) || !level.isLoaded(feet.below())) {
            return false;
        }

        BlockState floor = level.getBlockState(feet.below());
        if (floor.getCollisionShape(level, feet.below()).isEmpty()) {
            return false;
        }

        BlockState lower = level.getBlockState(feet);
        BlockState upper = level.getBlockState(feet.above());
        if (!lower.getCollisionShape(level, feet).isEmpty()
                || !upper.getCollisionShape(level, feet.above()).isEmpty()) {
            return false;
        }
        if (!lower.getFluidState().isEmpty() || !upper.getFluidState().isEmpty()) {
            return false;
        }

        double width = villager.getBbWidth();
        double height = villager.getBbHeight();
        AABB box = new AABB(
                feet.getX() + 0.5 - width / 2.0,
                feet.getY(),
                feet.getZ() + 0.5 - width / 2.0,
                feet.getX() + 0.5 + width / 2.0,
                feet.getY() + height,
                feet.getZ() + 0.5 + width / 2.0);
        return level.noCollision(villager, box);
    }

    private static boolean isAdult(VillagerEntityMCA villager) {
        int years = VillagerAgeSync.currentYears(villager);
        if (years > 0) {
            return years >= Lifetimes.ADULT_AGE;
        }
        return villager.getAgeState() == AgeState.ADULT;
    }

    private static boolean isPregnant(VillagerEntityMCA villager) {
        if (villager.getRelationships() == null) {
            return false;
        }
        var pregnancy = villager.getRelationships().getPregnancy();
        return pregnancy != null && pregnancy.isPregnant();
    }

    /**
     * MCA's findNearest uses the village border, which can miss a resident standing just outside
     * it (or a prison built outside it). Prefer the roster that actually contains this UUID, then
     * keep the old nearest-village fallback for an unconverted save.
     */
    private static Village villageForResident(ServerLevel level, VillagerEntityMCA villager) {
        Village nearest = Village.findNearest(villager).orElse(null);
        if (nearest != null && isResident(nearest, villager.getUUID())) {
            return nearest;
        }
        try {
            return VillageManager.get(level).findVillages(
                            village -> isResident(village, villager.getUUID()))
                    .findFirst().orElse(nearest);
        } catch (Throwable ignored) {
            return nearest;
        }
    }

    private static void actionBar(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable(key, args));
    }

    private static void notifyNearby(ServerLevel level, VillagerEntityMCA villager, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(villager) <= 32.0 * 32.0) {
                player.sendSystemMessage(message);
            }
        }
    }

    public enum ReleaseReason {
        MANUAL,
        EXPIRED,
        INVALID,
        PREGNANT,
        DISABLED,
        DEATH
    }
}
