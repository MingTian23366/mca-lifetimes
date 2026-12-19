package com.mcamod.age.mixin;

import com.mcamod.age.Lifetimes;
import com.mcamod.age.LifespanAccess;
import com.mcamod.age.SoldierAccess;
import com.mcamod.age.SoldierRules;
import com.mcamod.age.SoldierService;
import com.mojang.serialization.Codec;
import net.conczin.mca.block.TombstoneBlock;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Fixed gravestone wording in place of MCA's "Here lies / name / rest in peace" trio.
 *
 * <p>A grave usually gets its villager through the remains item, which never passes through
 * {@code setEntity}. The record therefore lives in the snapshot nbt that the block stores anyway,
 * and is read back lazily the first time the plaque text is built.</p>
 */
@Mixin(TombstoneBlock.Data.class)
public abstract class TombstoneEpitaphMixin {

    @Unique
    private int mcaageGraveAge = -1;

    @Unique
    private int mcaageGraveKills;

    @Unique
    private boolean mcaageGraveBattle;

    /** True once setEntity or loadAdditional supplied the battle flag; readFromRemains then keeps it. */
    @Unique
    private boolean mcaageGraveBattleKnown;

    /** True after the snapshot has been inspected once, so a legacy grave is not reflected every frame. */
    @Unique
    private boolean mcaageRemainsChecked;

    @Unique
    private static Field mcaageNbtField;

    @Unique
    private static boolean mcaageNbtFieldTried;

    @Shadow
    private String text;

    @Shadow
    private Optional<?> entityData;

    @Shadow
    public abstract boolean hasEntity();

    @Shadow
    public abstract Optional<String> getEntityName();

    @Shadow
    public abstract Optional<UUID> getEntityUuid();

    @Inject(method = "setEntity", at = @At("HEAD"))
    private void mcaage$captureRecord(Entity entity, CallbackInfo ci) {
        if (!(entity instanceof VillagerEntityMCA villager)) {
            return;
        }
        // Lifetimes showedYears fills in a starting age for adults that predate this layer, so a grave
        // never has to fall back to MCA's English trio just because the number was still unset.
        double years = Lifetimes.shownYears(villager);
        mcaageGraveAge = Double.isFinite(years) && years >= 0.0 ? (int) Math.floor(years) : -1;
        mcaageGraveKills = ((SoldierAccess) villager).mcaage$kills();
        // Battle wording follows how the villager actually died, not whether he ever scored a
        // kill: a fresh recruit cut down by a zombie is a battle death, an old hero dying in bed
        // is not. The dying/silent flags mark a natural settlement, so a stale last-damage source
        // from an earlier fight cannot turn that death into 战死.
        boolean natural = villager instanceof LifespanAccess access
                && (access.mcaage$dying() || access.mcaage$silentDeath());
        boolean battle = !natural
                && SoldierService.battleDeath(villager, villager.getLastDamageSource());
        if (!battle && !natural && villager.getLastDamageSource() == null && mcaageGraveKills > 0) {
            battle = true;
        }
        mcaageGraveBattle = battle;
        mcaageGraveBattleKnown = true;
        mcaageRemainsChecked = true;
    }

    @Inject(method = "getDisplayText", at = @At("HEAD"), cancellable = true)
    private void mcaage$fixedEpitaph(Function<String, String> translate,
                                     CallbackInfoReturnable<String> cir) {
        mcaage$readFromRemains();
        // A gravestone the player wrote on keeps the player's words. Everything else gets the
        // fixed triplet; an unknown age drops only the age line, never the Chinese wording.
        if ((this.text != null && !this.text.isEmpty()) || !this.hasEntity()) {
            return;
        }
        String name = this.getEntityName().orElse("");
        StringBuilder out = new StringBuilder();
        out.append(translate.apply(SoldierRules.headerKey(mcaageGraveBattle))).append('\n');
        out.append(name);
        if (mcaageGraveAge >= 0) {
            String ageLine = ageLine(mcaageGraveAge);
            // A key gap for that decade must not leave an empty line between name and kill count.
            if (!ageLine.isEmpty()) {
                out.append('\n').append(ageLine);
            }
        }
        if (mcaageGraveKills > 0) {
            out.append('\n').append(translate.apply("mcaage.grave.kills.prefix"))
                    .append(mcaageGraveKills);
        }
        cir.setReturnValue(out.toString());
    }

