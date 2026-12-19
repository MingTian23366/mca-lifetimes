package com.mcamod.age.mixin;

import net.conczin.mca.entity.ai.Memories;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Gives the mod a way from Memories back to its owner entity (needed by the milk gift guard). */
@Mixin(Memories.class)
public interface MemoriesAccessor {
    @Accessor("brain")
    VillagerBrain<?> mcaage$brain();
}
