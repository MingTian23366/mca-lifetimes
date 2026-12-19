package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Traits;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.1.18 lifetime layer.
 *
 * <p>The numeric age is anchored to the world clock. A discovered villager keeps ageing while its
 * chunk is unloaded; the gap is resolved on the first tick after it is loaded again. Undiscovered
 * villagers do not start their clock at all. Deaths whose moment passed while the chunk was
 * unloaded are settled through a small per-tick budget and recorded silently.</p>
 */
public final class Lifetimes {
    public static final long TICKS_PER_DAY = AgeClock.TICKS_PER_DAY;
    public static final double ADULT_AGE = 18.0;

    /** 18..40: adults carried in from an older save start below the age where the clock bites. */
    private static final int INITIAL_ADULT_SPAN = 23;
    /** Every migrant gets at least this many years left, no matter what the lifespan roll said. */
    private static final int INITIAL_LIFESPAN_MARGIN = 20;

    public static final int MAX_LIFESPAN = 100;

    /**
     * Set while an entity conversion (especially zombie -> villager) is running. The target is
     * still an ordinary undiscovered child at that point, but MCA calls {@code setAge} before the
     * lifetime fields are copied. Only that narrow window is allowed through the child freeze.
     */
    private static int conversionDepth;

    /** MCA's four childhood stages take four days each, sixteen days in total. */
    private static final double CHILDHOOD_DAYS = 16.0;

    /** A settlement that throws is retried a few times, then closed out instead of looping. */
    private static final int MAX_SETTLEMENT_FAILURES = 3;
    private static final long SETTLEMENT_RETRY = 1_200L;
    private static final Map<UUID, Integer> settlementFailures = new HashMap<>();

    private Lifetimes() {
    }

    /** Drop retry counters between worlds so one UUID cannot inherit another save's failures. */
    public static void resetSettlementFailures() {
        settlementFailures.clear();
        conversionDepth = 0;
    }

    /** Conversions are synchronous inside one server tick; clear a depth leaked by an exception. */
    public static void beginServerTick() {
        conversionDepth = 0;
    }

    public static long ticksPerYear() {
        return Math.max(1L, (long) ElderConfig.daysPerYear * TICKS_PER_DAY);
    }

    public static void beginConversion() {
        conversionDepth++;
    }

    public static void endConversion() {
        conversionDepth = Math.max(0, conversionDepth - 1);
    }

    public static boolean conversionInProgress() {
        return conversionDepth > 0;
    }

