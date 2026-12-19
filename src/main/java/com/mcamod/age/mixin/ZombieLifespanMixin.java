package com.mcamod.age.mixin;

import com.mcamod.age.LifespanAccess;
import com.mcamod.age.Lifetimes;
import com.mcamod.age.MiscarriageState;
import com.mcamod.age.SoldierAccess;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ZombieVillagerEntityMCA;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Carries the numeric lifetime through the zombie stage. Without this, a villager that is infected
 * and later cured would lose the age, lifespan, discovery anchor and death clock.
 */
@Mixin(ZombieVillagerEntityMCA.class)
public abstract class ZombieLifespanMixin implements LifespanAccess, MiscarriageState, SoldierAccess {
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
    @Unique
    private long mcaageLastLoadedTick = Long.MIN_VALUE;
    @Unique
    private boolean mcaageAgeTickStarted;
    @Unique
    private int mcaAgeMiscarriageCount;
    @Unique
    private long mcaAgePregnancyRecovery;
    @Unique
    private long mcaAgeMiscarriageRoll = Long.MIN_VALUE;
    /** Service record carried across infection so a cure cannot wipe the kill count. */
    @Unique
    private int mcaageKills;
    @Unique
    private boolean mcaageVeteran;

    @Inject(method = "convertTo", at = @At("HEAD"))
    private void mcaage$beginConversion(EntityType<?> type, ConversionParams params,
                                        EntitySpawnReason reason,
                                        ConversionParams.AfterConversion<?> after,
                                        CallbackInfoReturnable<Mob> cir) {
        Lifetimes.beginConversion();
    }

