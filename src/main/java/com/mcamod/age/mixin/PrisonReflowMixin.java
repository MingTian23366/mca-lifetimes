package com.mcamod.age.mixin;

import com.mcamod.age.PrisonEntryButton;
import com.mcamod.age.ProfessionEntry;
import net.conczin.mca.client.gui.AbstractDynamicScreen;
import net.conczin.mca.client.gui.InteractScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the entry button present after MCA rebuilds its dynamic layout. */
@Mixin(AbstractDynamicScreen.class)
public abstract class PrisonReflowMixin {

    @Inject(method = "setLayout", at = @At("TAIL"))
    private void mcaage$addEntryButton(String layout, CallbackInfo ci) {
        if (((Object) this) instanceof InteractScreen screen) {
            PrisonEntryButton.ensure(screen);
            ProfessionEntry.ensure(screen);
        }
    }
}
