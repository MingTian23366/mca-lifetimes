package com.mcamod.age.mixin;

import com.mcamod.age.AgeClock;
import com.mcamod.age.BabyFeed;
import com.mcamod.age.BabyFeedAccess;
import com.mcamod.age.BabyFeedSync;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderHairAccess;
import com.mcamod.age.HairFix;
import com.mcamod.age.LifespanAccess;
import com.mcamod.age.LifespanTable;
import com.mcamod.age.Lifetimes;
import com.mcamod.age.McaAgeMod;
import com.mcamod.age.NurseState;
import com.mcamod.age.OriginalHair;
import com.mcamod.age.PrisonData;
import com.mcamod.age.PrisonManager;
import com.mcamod.age.PrisonerAccess;
import com.mcamod.age.SoldierAccess;
import com.mcamod.age.SoldierSync;
import com.mcamod.age.SurnameAccess;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ZombieVillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerEntityMCA.class)
public abstract class VillagerLifespanMixin implements LifespanAccess, BabyFeedAccess, SurnameAccess,
        ElderHairAccess, NurseState, PrisonerAccess, SoldierAccess {
    @Unique
    private double mcaageYears = -1.0;

    @Unique
    private int mcaageLifespan;

    @Unique
    private boolean mcaageDying;

    @Unique
    private long mcaageAnchorDay = Long.MIN_VALUE;

    @Unique
    private long mcaageDeathAt = -1L;

    @Unique
    private boolean mcaageDiscovered;

    @Unique
    private int mcaageSchema;

    @Unique
    private double mcaageDeathAge = -1.0;

    @Unique
    private long mcaageLastSeenClock = Long.MIN_VALUE;

    @Unique
    private long mcaageProtectUntilDay = -1L;

    @Unique
    private long mcaageSettlementFromDay = Long.MIN_VALUE;

    @Unique
    private boolean mcaageHistoricalDeath;

    @Unique
    private boolean mcaageForcedDeath;

    @Unique
    private int mcaageAllowAgeSetDepth;

    @Unique
    private boolean mcaageSilentDeath;

    /** Last server tick at which this entity was seen loaded; MIN_VALUE means a fresh load. */
    @Unique
    private long mcaageLastLoadedTick = Long.MIN_VALUE;

    /** Non-persistent: has the first age tick of this load already run? */
    @Unique
    private boolean mcaageAgeTickStarted;

    @Unique
    private String mcaageSurname = "";

    @Unique
    private boolean mcaageSurnameLocked;

    @Unique
    private long mcaageLastFedDay = Long.MIN_VALUE;

    @Unique
    private boolean mcaageFeedAttempted;

    @Unique
    private long mcaageLastNoticeDay = Long.MIN_VALUE;

    @Unique
    private long mcaageNurseDay = Long.MIN_VALUE;

    @Unique
    private int mcaageNurseSlot = -1;

    @Unique
    private long mcaageNursedDay = Long.MIN_VALUE;

    @Unique
    private boolean mcaagePrisoner;

    @Unique
    private int mcaagePrisonBuildingId = -1;

    @Unique
    private BlockPos mcaagePrisonPos;

    @Unique
    private BlockPos mcaagePrisonBed;

    @Unique
    private BlockPos mcaagePrisonMin;

    @Unique
    private BlockPos mcaagePrisonMax;

    @Unique
    private long mcaagePrisonReleaseGameTime;

    @Unique
    private ResourceKey<Level> mcaagePrisonDimension;

    @Unique
    private GlobalPos mcaagePrisonOldHome;

    /** Non-persistent: failed cross-dimension return attempts for the current load. */
    @Unique
    private int mcaagePrisonReturnFailures;

    /** Non-persistent: cell bounds retained just long enough for the delayed tombstone pass. */
    @Unique
    private BlockPos mcaageDeathPrisonMin;

    @Unique
    private BlockPos mcaageDeathPrisonMax;

    @Unique
    private String mcaageElderHair = "";

    @Unique
    private int mcaageKills;

    @Unique
    private boolean mcaageVeteran;

    @Unique
    private boolean mcaageOriginalHairCaptured;

    @Unique
    private String mcaageOriginalHairId = "";

    @Unique
    private String mcaageOriginalHairStyle = "";

    @Unique
    private String mcaageOriginalHairBase = "";

    @Unique
    private String mcaageOriginalHairBangs = "";

    @Unique
    private String mcaageOriginalHairBack = "";

    @Unique
    private String mcaageOriginalHairFront = "";

    @Unique
    private String mcaageOriginalHairExtra = "";

    @Unique
    private boolean mcaageHairNormalized;

    /** Bumped when the hair policy has to re-check a villager, so old saves get one more pass. */
    @Unique
    private int mcaageHairRev;

    /** Set when the player edits an old villager's hair in MCA's editor; auto-thinning then stays away. */
    @Unique
    private boolean mcaageHairOptOut;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mcaage$defineSyncedAge(SynchedEntityData.Builder builder, CallbackInfo ci) {
        // Slots come from this builder; the class-tree registry can hand the same id out twice in
        // a big pack, and a duplicate aborts the entity constructor.
        VillagerAgeSync.define(builder);
        BabyFeedSync.define(builder);
        PrisonData.define(builder);
        SoldierSync.define(builder);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void mcaage$allowAgeRead(ValueInput input, CallbackInfo ci) {
        mcaageAllowAgeSetDepth++;
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$readLifetime(ValueInput input, CallbackInfo ci) {
        mcaageYears = input.getDoubleOr("mcaageYears", -1.0);
        mcaageLifespan = input.getIntOr("mcaageLifespan", 0);
        mcaageDying = false;
        mcaageAnchorDay = input.getLongOr("mcaageAnchorDay", Long.MIN_VALUE);
        mcaageDeathAt = input.getLongOr("mcaageDeathAt", -1L);
        mcaageSurname = input.getStringOr("mcaageSurname", "");
        mcaageSurnameLocked = input.getBooleanOr("mcaageSurnameLocked", false);
        mcaageLastFedDay = input.getLongOr("mcaageLastFedDay", Long.MIN_VALUE);
        mcaageFeedAttempted = input.getBooleanOr("mcaageFeedAttempted", false);
        mcaageLastNoticeDay = input.getLongOr("mcaageLastNoticeDay", Long.MIN_VALUE);
        mcaageNurseDay = input.getLongOr("mcaageNurseDay", Long.MIN_VALUE);
        mcaageNurseSlot = input.getIntOr("mcaageNurseSlot", -1);
        mcaageNursedDay = input.getLongOr("mcaageNursedDay", Long.MIN_VALUE);
        mcaageElderHair = input.getStringOr("mcaageElderHair", "");
        mcaageOriginalHairCaptured = input.getBooleanOr("mcaageOriginalHairCaptured", false);
        mcaageOriginalHairId = input.getStringOr("mcaageOriginalHairId", "");
        mcaageOriginalHairStyle = input.getStringOr("mcaageOriginalHairStyle", "");
        mcaageOriginalHairBase = input.getStringOr("mcaageOriginalHairBase", "");
        mcaageOriginalHairBangs = input.getStringOr("mcaageOriginalHairBangs", "");
        mcaageOriginalHairBack = input.getStringOr("mcaageOriginalHairBack", "");
        mcaageOriginalHairFront = input.getStringOr("mcaageOriginalHairFront", "");
        mcaageOriginalHairExtra = input.getStringOr("mcaageOriginalHairExtra", "");
        mcaageHairNormalized = input.getBooleanOr("mcaageHairNormalized", false);
        mcaageHairRev = input.getIntOr("mcaageHairRev", 0);
        mcaageHairOptOut = input.getBooleanOr("mcaageHairOptOut", false);
        mcaageKills = input.getIntOr("mcaageKills", 0);
        mcaageVeteran = input.getBooleanOr("mcaageVeteran", false);
        mcaagePrisoner = input.getBooleanOr("mcaage_prisoner", false);
        mcaagePrisonBuildingId = input.getIntOr("mcaage_prison_building", -1);
        mcaagePrisonReleaseGameTime = input.getLongOr("mcaage_prison_release", 0L);
        // Saves written before the release field existed stored 0 for an active sentence. Such a
        // prisoner must become life, never an instant release on the first tick.
        if (mcaagePrisoner && mcaagePrisonReleaseGameTime == 0L) {
            mcaagePrisonReleaseGameTime = -1L;
        }
        mcaagePrisonPos = mcaage$readPos(input.getLongOr("mcaage_prison_pos", Long.MIN_VALUE));
        mcaagePrisonBed = mcaage$readPos(input.getLongOr("mcaage_prison_bed", Long.MIN_VALUE));
        mcaagePrisonMin = mcaage$readPos(input.getLongOr("mcaage_prison_min", Long.MIN_VALUE));
        mcaagePrisonMax = mcaage$readPos(input.getLongOr("mcaage_prison_max", Long.MIN_VALUE));
        mcaagePrisonDimension = mcaage$readDimension(input.getStringOr("mcaage_prison_dim", ""));
        String oldHomeDimension = input.getStringOr("mcaage_old_home_dim", "");
        long oldHomePos = input.getLongOr("mcaage_old_home_pos", Long.MIN_VALUE);
        ResourceKey<Level> oldHomeKey = mcaage$readDimension(oldHomeDimension);
        mcaagePrisonOldHome = oldHomeKey != null && oldHomePos != Long.MIN_VALUE
                ? GlobalPos.of(oldHomeKey, BlockPos.of(oldHomePos))
                : null;
        mcaageDiscovered = input.getBooleanOr("mcaageDiscovered", false);
        mcaageSchema = input.getIntOr("mcaageSchema", 0);
        mcaageDeathAge = input.getDoubleOr("mcaageDeathAge", -1.0);
        mcaageLastSeenClock = input.getLongOr("mcaageLastSeenClock", Long.MIN_VALUE);
        mcaageProtectUntilDay = input.getLongOr("mcaageProtectUntilDay", -1L);
        mcaageSettlementFromDay = input.getLongOr("mcaageSettlementFromDay", Long.MIN_VALUE);
        mcaageHistoricalDeath = input.getBooleanOr("mcaageHistoricalDeath", false);
        mcaageForcedDeath = false;
        mcaageSilentDeath = false;
        mcaageLastLoadedTick = Long.MIN_VALUE;
        mcaageAgeTickStarted = false;
        mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1);

        // Quietly migrate the 1.0.1 birth-day/lifespan pair. Old school/education keys are
        // deliberately left untouched in the save but are no longer read by any code.
        long oldBirthDay = input.getLongOr("mcaAgeBirthDay", Long.MIN_VALUE);
        int oldLifespan = input.getIntOr("mcaAgeLifespan", 0);
        if (mcaageYears < 0.0 && oldBirthDay != Long.MIN_VALUE && oldLifespan > 0) {
            VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
            // Saves written before 1.0.1 used raw game time for the birthday; move that day
            // counter onto the overworld calendar once, exactly as the old reader did.
            if (!input.getBooleanOr("mcaAgeCalendar", false)) {
                long calendarDay = self.level().getOverworldClockTime() / 24_000L;
                long gameDay = self.level().getLevelData().getGameTime() / 24_000L;
                long drift = calendarDay - gameDay;
                if (drift > 0L) {
                    oldBirthDay += drift;
                }
            }
            int oldDayUnit = Math.max(1, input.getIntOr("mcaAgeDayUnit", 12));
            int oldBabyUnit = Math.max(1, input.getIntOr("mcaAgeBabyUnit", oldDayUnit));
            boolean oldBabyClock = input.getBooleanOr("mcaAgeBaby", false);
            long now = self.level().getOverworldClockTime() / 24_000L;
            long elapsed = Math.max(0L, now - oldBirthDay);
            if (oldBabyClock) {
                long slowSpan = 3L * oldBabyUnit;
                mcaageYears = elapsed < slowSpan
                        ? elapsed / (double) oldBabyUnit
                        : 3.0 + (elapsed - slowSpan) / (double) oldDayUnit;
            } else {
                mcaageYears = elapsed / (double) oldDayUnit;
            }
            mcaageLifespan = Math.max(80, Math.min(100, oldLifespan));
        }
        mcaage$migrateSchema();
        mcaage$syncInitialAge((VillagerEntityMCA) (Object) this);
        SoldierSync.set((VillagerEntityMCA) (Object) this, mcaageKills, mcaageVeteran);
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.prisonerAccessor(), mcaagePrisoner);
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.releaseAccessor(),
                        mcaagePrisoner ? mcaagePrisonReleaseGameTime : 0L);
    }

    /** Seed both synced fields before the entity is first tracked, so the editor never shows a
     * stale 18/100 while an undiscovered villager is still waiting for its first age pass. */
    @Unique
    private void mcaage$syncInitialAge(VillagerEntityMCA self) {
        if (mcaageLifespan > 0) {
            VillagerAgeSync.setLifespan(self, mcaageLifespan);
        }
        if (mcaageYears >= 0.0) {
            VillagerAgeSync.set(self, (int) Math.floor(Math.min(100.0,
                    Lifetimes.phasedYears(self, mcaageYears))));
        }
    }

    private void mcaage$migrateSchema() {
        if (mcaageSchema >= 3) {
            if (mcaageSettlementFromDay == Long.MIN_VALUE) {
                mcaageSettlementFromDay = AgeClock.day(((VillagerEntityMCA) (Object) this).level());
            }
            if (mcaageLastSeenClock == Long.MIN_VALUE) {
                mcaageLastSeenClock = AgeClock.clock(((VillagerEntityMCA) (Object) this).level());
            }
            return;
        }

        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        long today = AgeClock.day(self.level());
        long now = AgeClock.clock(self.level());
        mcaageSchema = 3;
        mcaageDiscovered = ElderConfig.oldSaveDiscovered;
        mcaageSettlementFromDay = today;
        mcaageLastSeenClock = now;
        mcaageHistoricalDeath = false;
        mcaageDeathAge = -1.0;
        mcaageProtectUntilDay = -1L;

        // A save that predates the lifespan field has 0 here. Roll it before the over-lifespan
        // check, otherwise an old adult with no lifespan would be misclassified as safe and then
        // die immediately once ensureLifespan rolls a value below its age.
        if (mcaageLifespan < 1 || mcaageLifespan > Lifetimes.MAX_LIFESPAN) {
            mcaageLifespan = LifespanTable.roll(self.getRandom());
        }

        // 1.1.17 could already have a death clock in the past. Never let that clock survive the
        // upgrade: either give an over-lifespan villager a short grace period, or re-decide it on
        // the next full age tick.
        if (mcaageLifespan > 0 && mcaageYears >= mcaageLifespan) {
            int min = Math.max(1, ElderConfig.longOfflineGraceMinDays);
            int max = Math.max(min, ElderConfig.longOfflineGraceMaxDays);
            int days = min + self.getRandom().nextInt(max - min + 1);
            mcaageProtectUntilDay = today + days;
            mcaageDeathAt = -1L;
            mcaageDeathAge = -1.0;
            mcaageDying = false;
            McaAgeMod.log("{} migrated as over-lifespan; death grace {} day(s)",
                    self.getName().getString(), days);
        } else if (mcaageDeathAt >= 0L) {
            // Unknown old schedule: forget it and let the 1.1.18 scheduler decide.
            mcaageDeathAt = -1L;
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$writeLifetime(ValueOutput output, CallbackInfo ci) {
        if (mcaageYears >= 0.0) {
            output.putDouble("mcaageYears", mcaageYears);
        }
        // A fresh baby can already own a rolled lifespan while its numeric age is still unset.
        // Tying the two together made that roll re-roll on every reload.
        if (mcaageLifespan > 0) {
            output.putInt("mcaageLifespan", mcaageLifespan);
        }
        if (mcaageAnchorDay != Long.MIN_VALUE) {
            output.putLong("mcaageAnchorDay", mcaageAnchorDay);
        }
        if (mcaageDeathAt >= 0L) {
            output.putLong("mcaageDeathAt", mcaageDeathAt);
        }
        if (mcaageHistoricalDeath) {
            output.putBoolean("mcaageHistoricalDeath", true);
        }
        if (mcaageSchema > 0) {
            output.putInt("mcaageSchema", mcaageSchema);
        }
        output.putBoolean("mcaageDiscovered", mcaageDiscovered);
        if (mcaageDeathAge >= 0.0) {
            output.putDouble("mcaageDeathAge", mcaageDeathAge);
        }
        if (mcaageLastSeenClock != Long.MIN_VALUE) {
            output.putLong("mcaageLastSeenClock", mcaageLastSeenClock);
        }
        if (mcaageProtectUntilDay >= 0L) {
            output.putLong("mcaageProtectUntilDay", mcaageProtectUntilDay);
        }
        if (mcaageSettlementFromDay != Long.MIN_VALUE) {
            output.putLong("mcaageSettlementFromDay", mcaageSettlementFromDay);
        }
        if (!mcaageSurname.isEmpty()) {
            output.putString("mcaageSurname", mcaageSurname);
        }
        if (mcaageSurnameLocked) {
            output.putBoolean("mcaageSurnameLocked", true);
        }
        if (mcaageLastFedDay != Long.MIN_VALUE) {
            output.putLong("mcaageLastFedDay", mcaageLastFedDay);
        }
        if (mcaageFeedAttempted) {
            output.putBoolean("mcaageFeedAttempted", true);
        }
        if (mcaageLastNoticeDay != Long.MIN_VALUE) {
            output.putLong("mcaageLastNoticeDay", mcaageLastNoticeDay);
        }
        if (mcaageNurseDay != Long.MIN_VALUE) {
            output.putLong("mcaageNurseDay", mcaageNurseDay);
        }
        if (mcaageNurseSlot >= 0) {
            output.putInt("mcaageNurseSlot", mcaageNurseSlot);
        }
        if (mcaageNursedDay != Long.MIN_VALUE) {
            output.putLong("mcaageNursedDay", mcaageNursedDay);
        }
        if (!mcaageElderHair.isEmpty()) {
            output.putString("mcaageElderHair", mcaageElderHair);
        }
        if (mcaageOriginalHairCaptured) {
            output.putBoolean("mcaageOriginalHairCaptured", true);
            put(output, "mcaageOriginalHairId", mcaageOriginalHairId);
            put(output, "mcaageOriginalHairStyle", mcaageOriginalHairStyle);
            put(output, "mcaageOriginalHairBase", mcaageOriginalHairBase);
            put(output, "mcaageOriginalHairBangs", mcaageOriginalHairBangs);
            put(output, "mcaageOriginalHairBack", mcaageOriginalHairBack);
            put(output, "mcaageOriginalHairFront", mcaageOriginalHairFront);
            put(output, "mcaageOriginalHairExtra", mcaageOriginalHairExtra);
        }
        if (mcaageHairNormalized) {
            output.putBoolean("mcaageHairNormalized", true);
        }
        if (mcaageHairRev != 0) {
            output.putInt("mcaageHairRev", mcaageHairRev);
        }
        if (mcaageHairOptOut) {
            output.putBoolean("mcaageHairOptOut", true);
        }
        if (mcaageKills > 0) {
            output.putInt("mcaageKills", mcaageKills);
        }
        if (mcaageVeteran) {
            output.putBoolean("mcaageVeteran", true);
        }
        if (mcaagePrisoner) {
            output.putBoolean("mcaage_prisoner", true);
            output.putInt("mcaage_prison_building", mcaagePrisonBuildingId);
            output.putLong("mcaage_prison_release", mcaagePrisonReleaseGameTime);
            if (mcaagePrisonPos != null) {
                output.putLong("mcaage_prison_pos", mcaagePrisonPos.asLong());
            }
            if (mcaagePrisonBed != null) {
                output.putLong("mcaage_prison_bed", mcaagePrisonBed.asLong());
            }
            if (mcaagePrisonMin != null) {
                output.putLong("mcaage_prison_min", mcaagePrisonMin.asLong());
            }
            if (mcaagePrisonMax != null) {
                output.putLong("mcaage_prison_max", mcaagePrisonMax.asLong());
            }
            if (mcaagePrisonDimension != null) {
                output.putString("mcaage_prison_dim",
                        mcaagePrisonDimension.identifier().toString());
            }
            if (mcaagePrisonOldHome != null) {
                output.putString("mcaage_old_home_dim",
                        mcaagePrisonOldHome.dimension().identifier().toString());
                output.putLong("mcaage_old_home_pos", mcaagePrisonOldHome.pos().asLong());
            }
        }
    }

    private static void put(ValueOutput output, String key, String value) {
        if (value != null && !value.isEmpty()) {
            output.putString(key, value);
        }
    }

    @Inject(method = "convertTo", at = @At("RETURN"))
    private void mcaage$copyLifetimeToZombie(EntityType<?> type, ConversionParams params,
                                             EntitySpawnReason reason,
                                             ConversionParams.AfterConversion<?> after,
                                             CallbackInfoReturnable<Mob> cir) {
        if (cir.getReturnValue() instanceof ZombieVillagerEntityMCA zombie) {
            Lifetimes.copyLifetime((LifespanAccess) (Object) this,
                    (LifespanAccess) (Object) zombie);
        }
    }

    @Inject(method = "setAge", at = @At("HEAD"), cancellable = true)
    private void mcaage$freezeUndiscoveredChildAge(int age, CallbackInfo ci) {
        if (!ElderConfig.discoveryFreeze || !ElderConfig.discoveryFreezeChildren
                || mcaageDiscovered || mcaageAllowAgeSetDepth > 0
                || Lifetimes.conversionInProgress()) {
            return;
        }
        // MCA's natural birth sets the newborn to TODDLER before the entity is added to the
        // world, while schema and numeric age are still at their construction defaults. That
        // first assignment is part of spawning, not ageing, and must not be frozen.
        if (mcaageSchema <= 0 && mcaageYears < 0.0) {
            return;
        }
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        AgeState state = self.getAgeState();
        if (state == AgeState.BABY || state == AgeState.TODDLER
                || state == AgeState.CHILD || state == AgeState.TEEN) {
            ci.cancel();
        }
    }

    @Inject(method = "setBaby", at = @At("HEAD"))
    private void mcaage$allowSetBaby(boolean baby, CallbackInfo ci) {
        mcaageAllowAgeSetDepth++;
    }

    @Inject(method = "setBaby", at = @At("RETURN"))
    private void mcaage$endSetBaby(boolean baby, CallbackInfo ci) {
        mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1);
    }

    @Inject(method = "readAdditionalSaveDataForEditor", at = @At("HEAD"))
    private void mcaage$allowEditorRead(net.minecraft.nbt.CompoundTag nbt, CallbackInfo ci) {
        mcaageAllowAgeSetDepth++;
    }

    @Inject(method = "readAdditionalSaveDataForEditor", at = @At("RETURN"))
    private void mcaage$endEditorRead(net.minecraft.nbt.CompoundTag nbt, CallbackInfo ci) {
        mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mcaage$tickLifetime(CallbackInfo ci) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        // The lifetime, hunger and prison layers are server-authoritative. Avoid three client
        // dispatches per villager per tick; synced entity data already keeps the client current.
        if (self.level().isClientSide()) {
            return;
        }
        Lifetimes.tick(self);
        if (!self.isAlive() || self.isRemoved()) {
            return;
        }
        BabyFeed.tick(self);
        if (Math.floorMod(self.tickCount, 20) == 0) {
            PrisonManager.tick(self);
        }
    }

    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void mcaage$allowSpawnAge(ServerLevelAccessor level, DifficultyInstance difficulty,
                                      EntitySpawnReason reason, SpawnGroupData spawnData,
                                      CallbackInfoReturnable<SpawnGroupData> cir) {
        mcaageAllowAgeSetDepth++;
    }

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void mcaage$startBabyClock(ServerLevelAccessor level, DifficultyInstance difficulty,
                                      EntitySpawnReason reason, SpawnGroupData spawnData,
                                      CallbackInfoReturnable<SpawnGroupData> cir) {
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1);
        if (mcaageSchema <= 0 && mcaageYears < 0.0) {
            // Only a genuinely new entity gets the new-save schema here. Old 1.1.17 saves have a
            // numeric age and are migrated by readAdditionalSaveData, even if finalizeSpawn is
            // called for them by a loader.
            mcaageSchema = 3;
        }
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.CONVERSION) {
            mcaageDiscovered = true;
        }
        if (mcaageSettlementFromDay == Long.MIN_VALUE) {
            mcaageSettlementFromDay = AgeClock.day(self.level());
        }
        if (mcaageLastSeenClock == Long.MIN_VALUE) {
            mcaageLastSeenClock = AgeClock.clock(self.level());
        }
        if (mcaageLifespan <= 0) {
            // The lifespan is decided when the villager first appears, not when it dies.
            mcaageLifespan = LifespanTable.roll(self.getRandom());
        }
        if (mcaageYears < 0.0 && self.getAgeState() == AgeState.ADULT
                && (reason == EntitySpawnReason.CONVERSION
                || reason == EntitySpawnReason.SPAWN_ITEM_USE)) {
            // Cured zombie villagers and spawn eggs should not arrive as sudden elders.
            mcaageYears = 18 + self.getRandom().nextInt(13);
            mcaageAnchorDay = AgeClock.day(self.level());
        } else if (mcaageYears < 0.0) {
            // Natural adults must receive a real starting age here; otherwise every one of them
            // answers 18 to the marriage and pregnancy gates until a player walks up to them.
            Lifetimes.ensureAdultYears(self, (LifespanAccess) (Object) self);
        }
        if (mcaageLastFedDay == Long.MIN_VALUE && BabyFeed.isBaby(self)) {
            mcaageLastFedDay = BabyFeed.day(self) - 1L;
        }
        if (mcaageHairRev < HairFix.HAIR_REV) {
            HairFix.apply(self);
            mcaageHairRev = HairFix.HAIR_REV;
            mcaageHairNormalized = true;
        }
        mcaage$syncInitialAge(self);
    }

    @Override
    public double mcaage$years() {
        return mcaageYears;
    }

    @Override
    public void mcaage$setYears(double years) {
        mcaageYears = years;
    }

    @Override
    public int mcaage$lifespan() {
        return mcaageLifespan;
    }

    @Override
    public void mcaage$setLifespan(int lifespan) {
        mcaageLifespan = lifespan;
    }

    @Override
    public int mcaage$schema() {
        return mcaageSchema;
    }

    @Override
    public void mcaage$setSchema(int schema) {
        mcaageSchema = schema;
    }

    @Override
    public boolean mcaage$dying() {
        return mcaageDying;
    }

    @Override
    public void mcaage$setDying(boolean dying) {
        mcaageDying = dying;
    }

    @Override
    public long mcaage$anchorDay() {
        return mcaageAnchorDay;
    }

    @Override
    public void mcaage$setAnchorDay(long day) {
        mcaageAnchorDay = day;
    }

    @Override
    public long mcaage$deathAt() {
        return mcaageDeathAt;
    }

    @Override
    public void mcaage$setDeathAt(long clock) {
        mcaageDeathAt = clock;
    }

    @Override
    public boolean mcaage$discovered() {
        return mcaageDiscovered;
    }

    @Override
    public void mcaage$setDiscovered(boolean discovered) {
        mcaageDiscovered = discovered;
    }

    @Override
    public double mcaage$deathAge() {
        return mcaageDeathAge;
    }

    @Override
    public void mcaage$setDeathAge(double age) {
        mcaageDeathAge = age;
    }

    @Override
    public long mcaage$lastSeenClock() {
        return mcaageLastSeenClock;
    }

    @Override
    public void mcaage$setLastSeenClock(long clock) {
        mcaageLastSeenClock = clock;
    }

    @Override
    public long mcaage$protectUntilDay() {
        return mcaageProtectUntilDay;
    }

    @Override
    public void mcaage$setProtectUntilDay(long day) {
        mcaageProtectUntilDay = day;
    }

    @Override
    public long mcaage$settlementFromDay() {
        return mcaageSettlementFromDay;
    }

    @Override
    public void mcaage$setSettlementFromDay(long day) {
        mcaageSettlementFromDay = day;
    }

    @Override
    public boolean mcaage$historicalDeath() {
        return mcaageHistoricalDeath;
    }

    @Override
    public void mcaage$setHistoricalDeath(boolean historical) {
        mcaageHistoricalDeath = historical;
    }

    @Override
    public boolean mcaage$forcedDeath() {
        return mcaageForcedDeath;
    }

    @Override
    public void mcaage$setForcedDeath(boolean forced) {
        mcaageForcedDeath = forced;
    }

    @Override
    public void mcaage$pushAgeSetAllow() {
        mcaageAllowAgeSetDepth++;
    }

    @Override
    public void mcaage$popAgeSetAllow() {
        mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1);
    }

    @Override
    public boolean mcaage$silentDeath() {
        return mcaageSilentDeath;
    }

    @Override
    public void mcaage$setSilentDeath(boolean silent) {
        mcaageSilentDeath = silent;
    }

    /** Called by Lifetimes to detect a load versus a normal loaded tick. */
    @Override
    public long mcaage$lastLoadedTick() {
        return mcaageLastLoadedTick;
    }

    @Override
    public void mcaage$setLastLoadedTick(long tick) {
        mcaageLastLoadedTick = tick;
    }

    @Override
    public boolean mcaage$ageTickStarted() {
        return mcaageAgeTickStarted;
    }

    @Override
    public void mcaage$setAgeTickStarted(boolean started) {
        mcaageAgeTickStarted = started;
    }

    @Override
    public String mcaage$surname() {
        return mcaageSurname;
    }

    @Override
    public void mcaage$setSurname(String surname) {
        mcaageSurname = surname == null ? "" : surname;
    }

    @Override
    public boolean mcaage$surnameLocked() {
        return mcaageSurnameLocked;
    }

    @Override
    public void mcaage$setSurnameLocked(boolean locked) {
        mcaageSurnameLocked = locked;
    }

    @Override
    public long mcaage$lastFedDay() {
        return mcaageLastFedDay;
    }

    @Override
    public void mcaage$setLastFedDay(long day) {
        mcaageLastFedDay = day;
    }

    @Override
    public boolean mcaage$feedAttempted() {
        return mcaageFeedAttempted;
    }

    @Override
    public void mcaage$setFeedAttempted(boolean attempted) {
        mcaageFeedAttempted = attempted;
    }

    @Override
    public long mcaage$lastNoticeDay() {
        return mcaageLastNoticeDay;
    }

    @Override
    public void mcaage$setLastNoticeDay(long day) {
        mcaageLastNoticeDay = day;
    }

    @Override
    public long mcaage$nurseDay() {
        return mcaageNurseDay;
    }

    @Override
    public void mcaage$setNurseDay(long day) {
        mcaageNurseDay = day;
    }

    @Override
    public int mcaage$nurseSlot() {
        return mcaageNurseSlot;
    }

    @Override
    public void mcaage$setNurseSlot(int slot) {
        mcaageNurseSlot = slot;
    }

    @Override
    public long mcaage$nursedDay() {
        return mcaageNursedDay;
    }

    @Override
    public void mcaage$setNursedDay(long day) {
        mcaageNursedDay = day;
    }

    @Override
    public String mcaage$elderHair() {
        return mcaageElderHair;
    }

    @Override
    public void mcaage$setElderHair(String style) {
        mcaageElderHair = style == null ? "" : style;
    }

    @Override
    public OriginalHair mcaage$originalHair() {
        if (!mcaageOriginalHairCaptured) {
            return null;
        }
        return new OriginalHair(mcaageOriginalHairId, mcaageOriginalHairStyle,
                mcaageOriginalHairBase, mcaageOriginalHairBangs, mcaageOriginalHairBack,
                mcaageOriginalHairFront, mcaageOriginalHairExtra);
    }

    @Override
    public void mcaage$setOriginalHair(OriginalHair original) {
        if (original == null) {
            mcaageOriginalHairCaptured = false;
            mcaageOriginalHairId = "";
            mcaageOriginalHairStyle = "";
            mcaageOriginalHairBase = "";
            mcaageOriginalHairBangs = "";
            mcaageOriginalHairBack = "";
            mcaageOriginalHairFront = "";
            mcaageOriginalHairExtra = "";
            return;
        }
        mcaageOriginalHairCaptured = true;
        mcaageOriginalHairId = original.hair();
        mcaageOriginalHairStyle = original.style();
        mcaageOriginalHairBase = original.base();
        mcaageOriginalHairBangs = original.bangs();
        mcaageOriginalHairBack = original.back();
        mcaageOriginalHairFront = original.front();
        mcaageOriginalHairExtra = original.extra();
    }

    @Override
    public boolean mcaage$hairNormalized() {
        return mcaageHairNormalized;
    }

    @Override
    public void mcaage$setHairNormalized(boolean normalized) {
        mcaageHairNormalized = normalized;
    }

    @Override
    public int mcaage$hairRev() {
        return mcaageHairRev;
    }

    @Override
    public void mcaage$setHairRev(int revision) {
        mcaageHairRev = revision;
    }

    @Override
    public boolean mcaage$hairOptOut() {
        return mcaageHairOptOut;
    }

    @Override
    public void mcaage$setHairOptOut(boolean optOut) {
        mcaageHairOptOut = optOut;
    }

    @Override
    public int mcaage$kills() {
        return mcaageKills;
    }

    @Override
    public void mcaage$setKills(int kills) {
        mcaageKills = Math.max(0, kills);
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!self.level().isClientSide()) {
            SoldierSync.set(self, mcaageKills, mcaageVeteran);
        }
    }

    @Override
    public boolean mcaage$veteran() {
        return mcaageVeteran;
    }

    @Override
    public void mcaage$setVeteran(boolean veteran) {
        mcaageVeteran = veteran;
        VillagerEntityMCA self = (VillagerEntityMCA) (Object) this;
        if (!self.level().isClientSide()) {
            SoldierSync.set(self, mcaageKills, mcaageVeteran);
        }
    }

    @Override
    public boolean mcaage$isPrisoner() {
        return mcaagePrisoner
                || ((VillagerEntityMCA) (Object) this).getEntityData()
                .get(PrisonData.prisonerAccessor());
    }

    @Override
    public int mcaage$prisonBuildingId() {
        return mcaagePrisonBuildingId;
    }

    @Override
    public BlockPos mcaage$prisonPos() {
        return mcaagePrisonPos;
    }

    @Override
    public BlockPos mcaage$prisonBed() {
        return mcaagePrisonBed;
    }

    @Override
    public BlockPos mcaage$prisonMin() {
        return mcaagePrisonMin;
    }

    @Override
    public BlockPos mcaage$prisonMax() {
        return mcaagePrisonMax;
    }

    @Override
    public long mcaage$prisonReleaseGameTime() {
        return mcaagePrisonReleaseGameTime;
    }

    @Override
    public ResourceKey<Level> mcaage$prisonDimension() {
        return mcaagePrisonDimension;
    }

    @Override
    public GlobalPos mcaage$oldHome() {
        return mcaagePrisonOldHome;
    }

    @Override
    public void mcaage$setPrison(ResourceKey<Level> dimension, int buildingId, BlockPos pos,
                                 BlockPos min, BlockPos max, long releaseGameTime, GlobalPos oldHome) {
        mcaagePrisoner = true;
        mcaagePrisonBuildingId = buildingId;
        mcaagePrisonPos = pos == null ? null : pos.immutable();
        mcaagePrisonMin = min == null ? null : min.immutable();
        mcaagePrisonMax = max == null ? null : max.immutable();
        mcaagePrisonReleaseGameTime = releaseGameTime;
        mcaagePrisonDimension = dimension;
        mcaagePrisonOldHome = oldHome;
        mcaagePrisonReturnFailures = 0;
        mcaageDeathPrisonMin = null;
        mcaageDeathPrisonMax = null;
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.prisonerAccessor(), true);
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.releaseAccessor(), releaseGameTime);
    }

    @Override
    public void mcaage$setPrisonBed(BlockPos bed) {
        mcaagePrisonBed = bed == null ? null : bed.immutable();
    }

    @Override
    public void mcaage$setPrisonRelease(long releaseGameTime) {
        mcaagePrisonReleaseGameTime = releaseGameTime;
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.releaseAccessor(), releaseGameTime);
    }

    @Override
    public void mcaage$clearPrison() {
        mcaagePrisoner = false;
        mcaagePrisonBuildingId = -1;
        mcaagePrisonPos = null;
        mcaagePrisonBed = null;
        mcaagePrisonMin = null;
        mcaagePrisonMax = null;
        mcaagePrisonReleaseGameTime = 0L;
        mcaagePrisonDimension = null;
        mcaagePrisonOldHome = null;
        mcaagePrisonReturnFailures = 0;
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.prisonerAccessor(), false);
        ((VillagerEntityMCA) (Object) this).getEntityData()
                .set(PrisonData.releaseAccessor(), 0L);
    }

    @Override
    public int mcaage$prisonReturnFailures() {
        return mcaagePrisonReturnFailures;
    }

    @Override
    public void mcaage$setPrisonReturnFailures(int failures) {
        mcaagePrisonReturnFailures = Math.max(0, failures);
    }

    @Override
    public void mcaage$markPrisonDeath(BlockPos min, BlockPos max) {
        mcaageDeathPrisonMin = min == null ? null : min.immutable();
        mcaageDeathPrisonMax = max == null ? null : max.immutable();
    }

    @Override
    public BlockPos mcaage$deathPrisonMin() {
        return mcaageDeathPrisonMin;
    }

    @Override
    public BlockPos mcaage$deathPrisonMax() {
        return mcaageDeathPrisonMax;
    }

    private static BlockPos mcaage$readPos(long packed) {
        return packed == Long.MIN_VALUE ? null : BlockPos.of(packed);
    }

    private static ResourceKey<Level> mcaage$readDimension(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return ResourceKey.create(Registries.DIMENSION, Identifier.parse(value));
        } catch (Exception ignored) {
            return null;
        }
    }
}
