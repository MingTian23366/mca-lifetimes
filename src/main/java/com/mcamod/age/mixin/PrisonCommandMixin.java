package com.mcamod.age.mixin;

import com.mcamod.age.PrisonCommandGate;
import net.conczin.mca.entity.interaction.EntityCommandHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Base-class hook for the prison commands. MCA's villager handler overrides {@code handle}, so a
 * real villager is guarded by {@link PrisonVillagerCommandMixin}; this one covers every other
 * {@link EntityCommandHandler} user.
 */
@Mixin(EntityCommandHandler.class)
public abstract class PrisonCommandMixin {

    @Shadow
    @Final
    protected Entity entity;

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void mcaage$handlePrison(ServerPlayer player, String command,
                                     CallbackInfoReturnable<Boolean> cir) {
        Boolean result = PrisonCommandGate.handle(this.entity, player, command);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
