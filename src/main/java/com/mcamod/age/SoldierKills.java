package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Kill bookkeeping. Only serving soldiers count, and only hostile mobs count: a villager or a cow
 * killed on the way to the barracks is not a battle honour.
 */
public final class SoldierKills {

    private SoldierKills() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register(SoldierKills::afterDeath);
    }

    private static void afterDeath(LivingEntity dead, DamageSource source) {
        if (!SoldierService.isHostile(dead)) {
            return;
        }
        // The killing blow decides the credit, not whoever touched the mob last. Vanilla's
        // getKillCredit() prefers lastHurtByPlayer, so in a village defence where the player also
        // swung once, a guard's finishing hit used to disappear from the record. The damage
        // source's causing entity is the guard for melee and the shooter for an arrow.
        LivingEntity killer = source != null && source.getEntity() instanceof LivingEntity cause
                ? cause
                : dead.getKillCredit();
        // Veterans only. MCA drafts its own village guards before the player arrives; those men
        // enlist on first contact, so every kill made while nobody was watching stays off the
        // record and a fresh recruit is not handed a rank he never earned.
        if (!(killer instanceof VillagerEntityMCA villager)
                || !SoldierService.isSoldier(villager)
                || !SoldierService.veteran(villager)) {
            return;
        }
        SoldierAccess access = (SoldierAccess) villager;
        access.mcaage$setKills(access.mcaage$kills() + 1);
        // Crossing a threshold must take effect at once: the rank buff lands on the kill itself.
        SoldierBuffs.update(villager);
    }
}
