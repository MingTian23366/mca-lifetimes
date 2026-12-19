package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.item.VillagerEditorItem;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Client-to-server request from the small age editor opened on MCA's villager editor screen. */
public final class SetAgePayload implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetAgePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(McaAgeMod.MOD_ID, "set_age"));

    public static final StreamCodec<io.netty.buffer.ByteBuf, SetAgePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, SetAgePayload::mostBits,
                    ByteBufCodecs.VAR_LONG, SetAgePayload::leastBits,
                    ByteBufCodecs.VAR_INT, SetAgePayload::age,
                    SetAgePayload::new);

    private static final double MAX_DISTANCE_SQR = 1024.0;

    private final UUID uuid;
    private final int age;

    public SetAgePayload(UUID uuid, int age) {
        this.uuid = uuid;
        this.age = age;
    }

    private SetAgePayload(long mostBits, long leastBits, int age) {
        this(new UUID(mostBits, leastBits), age);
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

    public int age() {
        return this.age;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> AgeEditing.apply(player, payload.uuid(), payload.age()));
        });
    }

    /** Server side validation and application. */
    private static final class AgeEditing {
        private AgeEditing() {
        }

        static void apply(ServerPlayer player, UUID uuid, int age) {
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                    && !(player.getMainHandItem().getItem() instanceof VillagerEditorItem)
                    && !(player.getOffhandItem().getItem() instanceof VillagerEditorItem)) {
                McaAgeMod.log("age edit rejected: {} has no editor permission or editor item",
                        player.getName().getString());
                return;
            }
            if (age < 1 || age > ElderConfig.maxEditableAge) {
                McaAgeMod.log("age edit rejected: {} outside 1-{}", age,
                        ElderConfig.maxEditableAge);
                return;
            }
            Entity entity = level.getEntity(uuid);
            if (!(entity instanceof VillagerEntityMCA villager)) {
                McaAgeMod.log("age edit rejected: villager {} is not loaded", uuid);
                return;
            }
            if (player.distanceToSqr(villager) > MAX_DISTANCE_SQR) {
                McaAgeMod.log("age edit rejected: villager {} is too far away", uuid);
                return;
            }

            // MCA's age counter is negative for minors and zero for adults. Setting the counter
            // first keeps the body, hitbox and vanilla breeding age in the same stage as the
            // number we store on top of it.
            VillagerDiscovery.markDiscovered(villager);
            AgeState previousStage = villager.getAgeState();
            if (age < Lifetimes.ADULT_AGE) {
                int maxAge = Math.max(1, AgeState.getMaxAge());
                int nativeAge = (int) Math.round(age / Lifetimes.ADULT_AGE * maxAge) - maxAge;
                villager.setAge(nativeAge);
            } else if (villager.getAgeState() != AgeState.ADULT) {
                villager.setAge(0);
            }
            AgeState newStage = villager.getAgeState();
            if (newStage != previousStage) {
                // MCA swaps the outfit inside onAgeStateChanged; a plain setAge skips that callback,
                // so an adult raised from a baby would keep the baby sheet forever.
                villager.randomizeClothes();
                villager.refreshDimensions();
            }

            LifespanAccess lifespan = (LifespanAccess) (Object) villager;
            if (lifespan.mcaage$dying()) {
                return;
            }
            lifespan.mcaage$setYears(age);
            lifespan.mcaage$setDying(false);
            lifespan.mcaage$setDeathAt(-1L);
            lifespan.mcaage$setProtectUntilDay(-1L);
            lifespan.mcaage$setAnchorDay(AgeClock.day(villager.level()));
            // Age and lifespan are independent.  Raising the age above the lifespan is a valid
            // way to make the villager pass on the next tick; lowering it must not silently
            // rewrite the lifespan the player set in the editor.
            int currentLifespan = lifespan.mcaage$lifespan();
            if (currentLifespan <= 0) {
                currentLifespan = LifespanTable.roll(villager.getRandom());
                lifespan.mcaage$setLifespan(currentLifespan);
            }
            if (age >= currentLifespan) {
                // Persist the editor's immediate death, so a chunk unload before the next age tick
                // cannot turn it into a random natural death later.
                Lifetimes.scheduleEditorDeath(villager, lifespan);
            } else {
                lifespan.mcaage$setForcedDeath(false);
            }
            VillagerAgeSync.set(villager, age);
            VillagerAgeSync.setLifespan(villager, currentLifespan);
            SpeedRule.refresh(villager, age);
            ElderHairAccess hair = (ElderHairAccess) (Object) villager;
            if (hair.mcaage$hairRev() < HairFix.HAIR_REV) {
                HairFix.apply(villager);
                hair.mcaage$setHairRev(HairFix.HAIR_REV);
                hair.mcaage$setHairNormalized(true);
            }
            ElderHairThin.refresh(villager, age, villager.getAgeState() == AgeState.ADULT);
            McaAgeMod.log("{} set {} to age {}", player.getName().getString(),
                    villager.getName().getString(), age);
        }
    }
}
