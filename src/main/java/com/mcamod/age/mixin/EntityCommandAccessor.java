package com.mcamod.age.mixin;

import net.conczin.mca.entity.interaction.EntityCommandHandler;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The interaction entity lives on MCA's generic command-handler base, not on the villager
 * subclass. The type parameter erases to {@link Entity}, so the accessor must use that exact
 * descriptor or Mixin finds no matching field.
 */
@Mixin(EntityCommandHandler.class)
public interface EntityCommandAccessor {
    @Accessor("entity")
    Entity mcaage$entityRaw();
}
