package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Traits;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.entity.ai.relationship.RelationshipState;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Age gates that sit on top of MCA's own relationship and pregnancy checks.
 *
 * <p>The numbers are read from {@link ElderConfig} at call time, so a config edit applies to the
 * next relationship without a restart. Only the upper age gap is enforced: equal ages, one year
 * apart and exactly {@code romance-max-age-gap} are all allowed.</p>
 */
public final class AgeRules {
    public static final int FEMALE_PREGNANCY_LIMIT = 50;

    public enum Reason {
        NONE,
        SELF_TOO_YOUNG,
        PARTNER_TOO_YOUNG,
        AGE_GAP,
        RELATIVE,
        UNAVAILABLE
    }

    public record Rejection(Reason reason, String name, int age, int need, int gap, int max) {
        public boolean refused() {
            return this.reason != Reason.NONE;
        }
    }

    private AgeRules() {
    }

    public static Rejection checkMarriage(VillagerEntityMCA first, VillagerEntityMCA second) {
        if (first == second) {
            return new Rejection(Reason.UNAVAILABLE, first.getName().getString(), years(first), 0, 0, 0);
        }

        int firstAge = years(first);
        int secondAge = years(second);
        int firstNeed = marriageAge(first.getGenetics().getGender());
        int secondNeed = marriageAge(second.getGenetics().getGender());

        if (first.getAgeState() != AgeState.ADULT || firstAge < firstNeed) {
            return new Rejection(Reason.SELF_TOO_YOUNG, first.getName().getString(),
                    firstAge, firstNeed, 0, 0);
        }
        if (second.getAgeState() != AgeState.ADULT || secondAge < secondNeed) {
            return new Rejection(Reason.PARTNER_TOO_YOUNG, second.getName().getString(),
                    secondAge, secondNeed, 0, 0);
        }
        if (areCloseRelatives(first, second)) {
            return new Rejection(Reason.RELATIVE, second.getName().getString(),
                    secondAge, secondNeed, 0, 0);
        }

        int gap = Math.abs(firstAge - secondAge);
        int maxGap = maxAgeGap();
        if (gap > maxGap) {
            return new Rejection(Reason.AGE_GAP, second.getName().getString(),
                    secondAge, secondNeed, gap, maxGap);
        }
        return new Rejection(Reason.NONE, "", firstAge, firstNeed, gap, maxGap);
    }

    public static boolean canMarry(VillagerEntityMCA first, VillagerEntityMCA second) {
        return !checkMarriage(first, second).refused();
    }

    public static boolean canProcreate(VillagerEntityMCA first, VillagerEntityMCA second) {
        if (first == second || areCloseRelatives(first, second)
                || first.getAgeState() != AgeState.ADULT
                || second.getAgeState() != AgeState.ADULT) {
            return false;
        }
        if (MiscarriageRules.isRecovering(first) || MiscarriageRules.isRecovering(second)) {
            return false;
        }

        int firstAge = years(first);
        int secondAge = years(second);
        if (Math.abs(firstAge - secondAge) > maxAgeGap()) {
            return false;
        }

        if (first.getTraits().hasTrait(Traits.INFERTILE)
                || second.getTraits().hasTrait(Traits.INFERTILE)) {
            return false;
        }

        int male = marriageAge(Gender.MALE);
        int female = marriageAge(Gender.FEMALE);
        Gender firstGender = first.getGenetics().getGender();
        Gender secondGender = second.getGenetics().getGender();
        if (firstGender == Gender.MALE && secondGender == Gender.FEMALE) {
            return firstAge >= male && secondAge >= female && secondAge < FEMALE_PREGNANCY_LIMIT;
        }
        if (firstGender == Gender.FEMALE && secondGender == Gender.MALE) {
            return secondAge >= male && firstAge >= female && firstAge < FEMALE_PREGNANCY_LIMIT;
        }

        if (firstGender == Gender.MALE && secondGender == Gender.MALE) {
            return firstAge >= male && secondAge >= male;
        }

        // Same-sex or unassigned pairs are left to MCA's native rules; keep the age floor and
        // the female pregnancy ceiling here instead of inventing a second sexuality system.
        if (firstGender == Gender.FEMALE && secondGender == Gender.FEMALE) {
            return firstAge >= female && secondAge >= female
                    && firstAge < FEMALE_PREGNANCY_LIMIT
                    && secondAge < FEMALE_PREGNANCY_LIMIT;
        }
        return firstAge >= female && secondAge >= female
                && firstAge < FEMALE_PREGNANCY_LIMIT
                && secondAge < FEMALE_PREGNANCY_LIMIT;
    }

