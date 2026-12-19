package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.VillagerEditorItem;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * Client-to-server edit of one villager's lifespan. The value is applied to the exact entity the
 * editor was opened on (looked up by UUID) and re-read by the editor afterwards, so the row can
 * never show a number that the villager does not actually own.
 */
public final class SetLifespanPayload implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetLifespanPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(McaAgeMod.MOD_ID, "set_lifespan"));

    public static final StreamCodec<io.netty.buffer.ByteBuf, SetLifespanPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, SetLifespanPayload::mostBits,
                    ByteBufCodecs.VAR_LONG, SetLifespanPayload::leastBits,
                    ByteBufCodecs.VAR_INT, SetLifespanPayload::lifespan,
                    SetLifespanPayload::new);

    private static final double MAX_DISTANCE_SQR = 1024.0;

    private final UUID uuid;
    private final int lifespan;

    public SetLifespanPayload(UUID uuid, int lifespan) {
        this.uuid = uuid;
        this.lifespan = lifespan;
    }

    private SetLifespanPayload(long mostBits, long leastBits, int lifespan) {
        this(new UUID(mostBits, leastBits), lifespan);
    }

    public long mostBits() {
        return this.uuid.getMostSignificantBits();
    }

    public long leastBits() {
        return this.uuid.getLeastSignificantBits();
    }

    public UUID uuid() {
        return this.uuid;
    }

    public int lifespan() {
        return this.lifespan;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> apply(player, payload.uuid(), payload.lifespan()));
        });
    }

    private static void apply(ServerPlayer player, UUID uuid, int lifespan) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                && !(player.getMainHandItem().getItem() instanceof VillagerEditorItem)
                && !(player.getOffhandItem().getItem() instanceof VillagerEditorItem)) {
            McaAgeMod.log("lifespan edit rejected: {} has no editor permission or editor item",
                    player.getName().getString());
            return;
        }
        Entity entity = level.getEntity(uuid);
        if (!(entity instanceof VillagerEntityMCA villager)) {
            McaAgeMod.log("lifespan edit rejected: villager {} is not loaded", uuid);
            return;
        }
        if (player.distanceToSqr(villager) > MAX_DISTANCE_SQR) {
            McaAgeMod.log("lifespan edit rejected: villager {} is too far away", uuid);
            return;
        }

        // No age + 1 floor: a lifespan below the current age is valid and kills on the next
        // tick, which is what an editor "lower it until they pass" action expects.
        int wanted = Math.max(1, Math.min(100, lifespan));

        LifespanAccess access = (LifespanAccess) (Object) villager;
        VillagerDiscovery.markDiscovered(villager);
        Lifetimes.ensureAdultYears(villager, access);
        int previous = access.mcaage$lifespan();
        access.mcaage$setLifespan(wanted);
        if (!access.mcaage$dying()) {
            boolean changed = previous != wanted;
            double shown = Lifetimes.shownYears(villager);
            boolean atOrOver = Double.isFinite(shown) && shown >= wanted;
            if (changed || atOrOver) {
                // Any change re-decides the death moment on the next tick: raising cancels the
                // pending day, lowering pulls it forward. An explicit edit also clears an offline
                // grace period, otherwise the new lifespan would appear to be ignored.
                access.mcaage$setDeathAt(-1L);
                access.mcaage$setProtectUntilDay(-1L);
                access.mcaage$setForcedDeath(false);
                if (atOrOver) {
                    // Persist the immediate death instead of relying on a transient flag; the
                    // target chunk may unload before the next age tick.
                    Lifetimes.scheduleEditorDeath(villager, access);
                }
            }
        }
        VillagerAgeSync.setLifespan(villager, wanted);
        McaAgeMod.log("{} set {} lifespan to {}", player.getName().getString(),
                villager.getName().getString(), wanted);
    }
}
