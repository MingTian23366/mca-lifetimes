package com.mcamod.age.mixin;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read and move a slider from outside its class. */
@Mixin(AbstractSliderButton.class)
public interface SliderInvoker {
    @Invoker("setValue")
    void mcaage$setValue(double value);

    @Accessor("value")
    double mcaage$value();
}