    /** Called once per server-side villager tick by the lifespan mixin. */
    public static void tick(VillagerEntityMCA villager) {
        if (villager.level().isClientSide()) {
            return;
        }

        LifespanAccess access = access(villager);
        if (!ElderConfig.discoveryFreeze) {
            VillagerDiscovery.markDiscovered(villager, access);
        } else {
            // Undiscovered villagers only need a player-distance test on the same twenty-tick
            // stagger as the age clock. This is the common case in a large, freshly loaded
            // village: do not call into the discovery scanner on all nineteen other ticks.
            if (!access.mcaage$discovered()
                    && villager.tickCount > 1
                    && Math.floorMod(villager.tickCount - villager.getId(), 20) != 0) {
                return;
            }
            VillagerDiscovery.tick(villager, access);
            if (!access.mcaage$discovered()) {
                return;
            }
        }

        // Discovery doubles as enlistment: a village guard the player has just met enters the
        // roster at zero kills with the rookie badge instead of staying an anonymous extra.
        // One pass per second is enough; this used to run for every loaded villager every tick.
        if (Math.floorMod(villager.tickCount + villager.getId(), 20) == 0) {
            SoldierService.discover(villager);
        }

        // MCA's NO_AGING trait is absolute: never let a stale death clock survive from a
        // conversion or an editor edit and kill the villager on the fast path.
        if (villager.getTraits().hasTrait(Traits.NO_AGING)) {
            if (access.mcaage$deathAt() >= 0L) {
                access.mcaage$setDeathAt(-1L);
                access.mcaage$setDeathAge(-1.0);
                access.mcaage$setHistoricalDeath(false);
            }
            return;
        }

        // The age clock only needs to run once every twenty ticks, but a scheduled death has to
        // be checked every tick for its one-second precision. Avoid two clock lookups and a
        // lifespan roll on the nineteen ticks where neither is needed; this is the hot path for
        // a large village.
        long deathAt = access.mcaage$deathAt();
        boolean due = ageDue(villager, access);
        if (deathAt < 0L && !due) {
            return;
        }
        ensureLifespan(villager, access);
        long now = AgeClock.clock(villager.level());
        long today = Math.floorDiv(now, TICKS_PER_DAY);

        // The first tick after a chunk load has no persistent "loaded" marker. A death clock
        // already in the past is an offline death only when nobody is close now. Using only the
        // persisted lastSeen is wrong when the player caused this chunk to load: the saved clock
        // can be days old even though the player is standing next to the villager.
        long lastSeen = access.mcaage$lastSeenClock();
        boolean justSeen = lastSeen != Long.MIN_VALUE && now - lastSeen <= 200L;
        if (!access.mcaage$ageTickStarted()
                && deathAt >= 0L
                && deathAt <= now) {
            // Only a death that is due right now may be treated as witnessed. A death clock
            // several days in the past belongs to the unloaded gap even if the player has just
            // walked into range and caused this chunk to load.
            if (!justSeen && deathAt >= now - 200L) {
                justSeen = DeathNotice.hasWitness(villager);
            }
            if (!justSeen) {
                access.mcaage$setHistoricalDeath(true);
            }
        }
        if (!access.mcaage$ageTickStarted()
                && deathAt >= 0L
                && deathAt <= now
                && access.mcaage$deathAge() < 0.0) {
            // A scheduled death is at the lifespan threshold; do not use the last loaded age,
            // which may be several years below the threshold after an offline gap.
            access.mcaage$setDeathAge(access.mcaage$lifespan());
        }

        if (deathAt >= 0L && deathAt <= now) {
            tickDueDeath(villager, access, now, today);
            if (villager.isRemoved() || !villager.isAlive()
                    || access.mcaage$dying() || access.mcaage$silentDeath()) {
                return;
            }
        }

        if (!due) {
            return;
        }
        access.mcaage$setAgeTickStarted(true);
        tickFull(villager, access, today, now);
    }

    private static boolean ageDue(VillagerEntityMCA villager, LifespanAccess access) {
        return !access.mcaage$ageTickStarted()
                || Math.floorMod(villager.tickCount + villager.getId(), 20) == 0;
    }