    /**
     * Pulls age and service record out of the entity snapshot the grave already carries. The
     * snapshot type is package-private with no accessor, so the one field is read reflectively,
     * once per grave and cached afterwards.
     */
    @Unique
    private void mcaage$readFromRemains() {
        if (mcaageGraveAge >= 0 || mcaageRemainsChecked) {
            return;
        }
        Optional<?> data = this.entityData;
        if (data == null || data.isEmpty()) {
            return;
        }
        try {
            Field field = mcaage$nbtField();
            if (field == null || !(field.get(data.get()) instanceof CompoundTag nbt)) {
                mcaageRemainsChecked = true;
                return;
            }
            double years = nbt.getDoubleOr("mcaageYears", -1.0);
            if (Double.isFinite(years) && years >= 0.0) {
                Optional<UUID> uuid = getEntityUuid();
                if (uuid.isPresent()) {
                    years = Lifetimes.shownYears(uuid.get(), years);
                }
                mcaageGraveAge = (int) Math.floor(years);
            }
            mcaageGraveKills = Math.max(0, nbt.getIntOr("mcaageKills", 0));
            // The snapshot never carried a battle flag; only use the legacy kills>0 guess when
            // neither setEntity nor loadAdditional already established the real cause.
            if (!mcaageGraveBattleKnown) {
                mcaageGraveBattle = mcaageGraveKills > 0;
            }
            mcaageRemainsChecked = true;
        } catch (Throwable ignored) {
            // A reflection miss must never stop the gravestone from rendering, and must not be
            // retried on every frame of the same plaque.
            mcaageRemainsChecked = true;
        }
    }

    @Unique
    private static Field mcaage$nbtField() {
        Field field = mcaageNbtField;
        if (field != null) {
            return field;
        }
        if (mcaageNbtFieldTried) {
            return null;
        }
        mcaageNbtFieldTried = true;
        try {
            field = Class.forName("net.conczin.mca.block.TombstoneBlock$Data$EntityData")
                    .getDeclaredField("nbt");
            field.setAccessible(true);
        } catch (Throwable ignored) {
            field = null;
        }
        mcaageNbtField = field;
        return field;
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void mcaage$loadRecord(ValueInput input, CallbackInfo ci) {
        mcaageGraveAge = input.getIntOr("mcaageGraveAge", -1);
        mcaageGraveKills = input.getIntOr("mcaageGraveKills", 0);
        Optional<Boolean> battle = input.read("mcaageGraveBattle", Codec.BOOL);
        mcaageGraveBattle = battle.orElse(false);
        // Only a grave that actually carries the key owns an authoritative flag. Very old graves
        // must keep the kills>0 legacy fallback instead of silently becoming non-battle, and must
        // still inspect their entity snapshot once for an age/kill record this block did not save.
        mcaageGraveBattleKnown = battle.isPresent();
        mcaageRemainsChecked = mcaageGraveAge >= 0 || battle.isPresent();
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void mcaage$saveRecord(ValueOutput output, CallbackInfo ci) {
        output.putInt("mcaageGraveAge", mcaageGraveAge);
        output.putInt("mcaageGraveKills", mcaageGraveKills);
        output.putBoolean("mcaageGraveBattle", mcaageGraveBattle);
    }

    private static String ageLine(int age) {
        String key = SoldierRules.ageKey(age);
        // MCA passes I18n.get(key) with no arguments. A key containing %s would therefore render
        // as "Format error: ..." before the placeholder could be replaced. Resolve it as a
        // translatable component with the age argument instead.
        return key == null ? "" : Component.translatable(key, age).getString();
    }
}
