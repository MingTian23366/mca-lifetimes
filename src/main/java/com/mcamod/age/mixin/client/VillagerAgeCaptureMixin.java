package com.mcamod.age.mixin.client;

import com.mcamod.age.ElderAgeCache;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.ElderVisualsAge;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.client.render.VillagerVisuals;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Copies the synced numeric age into render-thread side tables before MCA turns the entity into a
 * {@link VillagerVisuals} snapshot, and stamps the age onto the snapshot itself. The face redirect
 * runs inside that same capture, so the cache has to be filled at HEAD; the other elder hooks read
 * the stamped value after the snapshot has been built.
 */
@Mixin(VillagerVisuals.class)
public class VillagerAgeCaptureMixin implements ElderVisualsAge {
    @Unique
    private int mcaage$visualAge;

    @Override
    public int mcaage$visualAge() {
        return this.mcaage$visualAge;
    }

    @Override
    public void mcaage$setVisualAge(int age) {
        this.mcaage$visualAge = age;
    }

    @Inject(method = "capture(Lnet/conczin/mca/entity/VillagerLike;Lnet/minecraft/world/entity/LivingEntity;)"
            + "Lnet/conczin/mca/client/render/VillagerVisuals;",
            at = @At("HEAD"))
    private static void mcaage$captureAge(VillagerLike<?> villager, LivingEntity entity,
                                          CallbackInfoReturnable<VillagerVisuals> cir) {
        if (!ElderConfig.elderLook) {
            // No elder render layers are active, so nothing reads this table this frame.
            return;
        }
        if (entity instanceof VillagerEntityMCA mca) {
            ElderAgeCache.put(mca.getId(), VillagerAgeSync.get(mca));
        }
    }

    @Inject(method = "capture(Lnet/conczin/mca/entity/VillagerLike;Lnet/minecraft/world/entity/LivingEntity;)"
            + "Lnet/conczin/mca/client/render/VillagerVisuals;",
            at = @At("RETURN"))
    private static void mcaage$stampVisualAge(VillagerLike<?> villager, LivingEntity entity,
                                              CallbackInfoReturnable<VillagerVisuals> cir) {
        VillagerVisuals visuals = cir.getReturnValue();
        if (visuals == null) {
            return;
        }
        int age = ElderConfig.elderLook && entity instanceof VillagerEntityMCA mca
                ? VillagerAgeSync.get(mca) : 0;
        ((ElderVisualsAge) (Object) visuals).mcaage$setVisualAge(age);
    }
}