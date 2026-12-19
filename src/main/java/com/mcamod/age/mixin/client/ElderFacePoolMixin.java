package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderAgeCache;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderRule;
import com.mcamod.age.McaAgeMod;
import com.mcamod.age.client.ElderAssets;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.client.resources.EyeTextureLayers;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ZombieVillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MCA 8.2 draws the face from {@link VillagerVisuals#eyes()} and the face texture is an eye
 * overlay selected by the entity's eye texture. {@code SkinExporter.getSkin} is the body skin,
 * not the face, so the old skin-export hook could never replace an elder face.
 *
 * <p>This redirects the single {@code EyeTextureLayers.capture(villager)} call while MCA builds
 * its render snapshot. The original {@code Appearance} is kept intact except for the texture:
 * definition, eye height, iris colours, heterochromia, rainbow and brightness all stay native,
 * so MCA's dynamic iris rendering continues to work on the elder overlay.</p>
 */
@Mixin(VillagerVisuals.class)
public class ElderFacePoolMixin {
    /** One cache row per face pool, addressed by the integer face index: no string key per frame. */
    private static final String[] POOLS = {
            "elder_male_70", "elder_male_80", "elder_male_90",
            "elder_female_70", "elder_female_80", "elder_female_90"};
    private static final Identifier[][] ELDER_FACES = new Identifier[POOLS.length][];

    @Redirect(
            method = "capture(Lnet/conczin/mca/entity/VillagerLike;Lnet/minecraft/world/entity/LivingEntity;)"
                    + "Lnet/conczin/mca/client/render/VillagerVisuals;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/conczin/mca/client/resources/EyeTextureLayers;capture"
                            + "(Lnet/conczin/mca/entity/VillagerLike;)"
                            + "Lnet/conczin/mca/client/resources/EyeTextureLayers$Appearance;"
            )
    )
    private static EyeTextureLayers.Appearance mcaage$elderFace(VillagerLike<?> villager) {
        EyeTextureLayers.Appearance original = EyeTextureLayers.capture(villager);
        if (!ElderConfig.elderLook || villager == null
                || villager instanceof ZombieVillagerEntityMCA) {
            return original;
        }
        if (original == null || original.texture() == null || villager.getGenetics() == null) {
            return original;
        }

        Mob entity = villager.asEntity();
        if (entity == null) {
            return original;
        }
        int age = ElderAgeCache.get(entity.getId());
        boolean female = villager.getGenetics().getGender() == Gender.FEMALE;
        String pool = ElderRule.elderFacePool(age, female);
        if (pool == null) {
            return original;
        }

        String path = original.texture().getPath();
        if (!path.startsWith("skins/face/") || !path.endsWith(".png")) {
            return original;
        }
        int index = faceIndex(path);
        int row = rowOf(pool);
        if (index < 0 || row < 0) {
            return original;
        }

        Identifier[] faces = ELDER_FACES[row];
        if (faces == null) {
            faces = new Identifier[100];
            ELDER_FACES[row] = faces;
        }
        Identifier elder = faces[index];
        if (elder == null) {
            elder = Identifier.fromNamespaceAndPath(
                    McaAgeMod.RESOURCE_NAMESPACE, "skins/face/" + pool + "/" + index + ".png");
            faces[index] = elder;
        }
        if (!ElderAssets.exists(elder)) {
            return original;
        }

        return new EyeTextureLayers.Appearance(
                original.style(),
                elder,
                original.definition(),
                original.height(),
                original.rightColor(),
                original.leftColor(),
                original.heterochromia(),
                original.rainbow(),
                original.brightness());
    }

    private static int rowOf(String pool) {
        for (int i = 0; i < POOLS.length; i++) {
            if (POOLS[i].equals(pool)) {
                return i;
            }
        }
        return -1;
    }

    /** @return the numeric face index, or -1 when the path is not a numbered face sheet. */
    private static int faceIndex(String path) {
        int slash = path.lastIndexOf('/');
        if (slash < 0) {
            return -1;
        }
        String file = path.substring(slash + 1, path.length() - 4);
        if (file.isEmpty() || file.length() > 2) {
            return -1;
        }
        int value = 0;
        for (int i = 0; i < file.length(); i++) {
            char digit = file.charAt(i);
            if (digit < '0' || digit > '9') {
                return -1;
            }
            value = value * 10 + (digit - '0');
        }
        return value;
    }
}
