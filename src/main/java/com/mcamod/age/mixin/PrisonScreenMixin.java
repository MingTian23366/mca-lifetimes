package com.mcamod.age.mixin;

import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.client.gui.MCAButton;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.network.Network;
import net.conczin.mca.network.c2s.InteractionVillagerMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client-side routing for 关押, its three sentence choices, and 释放. */
@Mixin(InteractScreen.class)
public abstract class PrisonScreenMixin {

    @Shadow
    @Final
    private VillagerLike<?> villager;

    /**
     * Re-runs the layout once the screen is actually initialized. MCA may build and cache the
     * dynamic layout before this mixin is applied, so the constructor-time pass can miss the two
     * appended buttons; the init pass is the reliable point on every right-click.
     */
    @Inject(method = "init", at = @At("TAIL"))
    private void mcaage$ensurePrisonButtons(CallbackInfo ci) {
        InteractScreen screen = (InteractScreen) (Object) this;
        com.mcamod.age.PrisonEntryButton.ensure(screen);
        com.mcamod.age.ProfessionEntry.ensure(screen);
    }

    @Inject(method = "buttonPressed", at = @At("HEAD"), cancellable = true)
    private void mcaage$prisonButton(MCAButton button, CallbackInfo ci) {
        String id = button.identifier();

        if ("gui.button.imprison".equals(id)) {
            ((InteractScreen) (Object) this).setLayout("prison_menu");
            ci.cancel();
            return;
        }

        if ("gui.button.release_prisoner".equals(id)) {
            Entity entity = mcaage$entity();
            if (entity == null) {
                return;
            }
            Network.sendToServer(new InteractionVillagerMessage(
                    "release_prisoner", entity.getUUID()));
            Minecraft.getInstance().setScreenAndShow(null);
            ci.cancel();
            return;
        }

        if ("gui.button.backarrow".equals(id)
                && "prison_menu".equals(((InteractScreen) (Object) this).getActiveScreen())) {
            // The entry lives on the interaction page, not the conversation page.
            ((InteractScreen) (Object) this).setLayout("interact");
            com.mcamod.age.PrisonEntryButton.ensure((InteractScreen) (Object) this);
            ci.cancel();
            return;
        }

        if (id.startsWith("gui.button.imprison_")
                && "prison_menu".equals(((InteractScreen) (Object) this).getActiveScreen())) {
            Entity entity = mcaage$entity();
            if (entity == null) {
                return;
            }
            String command = id.replace("gui.button.", "");
            Network.sendToServer(new InteractionVillagerMessage(
                    command, entity.getUUID()));
            Minecraft.getInstance().setScreenAndShow(null);
            ci.cancel();
        }
    }

    @Inject(method = "buttonPressed", at = @At("TAIL"))
    private void mcaage$refreshPrisonButton(MCAButton button, CallbackInfo ci) {
        if ("gui.button.gift".equals(button.identifier())) {
            com.mcamod.age.PrisonEntryButton.ensure((InteractScreen) (Object) this);
        }
    }

    private Entity mcaage$entity() {
        return this.villager == null ? null : this.villager.asEntity();
    }
}