    public static Rejection checkPlayer(VillagerEntityMCA villager) {
        int age = years(villager);
        int need = marriageAge(villager.getGenetics().getGender());
        if (villager.getAgeState() != AgeState.ADULT || age < need) {
            return new Rejection(Reason.SELF_TOO_YOUNG, villager.getName().getString(),
                    age, need, 0, 0);
        }
        return new Rejection(Reason.NONE, "", age, need, 0, 0);
    }

    public static boolean canMarryPlayer(VillagerEntityMCA villager) {
        return !checkPlayer(villager).refused();
    }

    public static boolean canCarryPregnancy(VillagerEntityMCA mother) {
        if (mother.getAgeState() != AgeState.ADULT) {
            return false;
        }
        if (MiscarriageRules.isRecovering(mother)) {
            return false;
        }
        int age = years(mother);
        if (mother.getTraits().hasTrait(Traits.INFERTILE)) {
            return false;
        }
        if (mother.getGenetics().getGender() == Gender.FEMALE) {
            return age >= marriageAge(Gender.FEMALE) && age < FEMALE_PREGNANCY_LIMIT;
        }
        if (mother.getGenetics().getGender() == Gender.MALE) {
            return age >= marriageAge(Gender.MALE);
        }
        // Unknown/unassigned carriers are treated as female for the pregnancy ceiling.
        return age >= marriageAge(Gender.FEMALE) && age < FEMALE_PREGNANCY_LIMIT;
    }

    /**
     * Last-resort check at the single point where MCA writes a partner into the family tree.
     * Old saves and editor loads that rewrite the same state with the same partner are allowed;
     * a villager that cannot be resolved from the partner's level is left alone rather than
     * guessing an age.
     */
    public static boolean allowsRomance(FamilyTreeNode self, Entity partner, RelationshipState state) {
        if (state == null || partner == null) {
            return true;
        }
        if (state != RelationshipState.PROMISED
                && state != RelationshipState.ENGAGED
                && !state.isMarried()) {
            return true;
        }
        if (state == self.getRelationshipState() && partner.getUUID().equals(self.partner())) {
            return true;
        }
        if (!(partner.level() instanceof ServerLevel level)) {
            return true;
        }
        Entity selfEntity = level.getEntity(self.id());
        if (!(selfEntity instanceof VillagerEntityMCA selfVillager)) {
            return true;
        }
        if (partner instanceof VillagerEntityMCA other) {
            return canMarry(selfVillager, other);
        }
        if (partner instanceof Player) {
            return canMarryPlayer(selfVillager);
        }
        return true;
    }

    public static int marriageAge(Gender gender) {
        return gender == Gender.MALE ? ElderConfig.marriageAgeMale : ElderConfig.marriageAgeFemale;
    }

    public static int maxAgeGap() {
        return Math.max(0, ElderConfig.romanceMaxAgeGap);
    }

    /** Whole years exactly as the HUD shows them, so no gate refuses a villager the player sees as old enough. */
    public static int years(VillagerEntityMCA villager) {
        return Math.max(0, (int) Math.floor(Lifetimes.shownYears(villager)));
    }

    private static boolean areCloseRelatives(VillagerEntityMCA first, VillagerEntityMCA second) {
        int depth = Math.max(1, ElderConfig.lineageMarriageDepth);
        FamilyTreeNode firstNode = first.getRelationships().getFamilyEntry();
        if (firstNode != null && firstNode.getAllRelatives(depth)
                .anyMatch(id -> id.equals(second.getUUID()))) {
            return true;
        }
        FamilyTreeNode secondNode = second.getRelationships().getFamilyEntry();
        return secondNode != null && secondNode.getAllRelatives(depth)
                .anyMatch(id -> id.equals(first.getUUID()));
    }
}
