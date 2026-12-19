package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** One movement-speed modifier for the elder age bands and the nurse-of-the-day penalty. */
public final class SpeedRule {
    private static final Identifier ID =
            Identifier.fromNamespaceAndPath(McaAgeMod.MOD_ID, "elder_speed");
    private static final double MAX_PENALTY = 0.90;

    private SpeedRule() {
    }

    public static void refresh(VillagerEntityMCA villager, int years) {
        double penalty = Math.max(0.0, ElderRule.speedPenalty(years));
        if (villager instanceof NurseState nurse
                && nurse.mcaage$nursedDay() == AgeClock.day(villager.level())) {
            penalty += Math.max(0.0, ElderConfig.babyNurseSpeedPenalty);
        }
        if (!villager.level().isClientSide()
                && villager instanceof PrisonerAccess prisoner
                && prisoner.mcaage$isPrisoner()) {
            penalty += Math.max(0.0, ElderConfig.prisonSlowPenalty);
        }
        penalty = Math.min(MAX_PENALTY, penalty);

        AttributeInstance speed = villager.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        AttributeModifier current = speed.getModifier(ID);
        if (current != null && Math.abs(current.amount() + penalty) < 1.0E-9) {
            return;
        }
        speed.removeModifier(ID);
        if (penalty > 0.0) {
            speed.addTransientModifier(new AttributeModifier(
                    ID, -penalty, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }
}
