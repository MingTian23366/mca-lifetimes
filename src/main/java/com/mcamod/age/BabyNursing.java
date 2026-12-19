package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Chore;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * Restores the 1.0.1 mother-nursing loop for MCA's four-day BABY stage.
 *
 * <p>The mother gets two attempts per game day, at 06:00 and 18:00. She must be awake, idle,
 * within range, and recorded as the baby's mother in both directions of the family tree. A
 * successful attempt feeds the baby for today; an occupied or failed attempt sends the old
 * "mother is busy" line.</p>
 */
public final class BabyNursing {
    /** 06:00 (dawn) to 12:00 (noon): the morning attempt window. */
    private static final long MORNING_START = 0L;
    private static final long MORNING_END = 6_000L;
    /** 18:00 (dusk) to 00:00 (midnight): the evening attempt window. */
    private static final long EVENING_START = 12_000L;
    private static final long EVENING_END = 18_000L;

    private BabyNursing() {
    }

    public static void tick(VillagerEntityMCA baby, int state) {
        if (!(baby.level() instanceof ServerLevel level)) {
            return;
        }

        BabyFeedAccess access = (BabyFeedAccess) (Object) baby;
        long today = BabyFeed.day(baby);
        int time = AgeClock.timeOfDay(level);
        int slot;
        if (time >= MORNING_START && time < MORNING_END) {
            slot = 0;
        } else if (time >= EVENING_START && time < EVENING_END) {
            slot = 1;
        } else {
            // Midday rest and night: no nursing attempt, so a sleeping mother does not get a
            // false "busy" line.
            return;
        }
        if (access.mcaage$nurseDay() == today && access.mcaage$nurseSlot() == slot) {
            return;
        }
        access.mcaage$setNurseDay(today);
        access.mcaage$setNurseSlot(slot);

        FamilyTreeNode babyNode = baby.getRelationships().getFamilyEntry();
        if (babyNode == null || !FamilyTreeNode.isValid(babyNode.mother())) {
            return;
        }
        UUID motherId = babyNode.mother();
        Entity entity = level.getEntity(motherId);
        if (!(entity instanceof VillagerEntityMCA mother) || mother == baby) {
            return;
        }
        if (mother.getAgeState() != AgeState.ADULT) {
            return;
        }
        FamilyTreeNode motherNode = mother.getRelationships().getFamilyEntry();
        if (motherNode == null || !motherNode.children().contains(baby.getUUID())) {
            return;
        }
        if (mother.distanceToSqr(baby) > (double) ElderConfig.babyNurseRadius
                * ElderConfig.babyNurseRadius) {
            return;
        }

        VillagerBrain<?> brain = mother.getVillagerBrain();
        if (brain.getCurrentJob() != Chore.NONE || mother.isSleeping()) {
            BabyNotice.motherBusy(mother, baby);
            return;
        }
        if (baby.getRandom().nextDouble() >= ElderConfig.babyNurseChance) {
            BabyNotice.motherBusy(mother, baby);
            return;
        }

        access.mcaage$setLastFedDay(today);
        access.mcaage$setFeedAttempted(false);
        BabyFeedSync.set(baby, 0);
        BabyFeeding.cheerUp(baby, 3);
        brain.modifyMoodValue(-1);
        if (mother instanceof NurseState nurse) {
            nurse.mcaage$setNursedDay(today);
        }
        SpeedRule.refresh(mother, AgeRules.years(mother));
        McaAgeMod.log("{} nursed {} (day {}, slot {})", mother.getName().getString(),
                baby.getName().getString(), today, slot);
    }
}
