package com.mcamod.age.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Client-side existence checks for the optional elder textures. */
public final class ElderAssets {
    private static final Map<Identifier, Boolean> CACHE = new ConcurrentHashMap<>();
    private static volatile Object lastManager;

    private ElderAssets() {
    }

    public static boolean exists(Identifier id) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) {
                return false;
            }
            Object manager = minecraft.getResourceManager();
            if (manager == null) {
                return false;
            }
            if (manager != lastManager) {
                // Resource reloads install a fresh manager; drop negatives/positives from the old pack.
                CACHE.clear();
                lastManager = manager;
            }
            Boolean cached = CACHE.get(id);
            if (cached != null) {
                return cached;
            }
            boolean present = minecraft.getResourceManager().getResource(id).isPresent();
            CACHE.put(id, present);
            return present;
        } catch (RuntimeException ignored) {
            // Resource manager not ready: do not poison the cache with a permanent false.
            return false;
        }
    }
}