    @Inject(method = "convertTo", at = @At("RETURN"))
    private void mcaage$copyLifetimeToVillager(EntityType<?> type, ConversionParams params,
                                               EntitySpawnReason reason,
                                               ConversionParams.AfterConversion<?> after,
                                               CallbackInfoReturnable<Mob> cir) {
        try {
            if (cir.getReturnValue() instanceof VillagerEntityMCA villager) {
                Lifetimes.copyLifetime((LifespanAccess) (Object) this,
                        (LifespanAccess) (Object) villager);
                ((LifespanAccess) (Object) villager).mcaage$setDiscovered(true);
            }
        } finally {
            Lifetimes.endConversion();
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$read(ValueInput input, CallbackInfo ci) {
        mcaageYears = input.getDoubleOr("mcaageYears", -1.0);
        mcaageLifespan = input.getIntOr("mcaageLifespan", 0);
        mcaageDying = false;
        mcaageAnchorDay = input.getLongOr("mcaageAnchorDay", Long.MIN_VALUE);
        mcaageDeathAt = input.getLongOr("mcaageDeathAt", -1L);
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
        mcaAgeMiscarriageCount = Math.max(0,
                input.getIntOr("mcaAgeMiscarriageCount", 0));
        mcaAgePregnancyRecovery = input.getLongOr("mcaAgePregnancyRecovery", 0L);
        mcaAgeMiscarriageRoll = input.getLongOr("mcaAgeMiscarriageRoll", Long.MIN_VALUE);
        mcaageKills = Math.max(0, input.getIntOr("mcaageKills", 0));
        mcaageVeteran = input.getBooleanOr("mcaageVeteran", false);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mcaage$write(ValueOutput output, CallbackInfo ci) {
        if (mcaageYears >= 0.0) {
            output.putDouble("mcaageYears", mcaageYears);
        }
        // Same split as the villager side: a rolled lifespan must survive without a numeric age.
        if (mcaageLifespan > 0) {
            output.putInt("mcaageLifespan", mcaageLifespan);
        }
        if (mcaageAnchorDay != Long.MIN_VALUE) {
            output.putLong("mcaageAnchorDay", mcaageAnchorDay);
        }
        if (mcaageDeathAt >= 0L) {
            output.putLong("mcaageDeathAt", mcaageDeathAt);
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
        if (mcaageHistoricalDeath) {
            output.putBoolean("mcaageHistoricalDeath", true);
        }
        if (mcaAgeMiscarriageCount > 0) {
            output.putInt("mcaAgeMiscarriageCount", mcaAgeMiscarriageCount);
        }
        if (mcaAgePregnancyRecovery > 0L) {
            output.putLong("mcaAgePregnancyRecovery", mcaAgePregnancyRecovery);
        }
        if (mcaAgeMiscarriageRoll != Long.MIN_VALUE) {
            output.putLong("mcaAgeMiscarriageRoll", mcaAgeMiscarriageRoll);
        }
        if (mcaageKills > 0) {
            output.putInt("mcaageKills", mcaageKills);
        }
        if (mcaageVeteran) {
            output.putBoolean("mcaageVeteran", true);
        }
    }

    @Override
    public double mcaage$years() { return mcaageYears; }
    @Override
    public void mcaage$setYears(double years) { mcaageYears = years; }
    @Override
    public int mcaage$lifespan() { return mcaageLifespan; }
    @Override
    public void mcaage$setLifespan(int lifespan) { mcaageLifespan = lifespan; }
    @Override
    public int mcaage$schema() { return mcaageSchema; }
    @Override
    public void mcaage$setSchema(int schema) { mcaageSchema = schema; }
    @Override
    public boolean mcaage$dying() { return mcaageDying; }
    @Override
    public void mcaage$setDying(boolean dying) { mcaageDying = dying; }
    @Override
    public long mcaage$anchorDay() { return mcaageAnchorDay; }
    @Override
    public void mcaage$setAnchorDay(long day) { mcaageAnchorDay = day; }
    @Override
    public long mcaage$deathAt() { return mcaageDeathAt; }
    @Override
    public void mcaage$setDeathAt(long clock) { mcaageDeathAt = clock; }
    @Override
    public boolean mcaage$discovered() { return mcaageDiscovered; }
    @Override
    public void mcaage$setDiscovered(boolean discovered) { mcaageDiscovered = discovered; }
    @Override
    public double mcaage$deathAge() { return mcaageDeathAge; }
    @Override
    public void mcaage$setDeathAge(double age) { mcaageDeathAge = age; }
    @Override
    public long mcaage$lastSeenClock() { return mcaageLastSeenClock; }
    @Override
    public void mcaage$setLastSeenClock(long clock) { mcaageLastSeenClock = clock; }
    @Override
    public long mcaage$protectUntilDay() { return mcaageProtectUntilDay; }
    @Override
    public void mcaage$setProtectUntilDay(long day) { mcaageProtectUntilDay = day; }
    @Override
    public long mcaage$settlementFromDay() { return mcaageSettlementFromDay; }
    @Override
    public void mcaage$setSettlementFromDay(long day) { mcaageSettlementFromDay = day; }
    @Override
    public boolean mcaage$historicalDeath() { return mcaageHistoricalDeath; }
    @Override
    public void mcaage$setHistoricalDeath(boolean historical) { mcaageHistoricalDeath = historical; }
    @Override
    public boolean mcaage$forcedDeath() { return mcaageForcedDeath; }
    @Override
    public void mcaage$setForcedDeath(boolean forced) { mcaageForcedDeath = forced; }
    @Override
    public void mcaage$pushAgeSetAllow() { mcaageAllowAgeSetDepth++; }
    @Override
    public void mcaage$popAgeSetAllow() { mcaageAllowAgeSetDepth = Math.max(0, mcaageAllowAgeSetDepth - 1); }
    @Override
    public boolean mcaage$silentDeath() { return mcaageSilentDeath; }
    @Override
    public void mcaage$setSilentDeath(boolean silent) { mcaageSilentDeath = silent; }
    @Override
    public long mcaage$lastLoadedTick() { return mcaageLastLoadedTick; }
    @Override
    public void mcaage$setLastLoadedTick(long tick) { mcaageLastLoadedTick = tick; }
    @Override
    public boolean mcaage$ageTickStarted() { return mcaageAgeTickStarted; }
    @Override
    public void mcaage$setAgeTickStarted(boolean started) { mcaageAgeTickStarted = started; }
    @Override
    public int mcaage$miscarriageCount() { return mcaAgeMiscarriageCount; }
    @Override
    public void mcaage$setMiscarriageCount(int count) {
        mcaAgeMiscarriageCount = Math.max(0, count);
    }
    @Override
    public long mcaage$recoveryUntil() { return mcaAgePregnancyRecovery; }
    @Override
    public void mcaage$setRecoveryUntil(long until) { mcaAgePregnancyRecovery = until; }
    @Override
    public long mcaage$lastRoll() { return mcaAgeMiscarriageRoll; }
    @Override
    public void mcaage$setLastRoll(long clock) { mcaAgeMiscarriageRoll = clock; }
    @Override
    public int mcaage$kills() { return mcaageKills; }
    @Override
    public void mcaage$setKills(int kills) { mcaageKills = Math.max(0, kills); }
    @Override
    public boolean mcaage$veteran() { return mcaageVeteran; }
    @Override
    public void mcaage$setVeteran(boolean veteran) { mcaageVeteran = veteran; }
}

