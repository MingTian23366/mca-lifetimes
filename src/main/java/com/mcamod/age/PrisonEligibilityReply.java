package com.mcamod.age;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** Server answer for {@link PrisonEligibilityQuery}. */
public final class PrisonEligibilityReply implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PrisonEligibilityReply> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(McaAgeMod.MOD_ID, "prison_eligibility_reply"));

    public static final StreamCodec<io.netty.buffer.ByteBuf, PrisonEligibilityReply> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, PrisonEligibilityReply::mostBits,
                    ByteBufCodecs.VAR_LONG, PrisonEligibilityReply::leastBits,
                    ByteBufCodecs.BOOL, PrisonEligibilityReply::canImprison,
                    ByteBufCodecs.BOOL, PrisonEligibilityReply::prisoner,
                    PrisonEligibilityReply::new);

    private final UUID uuid;
    private final boolean canImprison;
    private final boolean prisoner;

    public PrisonEligibilityReply(UUID uuid, boolean canImprison, boolean prisoner) {
        this.uuid = uuid;
        this.canImprison = canImprison;
        this.prisoner = prisoner;
    }

    private PrisonEligibilityReply(long mostBits, long leastBits,
                                   boolean canImprison, boolean prisoner) {
        this(new UUID(mostBits, leastBits), canImprison, prisoner);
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

    public boolean canImprison() {
        return this.canImprison;
    }

    public boolean prisoner() {
        return this.prisoner;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }
}
