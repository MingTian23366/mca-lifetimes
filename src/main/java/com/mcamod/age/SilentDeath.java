package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Removes a villager without a visible death performance. The entity still goes through MCA's own
 * {@code die} and {@code Relationship.finalizeDeath}, so the graveyard keeps owning the tombstone;
 * we only suppress drops, sound, particles and the tragedy broadcast.
 */
public final class SilentDeath {
    private static final List<PendingRemoval> PENDING = new ArrayList<>();

    private SilentDeath() {
    }

    public static void reset() {
        PENDING.clear();
    }

    public static void settle(VillagerEntityMCA villager) {
        if (villager == null || villager.isRemoved()) {
            return;
        }
        try {
            PregnancyCleanup.clear(villager);
        } catch (Throwable ignored) {
            // never let cleanup prevent the tombstone path
        }
        try {
            clearInventory(villager);
        } catch (Throwable ignored) {
            // inventory may be unavailable during a very early load
        }
        ((LifespanAccess) (Object) villager).mcaage$setSilentDeath(true);
        villager.setSilent(true);
        villager.setInvisible(true);

        if (villager.level() instanceof ServerLevel level) {
            villager.die(level.damageSources().generic());
        }
        // finalizeDeath runs after this tick and copies the entity NBT into the tombstone. Restore
        // the visual flags now so a later resurrection does not produce an invisible, silent villager.
        villager.setSilent(false);
        villager.setInvisible(false);
        if (villager.isAlive()) {
            villager.remove(Entity.RemovalReason.KILLED);
            return;
        }
        if (villager.level().getServer() != null) {
            PENDING.add(new PendingRemoval(villager.level().dimension(),
                    villager.getUUID(), villager.level().getServer().getTickCount() + 5));
        }
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        Iterator<PendingRemoval> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            PendingRemoval pending = iterator.next();
            if (now < pending.removeAt()) {
                continue;
            }
            ServerLevel level = server.getLevel(pending.dimension());
            if (level != null) {
                Entity entity = level.getEntity(pending.uuid());
                if (entity != null && !entity.isRemoved()) {
                    entity.remove(Entity.RemovalReason.KILLED);
                }
            }
            iterator.remove();
        }
    }

    private static void clearInventory(VillagerEntityMCA villager) {
        List<ItemStack> babies = new ArrayList<>();
        try {
            var inventory = villager.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!stack.isEmpty() && stack.getItem() instanceof net.conczin.mca.item.BabyItem) {
                    babies.add(stack.copy());
                }
            }
            inventory.clearContent();
            for (ItemStack baby : babies) {
                inventory.addItem(baby);
            }
        } catch (Throwable ignored) {
            // inventory is not ready during a very early load
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            villager.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private record PendingRemoval(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                                  UUID uuid, int removeAt) {
    }
}
