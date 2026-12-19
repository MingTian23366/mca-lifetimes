package com.mcamod.age.mixin;

import com.mcamod.age.ElderConfig;
import com.mcamod.age.HairFix;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.resources.HairStyleList;
import net.conczin.mca.resources.WeightedPool;
import net.conczin.mca.resources.data.skin.HairStyle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * MCA picks a random hair style here. Two fixes ride on this class.
 *
 * <p>First, 8.2 ships {@code male/19.png} and {@code female/19.png} as fully transparent sheets and
 * never excludes them, so a fresh villager can roll a bald head. The pool is rebuilt on every call,
 * so the blank entries are dropped from the copy instead of from shared state.</p>
 *
 * <p>Second, MCA's neutral pool still contains medium, long and test layered styles, so a male can
 * roll waist-length hair. Filtering the pick avoids that for a second before the post-spawn
 * correction runs. Player-selected hair is not touched.</p>
 */
@Mixin(HairStyleList.class)
public class HairStylePickMixin {

    @Shadow
    public HashMap<String, HairStyle> styles;

    @Inject(method = "getPool", at = @At("RETURN"))
    private void mcaage$dropBlankSheets(Gender gender,
                                        CallbackInfoReturnable<WeightedPool<String>> cir) {
        WeightedPool<String> pool = cir.getReturnValue();
        if (pool == null) {
            return;
        }
        pool.getEntries().removeIf(entry -> HairFix.isBlank(entry.getValue()));
    }

    @Inject(method = "pick", at = @At("RETURN"), cancellable = true)
    private void mcaage$pickShortHairForMales(Gender gender,
                                               CallbackInfoReturnable<HairStyle> cir) {
        HairStyle picked = cir.getReturnValue();
        if (picked == null || HairFix.isBlank(picked.getIdentifier())) {
            if (picked != null) {
                cir.setReturnValue(this.mcaage$fallback(gender));
            }
            return;
        }
        if (!ElderConfig.maleShortHair || gender != Gender.MALE) {
            return;
        }
        String id = picked.getIdentifier();
        boolean sideLayered = id.startsWith("mca:hair_style/layered/")
                && !HairFix.isHeadOnlyLayered(id);
        if (!HairFix.isLongStyle(id) && !sideLayered) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 32; attempt++) {
            String candidate = HairFix.shortMaleStyle(random.nextInt(Integer.MAX_VALUE));
            HairStyle style = this.styles.get(candidate);
            if (style != null && style.getGender() != Gender.FEMALE) {
                cir.setReturnValue(style);
                return;
            }
        }
    }

    private HairStyle mcaage$fallback(Gender gender) {
        String[] candidates = gender == Gender.FEMALE
                ? new String[]{"mca:skins/hair/female/3.png", "mca:skins/hair/female/8.png"}
                : new String[]{"mca:skins/hair/male/2.png", "mca:skins/hair/male/0.png"};
        for (String candidate : candidates) {
            HairStyle style = this.styles.get(candidate);
            if (style != null) {
                return style;
            }
        }
        return null;
    }
}
