package com.mcamod.age.mixin;

import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.entity.VillagerLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the villager behind the interaction screen for the prison button reflow. */
@Mixin(InteractScreen.class)
public interface PrisonInteractAccessor {

    @Accessor("villager")
    VillagerLike<?> mcaage$villager();

    @Accessor("inGiftMode")
    boolean mcaage$inGiftMode();
}
