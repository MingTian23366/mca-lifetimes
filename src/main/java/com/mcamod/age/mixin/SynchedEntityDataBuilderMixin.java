package com.mcamod.age.mixin;

import java.util.Arrays;

import com.mcamod.age.BuilderSlots;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The vanilla builder sizes its array from the class-tree registry count at construction.
 * Our age accessor is registered after VillagerEntityMCA has already been initialised, so its
 * id is exactly one past that array. Growing only when a define actually exceeds the array keeps
 * every other entity on the native path and lets the normal build() pass.
 *
 * <p>Ids are taken from the array itself rather than from the registry: in a large pack a
 * registry entry can be handed out twice, and a duplicate id kills the entity constructor. The
 * first free slot is always safe because it is read from the builder that is about to receive it.
 * Both sides allocate in the same order, so client and server still agree.</p>
 */
@Mixin(SynchedEntityData.Builder.class)
public abstract class SynchedEntityDataBuilderMixin implements BuilderSlots {
    @Shadow
    @Final
    @Mutable
    private SynchedEntityData.DataItem<?>[] itemsById;

    @Inject(method = "define", at = @At("HEAD"))
    private void mcaage$growForLateAccessor(EntityDataAccessor<?> accessor, Object value,
                                            CallbackInfoReturnable<SynchedEntityData.Builder> cir) {
        int id = accessor.id();
        if (id >= itemsById.length) {
            itemsById = Arrays.copyOf(itemsById, id + 1);
        }
    }

    @Override
    public int mcaage$freeSlot() {
        for (int i = 0; i < itemsById.length; i++) {
            if (itemsById[i] == null) {
                return i;
            }
        }
        int id = itemsById.length;
        itemsById = Arrays.copyOf(itemsById, id + 1);
        return id;
    }
}