package com.mcamod.age.mixin;

import net.conczin.mca.entity.ai.Relationship;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads MCA's stored conception snapshot so a valid birth is never mistaken for a lost father. */
@Mixin(Relationship.class)
public interface RelationshipConceptionAccessor {
    @Accessor("conception")
    CompoundTag mcaage$conception();
}