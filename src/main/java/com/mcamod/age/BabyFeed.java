package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Milk rule for the five-stage 8.2 age system. "Baby" means MCA's BABY stage, not an old numeric
 * year: the baby stage lasts four game days and then the toddler stage begins.
 */
public final class BabyFeed {
    /** Only milk is accepted by default; a data pack can add more food to this tag. */
    public static final TagKey<Item> FOOD =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(McaAgeMod.RESOURCE_NAMESPACE, "baby_food"));

    private BabyFeed() {
    }

    public static boolean isBaby(VillagerEntityMCA villager) {
        return villager.getAgeState() == AgeState.BABY;
    }

    public static boolean isMilk(ItemStack stack) {
        return !stack.isEmpty() && stack.typeHolder().is(FOOD);
    }

    public static long day(VillagerEntityMCA villager) {
        return AgeClock.day(villager.level());
    }

    /** Fed today = 0, otherwise the number of full days without milk. */
    public static int stateAt(long lastFedDay, long today) {
        if (lastFedDay == Long.MIN_VALUE) {
            return 0;
        }
        return (int) Math.max(0L, Math.min(ElderConfig.babyStarveDays + 1L, today - lastFedDay));
    }

    public static int state(VillagerEntityMCA villager) {
        if (!isBaby(villager)) {
            return 0;
        }
        BabyFeedAccess access = (BabyFeedAccess) (Object) villager;
        return stateAt(access.mcaage$lastFedDay(), day(villager));
    }

    public static void markFed(VillagerEntityMCA villager) {
        ((BabyFeedAccess) (Object) villager).mcaage$setLastFedDay(day(villager));
        ((BabyFeedAccess) (Object) villager).mcaage$setFeedAttempted(false);
        BabyFeedSync.set(villager, 0);
    }

    /**
     * Called after the lifespan clock; clients never write synced data.
     *
     * <p>The daily state only changes at dawn and every message/nursing window is measured in
     * game days, so a one-second cadence is exact enough. Checking all babies every tick was wasted
     * server time in villages with several cribs; direct feeds still update instantly.</p>
     */
    public static void tick(VillagerEntityMCA villager) {
        if (villager.level().isClientSide() || villager.tickCount % 20 != 0) {
            return;
        }
        if (!ElderConfig.babyFeeding) {
            BabyFeedSync.set(villager, 0);
            // Turning the rule off must not leave an old lastFedDay behind that starves every
            // baby the moment an admin enables it again.
            resetForNonBaby(villager);
            return;
        }
        if (!isBaby(villager)) {
            // Twenty ticks is enough to clear a stale baby icon after the child grows up.
            BabyFeedSync.set(villager, 0);
            resetForNonBaby(villager);
            return;
        }

        BabyFeedAccess access = (BabyFeedAccess) (Object) villager;
        long today = day(villager);
        long last = access.mcaage$lastFedDay();

        // An undiscovered baby must not starve in the dark. Shift lastFedDay forward together
        // with today so the hunger state stays exactly where the player left it.
        LifespanAccess lifespan = (LifespanAccess) (Object) villager;
        if (ElderConfig.discoveryFreeze && ElderConfig.discoveryFreezeChildren
                && !lifespan.mcaage$discovered()) {
            int frozen = last == Long.MIN_VALUE ? 1 : stateAt(last, today);
            access.mcaage$setLastFedDay(today - frozen);
            BabyFeedSync.set(villager, frozen);
            return;
        }

        if (last == Long.MIN_VALUE) {
            // A baby that was never recorded gets a one-day grace period instead of dying on the
            // first tick after an old save is loaded.
            last = today - 1L;
            access.mcaage$setLastFedDay(last);
        }

        int state = stateAt(last, today);
        if (state > 1 && state <= ElderConfig.babyStarveDays && ElderConfig.babyNursing) {
            BabyNursing.tick(villager, state);
            state = stateAt(access.mcaage$lastFedDay(), today);
        }

        BabyFeedSync.set(villager, state);
        if (state <= ElderConfig.babyStarveDays) {
            access.mcaage$setFeedAttempted(false);
            if (ElderConfig.babyNotices) {
                BabyNotice.tick(villager, state);
            }
            return;
        }
        if (access.mcaage$feedAttempted() || !(villager.level() instanceof ServerLevel level)) {
            return;
        }
        access.mcaage$setFeedAttempted(true);
        McaAgeMod.log("{} starved after {} day(s) without milk", villager.getName().getString(),
                ElderConfig.babyStarveDays);
        if (ElderConfig.babyNotices && ElderConfig.babyStarveAnnounce) {
            BabyNotice.announceStarved(villager);
        }
        villager.hurtServer(level, level.damageSources().starve(), villager.getMaxHealth() + 1000.0F);
        if (villager.isAlive()) {
            villager.die(level.damageSources().starve());
        }
    }

    private static void resetForNonBaby(VillagerEntityMCA villager) {
        BabyFeedAccess access = (BabyFeedAccess) (Object) villager;
        boolean dirty = access.mcaage$lastFedDay() != Long.MIN_VALUE
                || access.mcaage$feedAttempted()
                || access.mcaage$lastNoticeDay() != Long.MIN_VALUE
                || access.mcaage$nurseDay() != Long.MIN_VALUE
                || access.mcaage$nurseSlot() >= 0;
        if (!dirty) {
            return;
        }
        access.mcaage$setLastFedDay(Long.MIN_VALUE);
        access.mcaage$setFeedAttempted(false);
        access.mcaage$setLastNoticeDay(Long.MIN_VALUE);
        access.mcaage$setNurseDay(Long.MIN_VALUE);
        access.mcaage$setNurseSlot(-1);
    }
}
