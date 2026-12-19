package com.mcamod.age.mixin;

import com.mcamod.age.CalendarNotifier;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The join event fires while the client is still on its loading screen, so the date line sent there
 * is dropped. {@code markClientLoaded} runs on the server thread when the client reports that the
 * world is on screen; that is the first moment an action-bar line is guaranteed to be visible.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class PlayerLoadedMixin {
    @Inject(method = "markClientLoaded", at = @At("HEAD"))
    private void mcaage$clientReady(CallbackInfo ci) {
        CalendarNotifier.onClientReady(((ServerGamePacketListenerImpl) (Object) this).player);
    }
}
