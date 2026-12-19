package com.mcamod.age.mixin.client;

import com.mcamod.age.AgeClock;
import com.mcamod.age.ElderConfig;
import net.conczin.mca.item.BlueprintItem;
import net.conczin.mca.item.TooltippedItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Adds 「今天是第 X 年 · 第 Y 天」 to the blueprint tooltip, so the date is always readable. */
@Mixin(TooltippedItem.class)
public class BlueprintCalendarMixin {
    @Inject(method = "appendHoverText(Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/Item$TooltipContext;"
            + "Lnet/minecraft/world/item/component/TooltipDisplay;"
            + "Ljava/util/function/Consumer;"
            + "Lnet/minecraft/world/item/TooltipFlag;)V", at = @At("TAIL"))
    private void mcaage$appendCalendar(ItemStack stack, Item.TooltipContext context,
                                       TooltipDisplay display, Consumer<Component> consumer,
                                       TooltipFlag flag, CallbackInfo ci) {
        if (!((Object) this instanceof BlueprintItem) || !ElderConfig.calendarHud) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        long day = AgeClock.day(level);
        consumer.accept(Component.translatable("mcaage.calendar.tooltip",
                        Integer.toString(AgeClock.year(day)),
                        Integer.toString(AgeClock.dayOfYear(day)))
                .withStyle(ChatFormatting.GRAY));
    }
}
