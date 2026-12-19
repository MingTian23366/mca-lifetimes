package com.mcamod.age.mixin;

import com.mcamod.age.ElderHairAccess;
import com.mcamod.age.ElderHairThin;
import com.mcamod.age.Lifetimes;
import com.mcamod.age.OriginalHair;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.network.c2s.VillagerEditorSyncRequest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the editor in sync after a save without fighting a player's hair choice.
 *
 * <p>The 1.1.3 plan originally targeted {@code VillagerLike.syncFromEditor}, but that is an
 * interface default method on a class implemented by several entity types. This request handler
 * is the concrete server-side save point in 8.2 beta.4. A HEAD/TAIL pair records the hair before
 * the patch; if the player actually changed hair during this edit, the elder claim is released
 * instead of being reapplied over their selection.</p>
 */
@Mixin(VillagerEditorSyncRequest.class)
public class EditorHairGuardMixin {

    @Unique
    private static final ThreadLocal<OriginalHair> mcaage$hairBeforeEdit = new ThreadLocal<>();

    @Inject(method = "handleServer", at = @At("HEAD"))
    private void mcaage$captureHairBeforeEdit(ServerPlayer player, CallbackInfo ci) {
        mcaage$hairBeforeEdit.remove();
        VillagerEditorSyncRequest request = (VillagerEditorSyncRequest) (Object) this;
        VillagerEntityMCA villager = mcaage$find(request, player);
        if (villager != null) {
            ElderHairAccess access = (ElderHairAccess) (Object) villager;
            if (!access.mcaage$elderHair().isEmpty()) {
                mcaage$hairBeforeEdit.set(OriginalHair.capture(villager));
            }
        }
    }

    @Inject(method = "handleServer", at = @At("TAIL"))
    private void mcaage$refreshHairAfterEdit(ServerPlayer player, CallbackInfo ci) {
        OriginalHair before = mcaage$hairBeforeEdit.get();
        mcaage$hairBeforeEdit.remove();

        VillagerEditorSyncRequest request = (VillagerEditorSyncRequest) (Object) this;
        VillagerEntityMCA villager = mcaage$find(request, player);
        if (villager == null) {
            return;
        }

        ElderHairAccess access = (ElderHairAccess) (Object) villager;
        if (before != null && !before.matches(villager)) {
            // MCA 8.2.2's editor normalization clears a legacy-texture HairStyle sentinel while
            // keeping the layered elder sheets. Only a real layer change is a player hair edit.
            if (!ElderHairThin.hasClaim(villager) || !before.sameHairLayers(villager)) {
                // The player explicitly changed hair in the editor; let that choice win.
                access.mcaage$setElderHair("");
                access.mcaage$setOriginalHair(null);
                access.mcaage$setHairOptOut(true);
                return;
            }
        }

        if (request.uuid().equals(villager.getUUID())) {
            ElderHairThin.refresh(villager, (int) Math.floor(Lifetimes.shownYears(villager)),
                    villager.getAgeState() == AgeState.ADULT);
        }
    }

    @Unique
    private static VillagerEntityMCA mcaage$find(VillagerEditorSyncRequest request,
                                                 ServerPlayer player) {
        if (request == null || player == null || !(player.level() instanceof ServerLevel level)) {
            return null;
        }
        var entity = level.getEntity(request.uuid());
        return entity instanceof VillagerEntityMCA villager ? villager : null;
    }
}
