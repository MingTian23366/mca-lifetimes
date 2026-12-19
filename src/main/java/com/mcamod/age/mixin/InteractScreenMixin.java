package com.mcamod.age.mixin;

import com.mcamod.age.AgeClock;
import com.mcamod.age.AgeLayout;
import com.mcamod.age.AgeText;
import com.mcamod.age.BabyFeed;
import com.mcamod.age.BabyFeedSync;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.PrisonClock;
import com.mcamod.age.PrisonData;
import com.mcamod.age.PrisonEntryButton;
import com.mcamod.age.PrisonerAccess;
import com.mcamod.age.ProfessionEntry;
import com.mcamod.age.SoldierRank;
import com.mcamod.age.SoldierService;
import com.mcamod.age.SoldierSync;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.Config;
import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.client.gui.MCAButton;
import net.conczin.mca.client.gui.widget.WidgetUtils;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.network.Network;
import net.conczin.mca.network.c2s.InteractionVillagerMessage;
import net.conczin.mca.registry.ProfessionsMCA;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Age line, baby bucket, pregnancy egg, kill star and the two service badges.
 *
 * <p>The rank badge and the kill star belong to the villager, not to one tab: MCA redraws the
 * name column on every layout of this screen, so both are painted whenever the screen is open.
 * The milk and pregnancy icons stay on the interaction page because only that page shows the
 * icon slot.</p>
 */
@Mixin(InteractScreen.class)
public class InteractScreenMixin {
    @Shadow
    @Final
    private VillagerLike<?> villager;

    @Unique
    private Component mcaage$ageLabel;

    @Unique
    private int mcaage$labelYears = Integer.MIN_VALUE;

    @Unique
    private boolean mcaage$labelHovered;

    /** Cached profession text width; the label is rebuilt only when the job or locale changes. */
    @Unique
    private String mcaage$professionWidthKey = "";

    @Unique
    private int mcaage$professionWidth;

    /** Cached badge labels and widths; invalidated when the rank or the language changes. */
    @Unique
    private SoldierRank mcaage$badgeCacheRank;

    @Unique
    private String mcaage$badgeCacheLocale = "";

    @Unique
    private Component mcaage$badgeBase;

    @Unique
    private Component mcaage$badgeHover;

    @Unique
    private Component mcaage$retiredBase;

    @Unique
    private Component mcaage$retiredHover;

    @Unique
    private int mcaage$badgeBaseWidth;

    @Unique
    private int mcaage$badgeHoverWidth;

    @Unique
    private int mcaage$retiredBaseWidth;

    @Unique
    private int mcaage$retiredHoverWidth;

    /** Prison badge cache: the remaining days are the only thing that changes per day. */
    @Unique
    private int mcaage$prisonRemaining = Integer.MIN_VALUE;

    @Unique
    private String mcaage$prisonLocale = "";

    @Unique
    private Component mcaage$prisonBase;

    @Unique
    private Component mcaage$prisonHover;

    @Unique
    private int mcaage$prisonBaseWidth;

    @Unique
    private int mcaage$prisonHoverWidth;

    @Unique
    private String mcaage$nameWidthKey = "";

    @Unique
    private int mcaage$nameWidth;

    /** Client ticks since the screen opened, used to age the icon cache. */
    @Unique
    private int mcaage$screenTicks;

    @Unique
    private int mcaage$iconCache = 0;

    @Unique
    private int mcaage$iconCacheAt = -1000;

    @Unique
    private boolean mcaage$iconCacheValid;

    @Unique
    private static final int ICON_CACHE_TICKS = 10;

    /** Vanilla milk bucket once the baby has been fed, empty bucket while it is still hungry. */
    @Unique
    private static final Identifier MILK_FULL =
            Identifier.withDefaultNamespace("textures/item/milk_bucket.png");

    @Unique
    private static final Identifier MILK_EMPTY =
            Identifier.withDefaultNamespace("textures/item/bucket.png");

    @Unique
    private static final Identifier PREGNANCY_EGG =
            Identifier.withDefaultNamespace("textures/item/egg.png");

    /** One slot for every status icon: the emerald slot right of the heart. */
    @Unique
    private static final int STATUS_ICON_X = 45;

    @Unique
    private static final int STATUS_ICON_Y = 120;