    private static void tickFull(VillagerEntityMCA villager, LifespanAccess access,
                                 long today, long now) {
        if (access.mcaage$dying() || !villager.isAlive() || villager.isRemoved()) {
            return;
        }
        int lifespan = access.mcaage$lifespan();
        if (lifespan < 1 || lifespan > MAX_LIFESPAN) {
            lifespan = LifespanTable.roll(villager.getRandom());
            access.mcaage$setLifespan(lifespan);
        }

        double years = access.mcaage$years();
        if (!Double.isFinite(years) || years < 0.0) {
            years = initialYears(villager, access, lifespan);
            access.mcaage$setYears(years);
            access.mcaage$setAnchorDay(today);
            // initialYears may raise the lifespan to this adult's minimum. Re-read it so the
            // death scheduler and the synced tooltip use the same value in the first pass.
            lifespan = access.mcaage$lifespan();
        }
        long anchor = access.mcaage$anchorDay();
        if (anchor == Long.MIN_VALUE || anchor > today) {
            // New field on an old save, or the world clock was moved backwards.
            anchor = today;
            access.mcaage$setAnchorDay(today);
        }

        long rawElapsed = Math.max(0L, today - anchor);
        AgeState state = villager.getAgeState();
        double yearsBefore = years;
        long fromDay = anchor;

        // A very long absence must not turn into a pile of corpses. Give the player a short
        // grace period and put the villager just below the limit instead.
        if (ElderConfig.offlineDeathSettlement && ElderConfig.longOfflineDays > 0
                && state == AgeState.ADULT && rawElapsed >= ElderConfig.longOfflineDays) {
            double projected = yearsBefore + rawElapsed / (double) AgeClock.daysPerYear();
            if (projected >= lifespan) {
                years = Math.max(yearsBefore, Math.min(projected, lifespan - 1.0));
                access.mcaage$setYears(years);
                access.mcaage$setAnchorDay(today);
                access.mcaage$setDeathAt(-1L);
                access.mcaage$setDeathAge(-1.0);
                access.mcaage$setHistoricalDeath(false);
                int min = Math.max(1, ElderConfig.longOfflineGraceMinDays);
                int max = Math.max(min, ElderConfig.longOfflineGraceMaxDays);
                access.mcaage$setProtectUntilDay(today + min
                        + villager.getRandom().nextInt(max - min + 1));
                McaAgeMod.log("{} returned after {} days; death deferred for {} day(s)",
                        villager.getName().getString(), rawElapsed,
                        access.mcaage$protectUntilDay() - today);
                syncAppearance(villager, access, lifespan, years);
                return;
            }
        }

        long fromClock = Math.max(AgeClock.absolute(anchor, 0), access.mcaage$lastSeenClock());
        if (access.mcaage$lastSeenClock() == Long.MIN_VALUE) {
            fromClock = AgeClock.absolute(anchor, 0);
        }
        AgeState stateBeforeAdvance = state;
        state = advance(villager, access, today, years);
        years = access.mcaage$years();
        if (stateBeforeAdvance != AgeState.ADULT && state == AgeState.ADULT) {
            // Childhood consumed the whole absence. This villager is eighteen now, not an
            // eighty-year-old who skipped straight to the grave. Reset the death clock origin
            // so a long-unloaded child cannot be reported as an offline adult death.
            yearsBefore = ADULT_AGE;
            fromDay = today;
            fromClock = now;
            access.mcaage$setDeathAt(-1L);
            access.mcaage$setDeathAge(-1.0);
            access.mcaage$setHistoricalDeath(false);
        }

        // Schedule the death even when offline settlement is disabled: the settlement mode changes
        // how a missed death is presented, not whether old age can kill at all.
        evaluateDeath(villager, access, yearsBefore, years, lifespan, today, now, fromClock,
                fromDay);

        syncAppearance(villager, access, lifespan, years);
        access.mcaage$setLastSeenClock(now);

        // Twenty-tick cadence is plenty for the service limit; the rank buffs themselves are
        // applied on the kill and on load, not here. Pass the same birthday-shifted age the HUD
        // shows, otherwise a veteran visibly 50 is refused for one more year by the service cap.
        SoldierService.tick(villager, phasedYears(villager, years));

        if (villager.getTraits().hasTrait(Traits.NO_AGING)) {
            access.mcaage$setDeathAt(-1L);
            return;
        }
        // If evaluateDeath has just decided that the moment is already past, the next tick's fast
        // path will settle it. If it decided a future moment, that path will wait for it.
    }

    private static void syncAppearance(VillagerEntityMCA villager, LifespanAccess access,
                                       int lifespan, double years) {
        double shown = phasedYears(villager, years);
        VillagerAgeSync.set(villager, (int) Math.floor(Math.min(MAX_LIFESPAN, shown)));
        VillagerAgeSync.setLifespan(villager, lifespan);

        // tickFull only runs on the staggered age clock, so a plain modulo here would fire for
        // the few villagers whose entity id happens to hit that residue. Stagger the slow pass
        // the same way the age clock is staggered, which also keeps all hair work on one tick.
        if (Math.floorMod(villager.tickCount + villager.getId(), 100) == 0) {
            int wholeYears = (int) Math.floor(shown);
            ElderHairAccess hair = (ElderHairAccess) (Object) villager;
            if (!hair.mcaage$hairOptOut()) {
                if (wholeYears < ElderConfig.elderHairThinAge) {
                    HairFix.restoreYouthful(villager);
                }
                HairFix.repairBlank(villager);
                if (hair.mcaage$hairRev() < HairFix.HAIR_REV) {
                    HairFix.apply(villager);
                    hair.mcaage$setHairRev(HairFix.HAIR_REV);
                    hair.mcaage$setHairNormalized(true);
                }
            }
            if (wholeYears >= ElderConfig.elderHairThinAge
                    || ElderHairThin.hasClaim(villager)) {
                ElderHairThin.refresh(villager, wholeYears,
                        villager.getAgeState() == AgeState.ADULT);
            }
        }

        // The caller already throttles to every twentieth tick, so the speed refresh needs no
        // further gate; the old modulo only let a fifth of the villagers through.
        SpeedRule.refresh(villager, (int) Math.floor(shown));
    }

