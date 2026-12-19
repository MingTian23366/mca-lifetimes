package com.mcamod.age;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * Client-to-server question asked before the prison button is shown. The client cannot read MCA's
 * village membership safely, so the server answers with the same rules used by the real intake.
 */
public final class PrisonEligibilityQuery implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PrisonEligibilityQuery> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(McaAgeMod.MOD_ID, "prison_eligibility"));

    public static final StreamCodec<io.netty.buffer.ByteBuf, PrisonEligibilityQuery> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, PrisonEligibilityQuery::mostBits,
                    ByteBufCodecs.VAR_LONG, PrisonEligibilityQuery::leastBits,
                    PrisonEligibilityQuery::new);

    private final UUID uuid;

    public PrisonEligibilityQuery(UUID uuid) {
        this.uuid = uuid;
    }

    private PrisonEligibilityQuery(long mostBits, long leastBits) {
        this(new UUID(mostBits, leastBits));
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

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> reply(player, payload.uuid()));
        });
    }

    private static void reply(ServerPlayer player, UUID uuid) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        Entity entity = level.getEntity(uuid);
        if (!(entity instanceof VillagerEntityMCA villager)
                || player.distanceToSqr(villager) > 4096.0) {
            ServerPlayNetworking.send(player, new PrisonEligibilityReply(uuid, false, false));
            return;
        }
        boolean prisoner = villager instanceof PrisonerAccess access
                && access.mcaage$isPrisoner();
        boolean canImprison = !prisoner && PrisonManager.canImprison(villager, player);
        ServerPlayNetworking.send(player, new PrisonEligibilityReply(uuid, canImprison, prisoner));
    }
}
