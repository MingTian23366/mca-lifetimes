package com.mcamod.age.mixin;

import com.mcamod.age.PrisonCommandGate;
import net.conczin.mca.entity.interaction.VillagerCommandHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code VillagerCommandHandler#handle} overrides {@code EntityCommandHandler#handle} and runs its
 * own command table, so an injection on the base class never fires for a villager. Without this
 * hook a prisoner could still execute {@code procreate}, {@code sethome} and the other social
 * commands and walk straight out of the cell.
 *
 * <p>The entity field sits on the base class; shadowing it here finds nothing and fails the whole
 * mixin at class load, so the value comes through {@link EntityCommandAccessor}.</p>
 */
@Mixin(VillagerCommandHandler.class)
public abstract class PrisonVillagerCommandMixin {

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void mcaage$handlePrison(ServerPlayer player, String command,
                                     CallbackInfoReturnable<Boolean> cir) {
        Entity entity = ((EntityCommandAccessor) (Object) this).mcaage$entityRaw();
        Boolean result = PrisonCommandGate.handle(entity, player, command);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