    @Unique
    private static final int STATUS_ICON_SIZE = 24;

    /** Only one icon is drawn at a time; draw and tooltip both read the same resolver. */
    @Unique
    private static final int ICON_NONE = 0;

    @Unique
    private static final int ICON_EGG = 1;

    @Unique
    private static final int ICON_MILK = 2;

    @Unique
    private static final int ICON_STAR = 3;

    /** Kill star takes the gift slot, which MCA leaves empty on every villager type. */
    @Unique
    private static final Identifier KILL_STAR =
            Identifier.withDefaultNamespace("textures/item/nether_star.png");

    @Unique
    private static final int KILL_ICON_SIZE = 15;

    @Unique
    private static final float KILL_ICON_INSET = (16 - KILL_ICON_SIZE) / 2.0f;

    /** Draw size of the vanilla bucket sheet inside the 16px icon cell. */
    @Unique
    private static final int BUCKET_ICON_SIZE = 15;

    @Unique
    private static final float BUCKET_ICON_INSET = (16 - BUCKET_ICON_SIZE) / 2.0f;

    /**
     * MCA draws the profession on its own row, normally at (10, 47) and one line lower once the
     * numeric age row is inserted. The badge text starts after that frame, a two pixel gap, and
     * its own left padding: 10 + width + 3 + 2 + 3.
     */
    @Unique
    private static final int BADGE_TEXT_OFFSET = 8;

    /** Tooltip frame height: nine pixel line plus the same padding above and below. */
    @Unique
    private static final int BADGE_HEIGHT = 15;

