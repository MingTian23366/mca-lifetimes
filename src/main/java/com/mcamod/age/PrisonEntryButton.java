package com.mcamod.age;

import com.mcamod.age.mixin.PrisonInteractAccessor;
import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.network.Network;
import net.conczin.mca.network.c2s.InteractionVillagerMessage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The prison entry and release buttons, independent of MCA's dynamic layout.
 *
 * <p>A prisoner gets both buttons: 关押 stacks more days, 释放 lets him out. Everyone else keeps the
 * single 关押 entry. Admission for a non-prisoner is still decided by the server.</p>
 */
public final class PrisonEntryButton {

    private static final long REQUEST_TTL_NANOS = 2_000_000_000L;
    private static final long ANSWER_TTL_NANOS = 5_000_000_000L;
    private static final int MAX_CACHE = 512;

    private static final Map<UUID, Eligibility> ELIGIBILITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> REQUESTED_AT = new ConcurrentHashMap<>();

    static {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ELIGIBILITY.clear();
            REQUESTED_AT.clear();
        });
        ClientPlayNetworking.registerGlobalReceiver(PrisonEligibilityReply.TYPE,
                (payload, context) -> {
                    Eligibility answer = new Eligibility(payload.canImprison(),
                            System.nanoTime());
                    if (ELIGIBILITY.size() >= MAX_CACHE) {
                        ELIGIBILITY.clear();
                    }
                    ELIGIBILITY.put(payload.uuid(), answer);
                    REQUESTED_AT.remove(payload.uuid());
                    context.client().execute(() -> {
                        if (context.client().gui.screen() instanceof InteractScreen screen) {
                            VillagerLike<?> villager = ((PrisonInteractAccessor) screen)
                                    .mcaage$villager();
                            Entity entity = villager == null ? null : villager.asEntity();
                            if (entity != null && payload.uuid().equals(entity.getUUID())) {
                                ensure(screen);
                            }
                        }
                    });
                });
    }

    private PrisonEntryButton() {
    }

    public static void ensure(InteractScreen screen) {
        if (!ElderConfig.prisonEnabled) {
            ScreenButtons.remove(screen, ScreenButtons.IMPRISON, ScreenButtons.RELEASE);
            return;
        }
        if (!"interact".equals(screen.getActiveScreen())) {
            return;
        }
        if (!ClientPlayNetworking.canSend(PrisonEligibilityQuery.TYPE)) {
            ScreenButtons.remove(screen, ScreenButtons.IMPRISON, ScreenButtons.RELEASE);
            return;
        }

        boolean giftMode = ((PrisonInteractAccessor) screen).mcaage$inGiftMode();
        VillagerLike<?> villager = ((PrisonInteractAccessor) screen).mcaage$villager();
        if (villager == null) {
            return;
        }
        Entity entity = villager.asEntity();
        if (!(entity instanceof VillagerEntityMCA)) {
            return;
        }

        // The synced flag answers "is he locked up" on the first frame; a prisoner never has to
        // ask the server, so the reply packet keeps its old shape.
        boolean prisoner = entity instanceof PrisonerAccess access && access.mcaage$isPrisoner();
        if (prisoner) {
            ensurePair(screen, entity, giftMode);
            return;
        }
        ensureEntry(screen, entity, giftMode);
    }

    private static void ensurePair(InteractScreen screen, Entity entity, boolean giftMode) {
        if (ScreenButtons.count(screen, ScreenButtons.IMPRISON) != 1
                || ScreenButtons.count(screen, ScreenButtons.RELEASE) != 1) {
            ScreenButtons.remove(screen, ScreenButtons.IMPRISON, ScreenButtons.RELEASE);
            int x = ScreenButtons.columnX(screen);
            Button imprison = Button.builder(ScreenButtons.IMPRISON,
                            pressed -> screen.setLayout("prison_menu"))
                    .bounds(x, ScreenButtons.rowY(screen, 0), ScreenButtons.NATIVE_WIDTH, 20)
                    .build();
            Button release = Button.builder(ScreenButtons.RELEASE, pressed -> {
                Network.sendToServer(new InteractionVillagerMessage(
                        "release_prisoner", entity.getUUID()));
                Minecraft.getInstance().setScreenAndShow(null);
            }).bounds(x, ScreenButtons.rowY(screen, 1), ScreenButtons.NATIVE_WIDTH, 20).build();
            ScreenButtons.add(screen, imprison);
            ScreenButtons.add(screen, release);
        }
        Button imprison = ScreenButtons.find(screen, ScreenButtons.IMPRISON);
        if (imprison != null) {
            imprison.setX(ScreenButtons.columnX(screen));
            imprison.setY(ScreenButtons.rowY(screen, 0));
            imprison.active = !giftMode;
        }
        Button release = ScreenButtons.find(screen, ScreenButtons.RELEASE);
        if (release != null) {
            release.setX(ScreenButtons.columnX(screen));
            release.setY(ScreenButtons.rowY(screen, 1));
            release.active = !giftMode;
        }
    }

    private static void ensureEntry(InteractScreen screen, Entity entity, boolean giftMode) {
        ScreenButtons.remove(screen, ScreenButtons.RELEASE);
        Eligibility answer = ELIGIBILITY.get(entity.getUUID());
        if (answer != null && System.nanoTime() - answer.at() > ANSWER_TTL_NANOS) {
            request(entity.getUUID());
        }
        if (answer == null) {
            request(entity.getUUID());
            ScreenButtons.remove(screen, ScreenButtons.IMPRISON);
            return;
        }
        if (!answer.canImprison()) {
            ScreenButtons.remove(screen, ScreenButtons.IMPRISON);
            return;
        }
        Button existing = ScreenButtons.find(screen, ScreenButtons.IMPRISON);
        if (existing != null && ScreenButtons.count(screen, ScreenButtons.IMPRISON) == 1) {
            existing.setX(ScreenButtons.columnX(screen));
            existing.setY(ScreenButtons.rowY(screen, 0));
            existing.active = !giftMode;
            return;
        }
        ScreenButtons.remove(screen, ScreenButtons.IMPRISON);
        Button button = Button.builder(ScreenButtons.IMPRISON, pressed -> screen.setLayout("prison_menu"))
                .bounds(ScreenButtons.columnX(screen), ScreenButtons.rowY(screen, 0),
                        ScreenButtons.NATIVE_WIDTH, 20).build();
        button.active = !giftMode;
        ScreenButtons.add(screen, button);
    }

    private static void request(UUID uuid) {
        if (!ClientPlayNetworking.canSend(PrisonEligibilityQuery.TYPE)) {
            return;
        }
        long now = System.nanoTime();
        Long last = REQUESTED_AT.get(uuid);
        if (last != null && now - last < REQUEST_TTL_NANOS) {
            return;
        }
        if (REQUESTED_AT.size() >= MAX_CACHE) {
            REQUESTED_AT.clear();
        }
        REQUESTED_AT.put(uuid, now);
        ClientPlayNetworking.send(new PrisonEligibilityQuery(uuid));
    }

    /** Server answer to an eligibility query: admission plus the monotonic time it arrived. */
    private record Eligibility(boolean canImprison, long at) {
    }
}
