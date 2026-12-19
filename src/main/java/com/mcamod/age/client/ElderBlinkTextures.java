package com.mcamod.age.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.mcamod.age.McaAgeMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * The elder blink sheets are read by MCA through the texture manager, which resolves an id under
 * {@code textures/}; they ship next to the faces under {@code skins/face/} instead. Uploading them
 * once as a dynamic texture and handing out the registered id keeps the blink sheet out of the
 * missing-texture path, where every blink frame drew the purple checkerboard.
 */
public final class ElderBlinkTextures {
    private static final Map<String, Identifier> RESOLVED = new ConcurrentHashMap<>();
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private static final Set<Identifier> REGISTERED = ConcurrentHashMap.newKeySet();

    private ElderBlinkTextures() {
    }

    /** Drops lookup caches on disconnect so a changed resource pack is resolved again next join. */
    public static void clear() {
        RESOLVED.clear();
        MISSING.clear();
    }

    /** @return the registered blink id for the pool, or {@code null} to keep MCA's own sheet. */
    public static Identifier get(String pool) {
        if (pool == null || MISSING.contains(pool)) {
            return null;
        }
        Identifier cached = RESOLVED.get(pool);
        if (cached != null) {
            return cached;
        }
        Identifier resolved = resolve(pool);
        if (resolved == null) {
            MISSING.add(pool);
            return null;
        }
        RESOLVED.put(pool, resolved);
        return resolved;
    }

    private static Identifier resolve(String pool) {
        if (!pool.startsWith("elder_")) {
            return null;
        }
        Identifier id = Identifier.fromNamespaceAndPath(McaAgeMod.RESOURCE_NAMESPACE,
                "skins/face/elder_blink_" + pool.substring("elder_".length()) + ".png");
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return null;
        }
        if (!REGISTERED.add(id)) {
            return id;
        }
        try {
            Resource resource = minecraft.getResourceManager().getResource(id).orElse(null);
            if (resource == null) {
                REGISTERED.remove(id);
                return null;
            }
            NativeImage image;
            try (InputStream stream = resource.open()) {
                image = NativeImage.read(stream);
            }
            minecraft.getTextureManager().register(id,
                    new DynamicTexture(() -> "lifetimes elder blink", image));
            return id;
        } catch (IOException | RuntimeException ignored) {
            REGISTERED.remove(id);
            return null;
        }
    }
}
