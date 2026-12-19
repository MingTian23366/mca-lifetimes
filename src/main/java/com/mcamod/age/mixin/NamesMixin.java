package com.mcamod.age.mixin;

import com.mcamod.age.ChineseNames;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.resources.Names;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces only the name MCA rolls for a newly created villager. Existing names are untouched. */
@Mixin(Names.class)
public class NamesMixin {
    @Inject(method = "pickCitizenName(Lnet/conczin/mca/entity/ai/relationship/Gender;Lnet/minecraft/world/entity/Entity;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void mcaage$pickChineseName(Gender gender, Entity entity,
                                               CallbackInfoReturnable<String> cir) {
        mcaage$replace(gender, cir);
    }

    @Inject(method = "pickCitizenName(Lnet/conczin/mca/entity/ai/relationship/Gender;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void mcaage$pickChineseName(Gender gender, CallbackInfoReturnable<String> cir) {
        mcaage$replace(gender, cir);
    }

    private static void mcaage$replace(Gender gender, CallbackInfoReturnable<String> cir) {
        if (!ChineseNames.isEnabled()) {
            return;
        }
        String name = ChineseNames.pickName(gender);
        if (name != null && !name.isEmpty()) {
            cir.setReturnValue(name);
        }
    }
}