    /**
     * Resolves the anchor into a numeric age. Returns the age state after a possible childhood
     * transition (a child that was left alone long enough grows up on the spot).
     */
    private static AgeState advance(VillagerEntityMCA villager, LifespanAccess access,
                                    long today, double years) {
        long anchor = access.mcaage$anchorDay();
        long elapsed = Math.max(0L, today - anchor);
        if (!ElderConfig.offlineAgeCatchup) {
            // Without catch-up a villager may still age one day per load, never a whole absence.
            elapsed = Math.min(elapsed, 1L);
        } else if (elapsed > 0L && ElderConfig.offlineAgeCapDays > 0) {
            elapsed = Math.min(elapsed, ElderConfig.offlineAgeCapDays);
        }

        AgeState state = villager.getAgeState();
        if (state != AgeState.ADULT) {
            double nativeYears = nativeAgeYears(villager);
            if (years < nativeYears) {
                years = nativeYears;
            }
            // MCA already increments a loaded child's native age every tick. Only add the
            // unloaded days here; otherwise a discovered child grows up twice as fast while the
            // player is standing next to it. lastSeenClock is refreshed by every loaded age pass.
            long lastSeen = access.mcaage$lastSeenClock();
            boolean wasUnloaded = lastSeen == Long.MIN_VALUE
                    || AgeClock.clock(villager.level()) - lastSeen > 200L;
            if (elapsed > 0L && wasUnloaded) {
                int maxAge = Math.max(1, AgeState.getMaxAge());
                long advance = Math.round(elapsed * (maxAge / CHILDHOOD_DAYS));
                int nativeAge = villager.getAge();
                long target = Math.min(0L, (long) nativeAge + advance);
                if (target > nativeAge) {
                    villager.setAge((int) target);
                    state = villager.getAgeState();
                    if (state == AgeState.ADULT) {
                        years = ADULT_AGE;
                    }
                }
            }
            if (years > ADULT_AGE) {
                years = ADULT_AGE;
            }
            access.mcaage$setYears(years);
            access.mcaage$setAnchorDay(today);
            return state;
        }

        if (years < ADULT_AGE) {
            years = ADULT_AGE;
        }
        if (elapsed > 0L) {
            years += elapsed * (1.0 / AgeClock.daysPerYear());
        }
        if (years >= MAX_LIFESPAN) {
            // A hundred is the ceiling; the waiting days below never push the label to 101.
            years = MAX_LIFESPAN;
        }
        access.mcaage$setYears(years);
        access.mcaage$setAnchorDay(today);
        return state;
    }

