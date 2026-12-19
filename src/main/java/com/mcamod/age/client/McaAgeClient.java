package com.mcamod.age.client;

import com.mcamod.age.ElderAgeCache;
import com.mcamod.age.ElderRenderContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Client-only lifecycle hooks. */
public final class McaAgeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ElderAgeCache.clear();
            ElderBlinkTextures.clear();
            ElderRenderContext.setPool(null);
            ElderRenderContext.clearClothesAge();
        });
    }
}