    @ModifyVariable(method = "hoveringOverText", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int mcaage$shiftHoverY(int y) {
        return AgeLayout.shiftedY(AgeLayout.COLUMN_X, y);
    }

    /**
     * Re-runs the appended prison button and the two relabels once per client tick. Order matters:
     * the prison button decides its own row first, and the relabel works on MCA's own widgets only.
     */
    @Inject(method = "tick", at = @At("TAIL"))
    private void mcaage$ensureButtons(CallbackInfo ci) {
        InteractScreen screen = (InteractScreen) (Object) this;
        mcaage$screenTicks++;
        // Layout state changes at most once per page click; scanning the widget list every frame
        // tick was pure overhead on an open screen. Run on even ticks so a new page still settles
        // within one client tick.
        if ((mcaage$screenTicks & 1) == 1) {
            return;
        }
        PrisonEntryButton.ensure(screen);
        ProfessionEntry.ensure(screen);
    }

    /**
     * The professions page's {@code none} slot retires a soldier instead of making him jobless.
     * MCA would route the click to {@code profession.none}; the label already reads 卸甲 at this
     * point, so the packet has to match the label. The packet is sent regardless of MCA's click
     * debounce: the server-side retire is idempotent, and letting the original handler run on a
     * fast click would silently turn the soldier into a civilian without the retirement message.
     */
    @Inject(method = "buttonPressed", at = @At("HEAD"), cancellable = true)
    private void mcaage$retireInsteadOfIdle(MCAButton button, CallbackInfo ci) {
        InteractScreen screen = (InteractScreen) (Object) this;
        if (!"professions".equals(screen.getActiveScreen())
                || !"gui.button.profession.none".equals(button.identifier())) {
            return;
        }
        Mob entity = this.villager == null ? null : this.villager.asEntity();
        if (!(entity instanceof VillagerEntityMCA mca)) {
            return;
        }
        if (!SoldierService.isGuard(mca) && !SoldierService.isArcher(mca)) {
            return;
        }
        Network.sendToServer(new InteractionVillagerMessage("retire_soldier", mca.getUUID()));
        Minecraft.getInstance().setScreenAndShow(null);
        ci.cancel();
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mcaage$renderAge(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                  float partialTick, CallbackInfo ci) {
        if (!ElderConfig.showAge || this.villager == null) {
            return;
        }
        Mob entity = this.villager.asEntity();
        if (!(entity instanceof VillagerEntityMCA mca)) {
            return;
        }
        int years = VillagerAgeSync.currentYears(mca);
        int x = AgeLayout.ageLineX();
        int y = AgeLayout.ageLineY();
        // MCA's own rows use hoveringOver(x + 8, y - 16, 128, 16). Keep the same hit box so the
        // age line reacts exactly where the player expects, and swap the text in place instead of
        // opening a second tooltip. The lifespan is never shown here; only the age group is.
        boolean hovered = mouseX >= x + 8 && mouseX < x + 8 + 128
                && mouseY >= y - AgeLayout.ROW_HEIGHT && mouseY < y;
        if (this.mcaage$ageLabel == null || this.mcaage$labelYears != years
                || this.mcaage$labelHovered != hovered) {
            this.mcaage$labelYears = years;
            this.mcaage$labelHovered = hovered;
            this.mcaage$ageLabel = (hovered ? AgeText.stage(years) : AgeText.of(years))
                    .copy().withStyle(ChatFormatting.WHITE);
        }
        WidgetUtils.drawTooltip(graphics, Minecraft.getInstance().font,
                this.mcaage$ageLabel, x, y);
    }

    @Inject(method = "drawIcons", at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;"))
    private void mcaage$renderStatusIcon(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        int icon = mcaage$activeIcon();
        if (icon == ICON_NONE) {
            return;
        }
        if (icon == ICON_EGG) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, PREGNANCY_EGG,
                    (int) (STATUS_ICON_X / 1.5f), (int) (STATUS_ICON_Y / 1.5f),
                    0.0f, 0.0f, 16, 16, 16, 16);
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        if (icon == ICON_MILK) {
            boolean fed = mcaage$entity() instanceof VillagerEntityMCA mca
                    && BabyFeedSync.get(mca) == 0;
            // A vanilla bucket sheet fills all 16px while MCA's own icons only cover 9-13px of
            // their cell, so drawing it full size reads as oversized.
            pose.translate(STATUS_ICON_X / 1.5f + BUCKET_ICON_INSET,
                    STATUS_ICON_Y / 1.5f + BUCKET_ICON_INSET);
            pose.scale(BUCKET_ICON_SIZE / 16.0f, BUCKET_ICON_SIZE / 16.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, fed ? MILK_FULL : MILK_EMPTY,
                    0, 0, 0.0f, 0.0f, 16, 16, 16, 16);
        } else {
            pose.translate(STATUS_ICON_X / 1.5f + KILL_ICON_INSET,
                    STATUS_ICON_Y / 1.5f + KILL_ICON_INSET);
            pose.scale(KILL_ICON_SIZE / 16.0f, KILL_ICON_SIZE / 16.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, KILL_STAR,
                    0, 0, 0.0f, 0.0f, 16, 16, 16, 16);
        }
        pose.popMatrix();
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mcaage$renderStatusTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo ci) {
        // MCA calls drawIcons() from every layout, so the egg/bucket/star slot is painted on the
        // main page as well as the interaction page; gating on one layout would hide a tooltip
        // for an icon that is plainly on screen.
        int icon = mcaage$activeIcon();
        if (icon == ICON_NONE || !mcaage$overIcon(mouseX, mouseY, STATUS_ICON_X, STATUS_ICON_Y)
                || !(mcaage$entity() instanceof VillagerEntityMCA mca)) {
            return;
        }
        List<Component> lines = new ArrayList<>(2);
        if (icon == ICON_EGG) {
            lines.add(Component.translatable("mcaage.pregnancy.day",
                    Integer.toString(mcaage$pregnancyDay(mca))).withStyle(ChatFormatting.WHITE));
            if (SoldierSync.veteran(mca) && SoldierSync.kills(mca) > 0) {
                lines.add(mcaage$killsLine(mca));
            }
        } else if (icon == ICON_MILK) {
            int state = BabyFeedSync.get(mca);
            int shown = Math.max(1, Math.min(3, state));
            lines.add(state <= 0
                    ? Component.translatable("mcaage.baby.full").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("mcaage.baby.state" + shown, shown).withStyle(
                            shown == 1 ? ChatFormatting.YELLOW
                                    : shown == 2 ? ChatFormatting.GOLD : ChatFormatting.RED));
        } else {
            lines.add(mcaage$killsLine(mca));
        }
        WidgetUtils.drawTooltip(graphics, Minecraft.getInstance().font, lines,
                STATUS_ICON_X + 14, STATUS_ICON_Y + 22);
    }

    /** "歼敌：X" with a white label and the count in the rank colour the star shows. */
    @Unique
    private static Component mcaage$killsLine(VillagerEntityMCA mca) {
        int kills = SoldierSync.kills(mca);
        return Component.translatable("mcaage.soldier.kills",
                        Component.literal(Integer.toString(kills))
                                .withStyle(SoldierRank.of(kills).color()))
                .withStyle(ChatFormatting.WHITE);
    }

    /**
     * Rank and veteran badges. Each one is painted with MCA's own tooltip frame, the same box the
     * name and age lines use, so the badge reads as another field rather than part of the name.
     */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mcaage$renderBadges(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                     float partialTick, CallbackInfo ci) {
        if (!(mcaage$entity() instanceof VillagerEntityMCA mca) || BabyFeed.isBaby(mca)) {
            return;
        }
        mcaage$renderPrisonBadge(graphics, mca, mouseX, mouseY);
        if (!SoldierSync.veteran(mca)) {
            return;
        }
        boolean serving = mca.getProfession() == ProfessionsMCA.GUARD
                || mca.getProfession() == ProfessionsMCA.ARCHER;
        SoldierRank rank = SoldierRank.of(SoldierSync.kills(mca));
        mcaage$refreshBadgeCache(rank);
        int x = mcaage$professionBadgeX();
        int rowY = mcaage$professionRowY();
        // Tooltip frames are anchored at the mouse position, not at their own top-left corner:
        // the renderer offsets them by (12, -12). Use that real rectangle, and the widest of the
        // two labels so the expanded text does not pull the hit box out from under the cursor.
        int hitX = x + 12;
        int hitY = rowY - 12;
        if (serving) {
            int width = Math.max(mcaage$badgeBaseWidth, mcaage$badgeHoverWidth);
            boolean hovered = mcaage$overBadge(mouseX, mouseY, hitX, hitY, width, BADGE_HEIGHT);
            mcaage$badge(graphics, hovered ? mcaage$badgeHover : mcaage$badgeBase, x, rowY);
            return;
        }
        // Retired: one white frame that swaps its own text on hover, exactly like the age line.
        int width = Math.max(mcaage$retiredBaseWidth, mcaage$retiredHoverWidth);
        boolean hovered = mcaage$overBadge(mouseX, mouseY, hitX, hitY, width, BADGE_HEIGHT);
        mcaage$badge(graphics, hovered ? mcaage$retiredHover : mcaage$retiredBase, x, rowY);
    }

    /**
     * The red 囚犯 badge sits on the name row, right where the name frame ends. A life prisoner
     * gets 无期徒刑 on hover; a timed one gets the rounded-up remaining days.
     */
    @Unique
    private void mcaage$renderPrisonBadge(GuiGraphicsExtractor graphics, VillagerEntityMCA mca,
                                          int mouseX, int mouseY) {
        if (!ElderConfig.prisonEnabled) {
            return;
        }
        if (!(mca instanceof PrisonerAccess access) || !access.mcaage$isPrisoner()) {
            return;
        }
        var releaseKey = PrisonData.releaseAccessor();
        if (releaseKey == null) {
            return;
        }
        Long stored = mca.getEntityData().get(releaseKey);
        int remaining = PrisonClock.remainingDays(stored == null ? 0L : stored,
                AgeClock.clock(mca.level()));
        mcaage$refreshPrisonBadge(remaining);
        Component base = mcaage$prisonBase;
        Component hover = mcaage$prisonHover;
        int width = Math.max(mcaage$prisonBaseWidth, mcaage$prisonHoverWidth);
        int x = mcaage$nameBadgeX(mca);
        // MCA draws the name at y=28; the column constant is the profession row below it.
        int y = AgeLayout.COLUMN_BASE - 2;
        int screenWidth = ((InteractScreen) (Object) this).width;
        if (x + 12 + width + 7 > screenWidth - 4) {
            // A very long name leaves no room for the frame. Keep the badge in the panel instead
            // of letting it run off the edge; the one-glyph fallback still says 囚犯.
            base = Component.literal("囚").withStyle(ChatFormatting.RED);
            hover = base;
            width = Minecraft.getInstance().font.width(base);
            x = Math.max(AgeLayout.COLUMN_X, screenWidth - 4 - 12 - width - 7);
        }
        int hitX = x + 12;
        int hitY = y - 12;
        boolean hovered = mcaage$overBadge(mouseX, mouseY, hitX, hitY, width, BADGE_HEIGHT);
        mcaage$badge(graphics, hovered ? hover : base, x, y);
    }

    @Unique
    private void mcaage$refreshPrisonBadge(int remaining) {
        String locale = Minecraft.getInstance().getLanguageManager().getSelected();
        if (remaining == mcaage$prisonRemaining && locale.equals(mcaage$prisonLocale)
                && mcaage$prisonBase != null) {
            return;
        }
        mcaage$prisonRemaining = remaining;
        mcaage$prisonLocale = locale;
        mcaage$prisonBase = Component.translatable("mcaage.prison.badge")
                .withStyle(ChatFormatting.RED);
        mcaage$prisonHover = remaining < 0
                ? Component.translatable("mcaage.prison.badge.tip_forever")
                        .withStyle(ChatFormatting.RED)
                : Component.translatable("mcaage.prison.badge.tip", remaining)
                        .withStyle(ChatFormatting.RED);
        var font = Minecraft.getInstance().font;
        mcaage$prisonBaseWidth = font.width(mcaage$prisonBase);
        // Measure a three-digit day count once so the frame does not jump wider on hover.
        mcaage$prisonHoverWidth = Math.max(font.width(mcaage$prisonHover),
                font.width(Component.translatable("mcaage.prison.badge.tip", 999)));
    }

    @Unique
    private int mcaage$nameBadgeX(VillagerEntityMCA mca) {
        Component name = mca.getName();
        String key = name.getString() + "/"
                + Minecraft.getInstance().getLanguageManager().getSelected();
        if (!key.equals(mcaage$nameWidthKey)) {
            mcaage$nameWidth = Minecraft.getInstance().font.width(name);
            mcaage$nameWidthKey = key;
        }
        return AgeLayout.COLUMN_X + mcaage$nameWidth + BADGE_TEXT_OFFSET;
    }

    /**
     * Rebuilds the four badge labels only when the rank or the selected language changes. The
     * strings are translatable components, so a new locale needs a fresh set and a fresh width.
     */
    @Unique
    private void mcaage$refreshBadgeCache(SoldierRank rank) {
        String locale = Minecraft.getInstance().getLanguageManager().getSelected();
        if (rank == mcaage$badgeCacheRank && locale.equals(mcaage$badgeCacheLocale)
                && mcaage$badgeBase != null) {
            return;
        }
        mcaage$badgeCacheRank = rank;
        mcaage$badgeCacheLocale = locale;
        mcaage$badgeBase = Component.translatable(rank.langKey()).copy()
                .withStyle(rank.color());
        mcaage$badgeHover = Component.translatable(rank.hoverKey()).copy()
                .withStyle(rank.color());
        mcaage$retiredBase = Component.translatable("mcaage.rank.veteran").copy()
                .withStyle(ChatFormatting.WHITE);
        mcaage$retiredHover = Component.translatable("mcaage.rank.retired.tip",
                        Component.translatable(rank.langKey()).withStyle(rank.color())).copy()
                .withStyle(ChatFormatting.WHITE);
        var font = Minecraft.getInstance().font;
        mcaage$badgeBaseWidth = font.width(mcaage$badgeBase);
        mcaage$badgeHoverWidth = font.width(mcaage$badgeHover);
        mcaage$retiredBaseWidth = font.width(mcaage$retiredBase);
        mcaage$retiredHoverWidth = font.width(mcaage$retiredHover);
    }


    @Unique
    private Mob mcaage$entity() {
        return this.villager == null ? null : this.villager.asEntity();
    }

    /** True while this villager is expecting; null relationships happen on partially synced ones. */
    @Unique
    private boolean mcaage$pregnant() {
        if (!(mcaage$entity() instanceof VillagerEntityMCA mca) || BabyFeed.isBaby(mca)) {
            return false;
        }
        var relationship = mca.getRelationships();
        if (relationship == null) {
            return false;
        }
        var pregnancy = relationship.getPregnancy();
        return pregnancy != null && pregnancy.isPregnant();
    }

    /** MCA's profession row: one line under the name, one more while the age row is present. */
    @Unique
    private static int mcaage$professionRowY() {
        return AgeLayout.shiftedY(AgeLayout.COLUMN_X,
                AgeLayout.COLUMN_BASE + AgeLayout.LINE_HEIGHT);
    }

    /** Text anchor just right of the profession frame, a two pixel gap wide. */
    @Unique
    private int mcaage$professionBadgeX() {
        VillagerLike<?> current = this.villager;
        if (current == null) {
            return AgeLayout.COLUMN_X + BADGE_TEXT_OFFSET;
        }
        String key = current.getProfessionName() + "/"
                + Minecraft.getInstance().getLanguageManager().getSelected();
        if (!key.equals(mcaage$professionWidthKey)) {
            mcaage$professionWidth = Minecraft.getInstance().font.width(current.getProfessionText());
            mcaage$professionWidthKey = key;
        }
        return AgeLayout.COLUMN_X + mcaage$professionWidth + BADGE_TEXT_OFFSET;
    }

    /** A villager the player recruited and who has drawn blood at least once. */
    @Unique
    private boolean mcaage$served() {
        if (!(mcaage$entity() instanceof VillagerEntityMCA mca) || BabyFeed.isBaby(mca)) {
            return false;
        }
        return SoldierSync.veteran(mca) && SoldierSync.kills(mca) > 0;
    }

    /** One slot, one icon: pregnancy wins over the bucket, the bucket over the kill star. */
    @Unique
    private int mcaage$activeIcon() {
        // Draw and tooltip share this resolver, so caching it also guarantees they cannot disagree
        // about which icon is on screen. Half a second of staleness is invisible; the alternative
        // is a relationship/pregnancy query on every frame.
        if (mcaage$iconCacheValid && mcaage$screenTicks - mcaage$iconCacheAt < ICON_CACHE_TICKS) {
            return mcaage$iconCache;
        }
        int icon;
        if (ElderConfig.pregnancyIcon && mcaage$pregnant()) {
            icon = ICON_EGG;
        } else if (ElderConfig.babyFeeding && mcaage$entity() instanceof VillagerEntityMCA mca
                && BabyFeed.isBaby(mca)) {
            icon = ICON_MILK;
        } else {
            icon = mcaage$served() ? ICON_STAR : ICON_NONE;
        }
        mcaage$iconCache = icon;
        mcaage$iconCacheAt = mcaage$screenTicks;
        mcaage$iconCacheValid = true;
        return icon;
    }

    @Unique
    private static boolean mcaage$overIcon(int mouseX, int mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + STATUS_ICON_SIZE
                && mouseY >= y && mouseY < y + STATUS_ICON_SIZE;
    }

    /**
     * Badge hit test against the real tooltip rectangle. The frame adds three pixels of padding
     * around the text on every side, so the width needs six more than the glyphs.
     */
    @Unique
    private static boolean mcaage$overBadge(int mouseX, int mouseY, int left, int top,
                                            int width, int height) {
        return width > 0
                && mouseX >= left - 1 && mouseX < left + width + 7
                && mouseY >= top - 1 && mouseY < top + height + 1;
    }

    @Unique
    private static int mcaage$pregnancyDay(VillagerEntityMCA mca) {
        var relationship = mca.getRelationships();
        var pregnancy = relationship == null ? null : relationship.getPregnancy();
        if (pregnancy == null) {
            return 1;
        }
        int days = Math.max(1, ElderConfig.pregnancyDays);
        int threshold;
        try {
            threshold = Math.max(1, Config.getInstance().babyItemGrowUpTime);
        } catch (Throwable ignored) {
            threshold = 24_000;
        }
        int age = Math.max(0, pregnancy.getBabyAge());
        long day = 1L + (long) age * days / threshold;
        return (int) Math.max(Math.min(days, day), 1L);
    }

    /**
     * Draws one already-styled badge inside MCA's tooltip frame. Width and colour live in the
     * cached label, so this path allocates nothing and measures nothing per frame.
     */
    @Unique
    private static void mcaage$badge(GuiGraphicsExtractor graphics, Component label,
                                     int x, int y) {
        WidgetUtils.drawTooltip(graphics, Minecraft.getInstance().font, label, x, y);
    }
}