    /**
     * Decides whether a death has already happened while the villager was not loaded, or schedules
     * the next one. It deliberately does not remove the entity: the every-tick fast path owns the
     * actual settlement so the budget cannot be bypassed by a 20-tick age tick.
     */
    private static void evaluateDeath(VillagerEntityMCA villager, LifespanAccess access,
                                      double yearsBefore, double yearsAfter, int lifespan,
                                      long today, long now, long fromClock, long fromDay) {
        double shownBefore = phasedYears(villager, yearsBefore);
        double shownAfter = phasedYears(villager, yearsAfter);
        long deathAt = access.mcaage$deathAt();
        if (deathAt >= 0L) {
            if (deathAt < fromClock) {
                // The stored moment predates the last time this villager was actually seen.
                // Never invent a death before the player left; let it be re-decided.
                access.mcaage$setDeathAt(-1L);
                access.mcaage$setDeathAge(-1.0);
                access.mcaage$setHistoricalDeath(false);
                return;
            }
            if (deathAt <= now) {
                // The due-death fast path already decided whether this was witnessed. Do not
                // overwrite that decision here, otherwise a protected or already-settling death
                // can turn into a silent historical death during the 20-tick age pass. If the
                // fast path was blocked by a protection window, retain the absence reading.
                long lastSeen = access.mcaage$lastSeenClock();
                if (!access.mcaage$historicalDeath()
                        && lastSeen != Long.MIN_VALUE
                        && now - lastSeen > 200L
                        && !DeathNotice.hasWitness(villager)) {
                    access.mcaage$setHistoricalDeath(true);
                }
                if (access.mcaage$deathAge() < 0.0) {
                    // Existing 1.1.17 schedules have no deathAge. Interpolate from the last
                    // anchor instead of using the fully caught-up age, then clamp to the
                    // lifespan so an 85-year-old is never reported as 100.
                    double ageAtDeath = shownBefore
                            + Math.max(0L, deathAt - fromClock) / (double) ticksPerYear();
                    access.mcaage$setDeathAge(Math.min(lifespan, Math.max(0.0, ageAtDeath)));
                }
                return;
            }
            return;
        }

        if (shownAfter < lifespan) {
            access.mcaage$setDeathAge(-1.0);
            access.mcaage$setHistoricalDeath(false);
            return;
        }

        long deathDay = today;
        boolean historical = false;
        if (shownBefore < lifespan) {
            long daysToThreshold = (long) Math.ceil((lifespan - shownBefore)
                    * AgeClock.daysPerYear());
            deathDay = fromDay + daysToThreshold;
            if (deathDay < today) {
                historical = true;
            }
        }

        boolean forced = access.mcaage$forcedDeath();
        if (!historical && !forced && ElderConfig.naturalDeathRandomDays > 0) {
            // One rule for every natural death: at most the configured 0-2 day deferral. The old
            // extra 1-5 days for lifespan 100 made centenarians outlive the stated rule.
            deathDay += villager.getRandom().nextInt(ElderConfig.naturalDeathRandomDays + 1);
        }
        if (forced) {
            access.mcaage$setForcedDeath(false);
        }

        long at;
        if (forced) {
            // An editor-forced death is immediate even if the random hour of this day already
            // passed; otherwise it would be misread as an offline death and settled silently.
            at = now + 1L;
            historical = false;
        } else {
            at = AgeClock.absolute(deathDay,
                    villager.getRandom().nextInt(AgeClock.DUSK_LIMIT));
        }
        if (!forced && !historical && at < fromClock) {
            // The random hour of the threshold day has already passed while the player was
            // nearby. Do not kill on the next tick; move that natural death to the same hour of
            // the next day, as the plan's one-day deferral specifies.
            long nextDay = Math.floorDiv(fromClock, TICKS_PER_DAY) + 1L;
            at = AgeClock.absolute(nextDay,
                    villager.getRandom().nextInt(AgeClock.DUSK_LIMIT));
        }
        if (!forced && at <= now) {
            long lastSeen = access.mcaage$lastSeenClock();
            boolean away = lastSeen == Long.MIN_VALUE || now - lastSeen > 200L;
            if (historical) {
                // The threshold itself is already in the past; this was a real absence.
            } else if (away) {
                historical = true;
            } else {
                // The chosen hour of today has already passed while the player was nearby.
                // Do not turn a watched death into a "you were away" obituary; move it to the
                // same hour of the next day instead.
                long nextDay = Math.floorDiv(now, TICKS_PER_DAY) + 1L;
                at = AgeClock.absolute(nextDay,
                        villager.getRandom().nextInt(AgeClock.DUSK_LIMIT));
            }
        } else if (!historical) {
            // A normal future death is fine exactly where it is.
            at = Math.max(at, now + 1L);
        }

        access.mcaage$setDeathAt(at);
        // A natural death is reported at the lifespan threshold. An editor-forced death must use
        // the age the player actually left on the villager, otherwise lowering lifespan below the
        // current age would report the new lifespan instead of the age at death.
        access.mcaage$setDeathAge(forced ? Math.max(0.0, shownBefore) : lifespan);
        access.mcaage$setHistoricalDeath(historical);
    }

