package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Rank buffs: attack damage and max health, applied only while the villager serves.
 *
 * <p>Modifiers are stored as permanent attribute modifiers: they are saved with the entity, and
 * vanilla applies them before it reads {@code Health}. Transient modifiers used to leave a wounded
 * veteran clamped to the base max health on every reload, and the load-time re-apply then healed
 * the difference. The kill count is still the source of truth; {@link #ensure} repairs old saves
 * that only carry the transient state and removes buffs that no longer match the rank.</p>
 */
public final class SoldierBuffs {

    private static final Identifier ATTACK = Identifier.fromNamespaceAndPath("mca-age", "soldier_attack");
    private static final Identifier HEALTH = Identifier.fromNamespaceAndPath("mca-age", "soldier_health");

    private SoldierBuffs() {
    }

    private static double attackFor(SoldierRank rank) {
        return rank == null ? 0.0 : switch (rank) {
            case ROOKIE -> 0.0;
            case SOLDIER -> 2.0;
            case ELITE -> 3.0;
            case GENERAL -> 4.0;
            case HERO -> 5.0;
        };
    }

    private static double healthFor(SoldierRank rank) {
        return rank == null ? 0.0 : switch (rank) {
            case ROOKIE -> 2.0;
            case SOLDIER -> 4.0;
            case ELITE -> 6.0;
            case GENERAL -> 8.0;
            case HERO -> 10.0;
        };
    }

    /** Recomputes the buffs. Called on rank changes and once when an old save is migrated. */
    public static void update(VillagerEntityMCA villager) {
        SoldierRank rank = SoldierService.buffRank(villager);
        double attack = attackFor(rank);
        double health = healthFor(rank);

        AttributeInstance attackAttr = villager.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackAttr != null) {
            if (attack == 0.0) {
                attackAttr.removeModifier(ATTACK);
            } else {
                attackAttr.addOrReplacePermanentModifier(
                        new AttributeModifier(ATTACK, attack, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance healthAttr = villager.getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr == null) {
            return;
        }
        double before = healthAttr.getValue();
        if (health == 0.0) {
            healthAttr.removeModifier(HEALTH);
        } else {
            healthAttr.addOrReplacePermanentModifier(
                    new AttributeModifier(HEALTH, health, AttributeModifier.Operation.ADD_VALUE));
        }
        double after = healthAttr.getValue();
        if (after > before) {
            // Keep the extra hearts filled instead of leaving an empty bar the player cannot explain.
            villager.setHealth(villager.getHealth() + (float) (after - before));
        } else if (after < before) {
            villager.setHealth(Math.min(villager.getHealth(), (float) after));
        }
    }

    /**
     * Load-time safety net: saves written before the modifiers were persisted still have soldiers
     * without any modifier attached.
     *
     * <p>The check must use {@link SoldierService#buffRank} and not the display rank. A retired
     * hero shows a badge but is entitled to no buff, so comparing against the badge rank would see
     * a mismatch on every tick and re-run the whole update forever. Saves that already carry the
     * saved modifiers pass every check here, so loading never touches current health.</p>
     */
    public static void ensure(VillagerEntityMCA villager) {
        AttributeInstance healthAttr = villager.getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr == null) {
            return;
        }
        SoldierRank rank = SoldierService.buffRank(villager);
        AttributeInstance attackAttr = villager.getAttribute(Attributes.ATTACK_DAMAGE);
        if (rank == null) {
            if (healthAttr.hasModifier(HEALTH)
                    || (attackAttr != null && attackAttr.hasModifier(ATTACK))) {
                update(villager);
            }
            return;
        }
        boolean attackOk = attackAttr != null && (attackFor(rank) == 0.0
                ? !attackAttr.hasModifier(ATTACK)
                : attackAttr.getModifier(ATTACK) != null
                        && attackAttr.getModifier(ATTACK).amount() == attackFor(rank));
        AttributeModifier current = healthAttr.getModifier(HEALTH);
        boolean healthOk = healthFor(rank) == 0.0
                ? current == null
                : current != null && current.amount() == healthFor(rank);
        if (!attackOk || !healthOk) {
            update(villager);
        }
    }
}
