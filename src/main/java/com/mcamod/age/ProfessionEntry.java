package com.mcamod.age;

import com.mcamod.age.mixin.PrisonInteractAccessor;
import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renames MCA's own buttons and greys out the profession the villager already has.
 *
 * <p>The label is rewritten from the original text each layout pass, never from our own text, so a
 * rebuilt page cannot stack prefixes. The grey state is owned per button: only the buttons this
 * class switched off are switched back on, so MCA's gift-mode disable is never undone.</p>
 */
public final class ProfessionEntry {

    private static final Map<Button, Boolean> DISABLED = new WeakHashMap<>();

    private static final Component VANILLA_PROFESSIONS =
            Component.translatable("gui.button.professions");

    private static final Component VANILLA_NONE =
            Component.translatable("gui.button.profession.none");

    private static final Component RECRUIT = Component.translatable("mcaage.button.recruit");

    private static final Component RETIRE = Component.translatable("mcaage.button.retire_soldier");

    private ProfessionEntry() {
    }

    public static void ensure(InteractScreen screen) {
        String page = screen.getActiveScreen();
        if ("interact".equals(page)) {
            relabel(screen, VANILLA_PROFESSIONS, RECRUIT);
            return;
        }
        if (!"professions".equals(page)) {
            return;
        }
        VillagerEntityMCA mca = villager(screen);
        if (mca == null) {
            return;
        }
        boolean soldier = SoldierService.isGuard(mca) || SoldierService.isArcher(mca);
        if (soldier) {
            relabel(screen, VANILLA_NONE, RETIRE);
        } else {
            relabel(screen, RETIRE, VANILLA_NONE);
        }

        boolean gift = ((PrisonInteractAccessor) screen).mcaage$inGiftMode();
        disable(screen, "gui.button.profession.guard", SoldierService.isGuard(mca), gift);
        disable(screen, "gui.button.profession.archer", SoldierService.isArcher(mca), gift);
        Identifier profession = mca.getProfessionId();
        // MCA reports an unemployed adult as mca:none, vanilla as minecraft:none.
        boolean jobless = profession == null || "none".equals(profession.getPath());
        Button none = ScreenButtons.findByKey(screen, "gui.button.profession.none");
        if (none == null) {
            none = ScreenButtons.find(screen, RETIRE);
        }
        setActive(none, !soldier && jobless, gift);
    }

    private static VillagerEntityMCA villager(InteractScreen screen) {
        VillagerLike<?> like = ((PrisonInteractAccessor) screen).mcaage$villager();
        Entity entity = like == null ? null : like.asEntity();
        return entity instanceof VillagerEntityMCA mca ? mca : null;
    }

    private static void disable(InteractScreen screen, String key, boolean disable, boolean gift) {
        if (disable) {
            setActive(ScreenButtons.findByKey(screen, key), true, gift);
        } else {
            setActive(ScreenButtons.findByKey(screen, key), false, gift);
        }
    }

    private static void setActive(Button button, boolean disable, boolean gift) {
        if (button == null || gift) {
            return;
        }
        if (disable) {
            if (button.active) {
                button.active = false;
                DISABLED.put(button, Boolean.TRUE);
            }
        } else if (DISABLED.remove(button) != null) {
            button.active = true;
        }
    }

    private static void relabel(InteractScreen screen, Component from, Component to) {
        Button button = ScreenButtons.find(screen, from);
        if (button != null) {
            button.setMessage(to);
        }
    }
}