    /** Settles a death whose clock has arrived. Called every tick by the mixin fast path. */
    private static void tickDueDeath(VillagerEntityMCA villager, LifespanAccess access,
                                     long now, long today) {
        if (access.mcaage$dying()) {
            return;
        }
        long deathAt = access.mcaage$deathAt();
        if (deathAt < 0L || deathAt > now) {
            return;
        }
        if (access.mcaage$protectUntilDay() > today) {
            return;
        }
        boolean historical = access.mcaage$historicalDeath()
                && ElderConfig.offlineDeathSettlement;
        if (historical && !DeathSettlementBudget.tryAcquire()) {
            return;
        }

        int lifespan = access.mcaage$lifespan();
        double years = access.mcaage$years();
        int age = access.mcaage$deathAge() >= 0.0
                ? (int) Math.floor(access.mcaage$deathAge())
                : (int) Math.floor(Math.min(lifespan, Math.max(0.0, years)));
        access.mcaage$setDying(true);
        access.mcaage$setDeathAt(-1L);
        // Freeze the reported age into the entity NBT before die() saves it. Otherwise an old
        // villager whose true age is 54.8 and whose death age is 55 keeps 54 in the tombstone
        // snapshot while the obituary says 55.
        access.mcaage$setYears(age);
        try {
            if (historical) {
                DeathNotice.recordHistorical(villager, age, lifespan, deathAt);
                SilentDeath.settle(villager);
            } else {
                DeathNotice.record(villager, age, lifespan, deathAt, historical);
                dieOfOldAge(villager);
            }
        } catch (Throwable throwable) {
            access.mcaage$setDying(false);
            int failures = settlementFailures.merge(villager.getUUID(), 1, Integer::sum);
            if (failures < MAX_SETTLEMENT_FAILURES) {
                // Retry from a moment in the future. Re-arming the expired clock made the very
                // next tick fail the same way, twenty times a second, for the rest of the save.
                access.mcaage$setDeathAt(now + SETTLEMENT_RETRY);
                McaAgeMod.log("Could not settle the death of {} (attempt {}/{}): {}",
                        villager.getName().getString(), failures, MAX_SETTLEMENT_FAILURES,
                        throwable.toString());
                return;
            }
            settlementFailures.remove(villager.getUUID());
            access.mcaage$setDeathAt(-1L);
            access.mcaage$setDeathAge(-1.0);
            McaAgeMod.log("Giving up on the death of {} after {} attempts: {}",
                    villager.getName().getString(), failures, throwable.toString());
            try {
                SilentDeath.settle(villager);
            } catch (Throwable ignored) {
                villager.discard();
            }
            return;
        }
        settlementFailures.remove(villager.getUUID());
        access.mcaage$setDeathAge(-1.0);
        if (villager.isAlive() && !villager.isRemoved()) {
            access.mcaage$setDying(false);
        }
    }

    /**
     * The editor deliberately pushed age past lifespan. Schedule a visible death on the next
     * tick instead of relying on a transient forced flag: a chunk unload between the edit and the
     * next age tick must not turn that death back into a random natural one.
     */
    public static void scheduleEditorDeath(VillagerEntityMCA villager, LifespanAccess access) {
        if (villager == null || access == null || access.mcaage$dying()) {
            return;
        }
        long now = AgeClock.clock(villager.level());
        access.mcaage$setDeathAt(now + 1L);
        access.mcaage$setDeathAge(Math.max(0.0, access.mcaage$years()));
        access.mcaage$setHistoricalDeath(false);
        access.mcaage$setForcedDeath(false);
        access.mcaage$setProtectUntilDay(-1L);
        // The first-tick guard treats an old lastSeen as an offline death. This edit happened
        // while the player was standing at the villager, so keep it visible.
        access.mcaage$setLastSeenClock(now);
    }

