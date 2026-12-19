package com.mcamod.age.mixin;

import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the villager a VillagerBrain belongs to. */
@Mixin(VillagerBrain.class)
public interface VillagerBrainAccessor {
    @Accessor("entity")
    Mob mcaage$entity();
}