    /** Copies the whole lifetime state when a villager turns into a zombie or is cured back. */
    public static void copyLifetime(LifespanAccess from, LifespanAccess to) {
        if (from == null || to == null) {
            return;
        }
        // Conversion creates a fresh target first. Do not overwrite its freshly rolled lifespan
        // or adult age with an uninitialised -1/0 from the other side of the conversion.
        double fromYears = from.mcaage$years();
        if (Double.isFinite(fromYears) && fromYears >= 0.0) {
            to.mcaage$setYears(fromYears);
        }
        int fromLifespan = from.mcaage$lifespan();
        if (fromLifespan >= 1 && fromLifespan <= MAX_LIFESPAN) {
            to.mcaage$setLifespan(fromLifespan);
        }
        to.mcaage$setSchema(Math.max(3, from.mcaage$schema()));
        long fromAnchor = from.mcaage$anchorDay();
        if (fromAnchor != Long.MIN_VALUE) {
            to.mcaage$setAnchorDay(fromAnchor);
        }
        long fromDeathAt = from.mcaage$deathAt();
        to.mcaage$setDeathAt(fromDeathAt >= 0L ? fromDeathAt : -1L);
        if (from.mcaage$discovered()) {
            to.mcaage$setDiscovered(true);
        }
        double fromDeathAge = from.mcaage$deathAge();
        to.mcaage$setDeathAge(fromDeathAge >= 0.0 ? fromDeathAge : -1.0);
        long fromLastSeen = from.mcaage$lastSeenClock();
        if (fromLastSeen != Long.MIN_VALUE) {
            to.mcaage$setLastSeenClock(fromLastSeen);
        }
        to.mcaage$setProtectUntilDay(from.mcaage$protectUntilDay());
        long fromSettlement = from.mcaage$settlementFromDay();
        if (fromSettlement != Long.MIN_VALUE) {
            to.mcaage$setSettlementFromDay(fromSettlement);
        }
        to.mcaage$setHistoricalDeath(from.mcaage$historicalDeath());
        to.mcaage$setForcedDeath(false);
        to.mcaage$setDying(false);
        if (from instanceof MiscarriageState fromState && to instanceof MiscarriageState toState) {
            toState.mcaage$setMiscarriageCount(fromState.mcaage$miscarriageCount());
            toState.mcaage$setRecoveryUntil(fromState.mcaage$recoveryUntil());
            toState.mcaage$setLastRoll(fromState.mcaage$lastRoll());
        }
        // A soldier who turns must keep his record: curing him afterwards cannot hand back a
        // blank kill count or drop his veteran status.
        if (from instanceof SoldierAccess fromSoldier && to instanceof SoldierAccess toSoldier) {
            toSoldier.mcaage$setKills(fromSoldier.mcaage$kills());
            toSoldier.mcaage$setVeteran(fromSoldier.mcaage$veteran());
        }
    }

    /**
     * Gives an adult that was created before the lifetime layer (or by a path that bypassed the
     * spawn hook) a real starting age. Without this every undiscovered adult would answer 18 to
     * the marriage/procreation checks, letting two eighty-year-olds pass the age-gap rule.
     */
    public static void ensureAdultYears(VillagerEntityMCA villager, LifespanAccess access) {
        if (villager.level().isClientSide() || villager.getAgeState() != AgeState.ADULT) {
            return;
        }
        double years = access.mcaage$years();
        if (Double.isFinite(years) && years >= ADULT_AGE) {
            return;
        }
        if (Double.isFinite(years) && years >= 0.0) {
            // An adult with a numeric age below eighteen is corrupt or came from an old child
            // record. Keep the marriage and pregnancy gates from treating it as a child forever.
            access.mcaage$setYears(ADULT_AGE);
            access.mcaage$setAnchorDay(AgeClock.day(villager.level()));
            return;
        }
        int lifespan = access.mcaage$lifespan();
        if (lifespan < 1 || lifespan > MAX_LIFESPAN) {
            lifespan = LifespanTable.roll(villager.getRandom());
            access.mcaage$setLifespan(lifespan);
        }
        access.mcaage$setYears(initialYears(villager, access, lifespan));
        access.mcaage$setAnchorDay(AgeClock.day(villager.level()));
    }

    /** Numeric age used by marriage/pregnancy gates and by the editor. */
    public static double years(VillagerEntityMCA villager) {
        LifespanAccess access = access(villager);
        double years = access.mcaage$years();
        if (Double.isFinite(years) && years >= 0.0) {
            return years;
        }
        if (!villager.level().isClientSide()) {
            ensureAdultYears(villager, access);
            years = access.mcaage$years();
            if (Double.isFinite(years) && years >= 0.0) {
                return years;
            }
        }
        if (villager.getAgeState() == AgeState.ADULT) {
            return ADULT_AGE;
        }
        return nativeAgeYears(villager);
    }

    /**
     * Age as the player sees it: the stored age plus the villager's own birthday offset. Every
     * player-facing rule (gate checks, service limit, death notice, grave age, hair thinning)
     * reads this so a villager the HUD calls 18 is never told they are still 17.
     */
    public static double shownYears(VillagerEntityMCA villager) {
        return phasedYears(villager, years(villager));
    }

    /**
     * The birthday spreads the year's anniversary across the year instead of moving every
     * villager on the same world day. The offset is derived from the UUID, so old saves need no
     * new field and no migration. Children keep the plain age; otherwise a newborn would show
     * one year old within minutes.
     */
    public static double phasedYears(VillagerEntityMCA villager, double years) {
        return shownYears(villager.getUUID(), years);
    }

    /** Same birthday offset from a saved UUID, for records that outlive the entity. */
    public static double shownYears(UUID uuid, double years) {
        if (years < ADULT_AGE) {
            return years;
        }
        int days = AgeClock.daysPerYear();
        if (days <= 0) {
            return years;
        }
        int phase = (uuid.hashCode() & 0x7FFFFFFF) % days;
        return years + phase / (double) days;
    }

    public static int lifespan(VillagerEntityMCA villager) {
        LifespanAccess access = access(villager);
        int value = access.mcaage$lifespan();
        if (value < 1 || value > MAX_LIFESPAN) {
            value = LifespanTable.roll(villager.getRandom());
            access.mcaage$setLifespan(value);
        }
        return value;
    }

    private static void ensureLifespan(VillagerEntityMCA villager, LifespanAccess access) {
        int lifespan = access.mcaage$lifespan();
        if (lifespan < 1 || lifespan > MAX_LIFESPAN) {
            access.mcaage$setLifespan(LifespanTable.roll(villager.getRandom()));
        }
    }

    private static double initialYears(VillagerEntityMCA villager, LifespanAccess access,
                                       int lifespan) {
        if (villager.getAgeState() != AgeState.ADULT) {
            return nativeAgeYears(villager);
        }
        // A mature village carried in from a world created before this layer used to be spread
        // over 18..60, which put a quarter of it within a fortnight of the grave. Keep the whole
        // intake young, and lift any lifespan roll that would still cut a migrant down early.
        double years = ADULT_AGE + villager.getRandom().nextInt(INITIAL_ADULT_SPAN);
        int floor = Math.min(MAX_LIFESPAN, (int) Math.ceil(years) + INITIAL_LIFESPAN_MARGIN);
        if (lifespan < floor) {
            access.mcaage$setLifespan(floor);
        }
        return years;
    }

    private static double nativeAgeYears(VillagerEntityMCA villager) {
        int nativeAge = villager.getVisualAge();
        int maxAge = Math.max(1, AgeState.getMaxAge());
        if (nativeAge >= 0) {
            return ADULT_AGE;
        }
        double progress = (nativeAge + maxAge) / (double) maxAge;
        return Math.max(0.0, Math.min(ADULT_AGE, progress * ADULT_AGE));
    }

    private static LifespanAccess access(VillagerEntityMCA villager) {
        return (LifespanAccess) (Object) villager;
    }

    private static void dieOfOldAge(VillagerEntityMCA villager) {
        if (!(villager.level() instanceof ServerLevel level) || villager.isRemoved()) {
            return;
        }
        if (!villager.isAlive()) {
            // MCA already started the death animation; it removes the entity itself.
            return;
        }
        var source = level.damageSources().generic();
        villager.hurtServer(level, source, villager.getMaxHealth() + 1000.0F);
        if (villager.isAlive()) {
            villager.die(source);
        }
        if (villager.isAlive()) {
            McaAgeMod.log("{} did not die cleanly; removing it", villager.getName().getString());
            villager.remove(Entity.RemovalReason.KILLED);
        }
    }
}
