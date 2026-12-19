package com.mcamod.age.mixin;

import com.mcamod.age.AgeStage;
import com.mcamod.age.AgeText;
import com.mcamod.age.EditorAge;
import com.mcamod.age.EditorAgeHost;
import com.mcamod.age.ElderConfig;
import com.mcamod.age.Lifetimes;
import com.mcamod.age.SetAgePayload;
import com.mcamod.age.SetLifespanPayload;
import com.mcamod.age.VillagerAgeSync;
import net.conczin.mca.client.gui.VillagerEditorScreen;
import net.conczin.mca.client.gui.widget.GeneSliderWidget;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/**
 * Turns MCA's native "age" slider in the villager editor into a real 1..max numeric age control.
 *
 * <p>The slider stays exactly where MCA puts it. It is not a separate bottom-right button:
 * dragging selects a life stage, while the four buttons around it select the exact year in
 * that stage. The value is sent only after the player releases the mouse, leaves the editor,
 * or MCA saves the editor.</p>
 */
@Mixin(VillagerEditorScreen.class)
public abstract class VillagerEditorAgeMixin implements EditorAgeHost {
    @Shadow
    @Final
    protected VillagerEntityMCA villager;

    @Shadow
    @Final
    UUID villagerUUID;

    @Shadow
    @Final
    UUID playerUUID;

    /**
     * MCA's own breeding-age field. It is written into the editor patch on "done", so it has to
     * agree with the exact year our buttons picked; otherwise MCA's save writes the old age back.
     */
    @Shadow
    private int villagerBreedingAge;

    @Unique
    private boolean mcaage$sliderPressed;

    @Unique
    private Integer mcaage$wantedYears;

    @Unique
    private long mcaage$lastChangeMs;

    @Unique
    private Integer mcaage$sentYears;

    @Unique
    private long mcaage$sentAtMs;

    @Unique
    private int mcaage$ageAttempts;

    @Unique
    private boolean mcaage$touched;

    @Unique
    private Integer mcaage$wantedLifespan;

    @Unique
    private long mcaage$lifespanChangedMs;

    @Unique
    private Integer mcaage$sentLifespan;

    @Unique
    private long mcaage$sentLifespanAtMs;

    @Unique
    private int mcaage$lifespanAttempts;

    @Unique
    private static final int MAX_EDIT_ATTEMPTS = 3;

    @Unique
    private boolean mcaage$lifespanTouched;

    @Unique
    private int mcaage$lifespanX = -1;

    @Unique
    private int mcaage$lifespanY = -1;

    @Unique
    private int mcaage$lifespanLabelValue = Integer.MIN_VALUE;

    @Unique
    private String mcaage$lifespanLabelLocale = "";

    @Unique
    private Component mcaage$lifespanLabel;

    /** {x, y, w, h, action}; MCA's screen does not forward clicks to added child widgets. */
    @Unique
    private final List<int[]> mcaage$hotspots = new java.util.ArrayList<>();

    @Unique
    private VillagerEntityMCA mcaage$cachedReal;

    @Unique
    private long mcaage$cachedRealAt;

    @Inject(method = "setPage", at = @At("HEAD"))
    private void mcaage$forgetSlider(String newPage, CallbackInfo ci) {
        // setPage() clears the screen's child widgets immediately after this hook. Rebuild our
        // buttons on every call, including a same-page refresh, or they disappear on init().
        EditorAge.unbind();
        this.mcaage$lifespanX = -1;
        this.mcaage$lifespanY = -1;
        this.mcaage$hotspots.clear();
    }

    @Inject(method = "setPage", at = @At("TAIL"))
    private void mcaage$enhanceAgeSlider(String newPage, CallbackInfo ci) {
        if (this.villager == null || !"general".equals(newPage)
                || this.villagerUUID == null || this.villagerUUID.equals(this.playerUUID)) {
            return;
        }

        GeneSliderWidget slider = this.mcaage$findAgeSlider();
        if (slider == null) {
            return;
        }

        if (this.mcaage$wantedYears == null) {
            this.mcaage$wantedYears = this.mcaage$villagerYears();
        }
        EditorAge.bind(slider, this);

        int years = this.mcaage$wantedYears;
        this.mcaage$setSlider(slider, years);

        int x = slider.getX();
        int y = slider.getY();
        int height = slider.getHeight();
        // Two columns of two buttons fit in the strip left of the slider; the right-hand side is
        // clipped by MCA's panel, so all four steps live here.
        int half = Math.max(9, height / 2 - 1);
        this.mcaage$addWidget(this.mcaage$stepButton(x - 44, y, half, 1, "+1"));
        this.mcaage$addWidget(this.mcaage$stepButton(x - 22, y, half, 10, "+10"));
        this.mcaage$addWidget(this.mcaage$stepButton(x - 44, y + half + 1, half, -1, "-1"));
        this.mcaage$addWidget(this.mcaage$stepButton(x - 22, y + half + 1, half, -10, "-10"));
        this.mcaage$hotspot(x - 44, y, 22, half, 1);
        this.mcaage$hotspot(x - 22, y, 22, half, 10);
        this.mcaage$hotspot(x - 44, y + half + 1, 22, half, -1);
        this.mcaage$hotspot(x - 22, y + half + 1, 22, half, -10);

        if (ElderConfig.editorShowLifespan) {
            // Keep a pending edit across a same-page rebuild; only read the live value once.
            if (this.mcaage$wantedLifespan == null) {
                this.mcaage$wantedLifespan = this.mcaage$liveLifespan();
            }
            // The lifespan row sits under the two age-button columns, so the left edge stays
            // aligned with the age controls instead of floating to the right of the slider.
            this.mcaage$lifespanX = x;
            this.mcaage$lifespanY = y + height + 3;
            this.mcaage$addWidget(Button.builder(Component.literal("-"),
                            button -> this.mcaage$stepLifespan(-1))
                    .bounds(x - 44, y + height + 3, 22, half).build());
            this.mcaage$addWidget(Button.builder(Component.literal("+"),
                            button -> this.mcaage$stepLifespan(1))
                    .bounds(x - 22, y + height + 3, 22, half).build());
            this.mcaage$hotspot(x - 44, y + height + 3, 22, half, 100 - 1);
            this.mcaage$hotspot(x - 22, y + height + 3, 22, half, 100 + 1);
        }
    }

    @Unique
    private void mcaage$hotspot(int x, int y, int width, int height, int action) {
        this.mcaage$hotspots.add(new int[]{x, y, width, height, action});
    }

    /**
     * MCA's screen consumes clicks before its child list, so the added buttons are clicked here
     * instead of through the vanilla widget dispatch.
     */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void mcaage$clickHotspot(MouseButtonEvent event, boolean doubleClick,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != 0) {
            return;
        }
        for (int[] spot : this.mcaage$hotspots) {
            if (event.x() < spot[0] || event.x() >= spot[0] + spot[2]
                    || event.y() < spot[1] || event.y() >= spot[1] + spot[3]) {
                continue;
            }
            int action = spot[4];
            if (action == 100 - 1) {
                this.mcaage$stepLifespan(-1);
            } else if (action == 100 + 1) {
                this.mcaage$stepLifespan(1);
            } else {
                this.mcaage$step(action);
            }
            cir.setReturnValue(true);
            return;
        }
    }

    @Unique
    private GeneSliderWidget mcaage$findAgeSlider() {
        String ageLabel = Component.translatable("gui.villager_editor.age").getString();
        String prefix = AgeText.labelPrefix();
        for (GuiEventListener child : ((Screen) (Object) this).children()) {
            if (child instanceof GeneSliderWidget slider) {
                String text = slider.getMessage().getString();
                if (text.equals(ageLabel) || text.startsWith(prefix)) {
                    return slider;
                }
            }
        }
        return null;
    }

    @Unique
    private Button mcaage$stepButton(int x, int y, int height, int step, String text) {
        return Button.builder(Component.literal(text), button -> this.mcaage$step(step))
                .bounds(x, y, 22, height)
                .build();
    }

    @Unique
    private <T extends GuiEventListener & Renderable & NarratableEntry> T mcaage$addWidget(T widget) {
        return ((ScreenInvoker) (Object) this).mcaage$addRenderableWidget(widget);
    }

    @Unique
    private void mcaage$step(int step) {
        int current = this.mcaage$currentYears();
        int wanted = Math.max(AgeStage.MIN_AGE, Math.min(ElderConfig.maxEditableAge, current + step));
        if (wanted != current) {
            this.mcaage$applyAge(wanted);
            // The step buttons are explicit edits; don't wait for the idle timer. This also makes
            // the server value immediately visible when the player clicks quickly.
            this.mcaage$flush();
        }
    }

    @Override
    public void mcaage$applyAge(int years) {
        int clamped = Math.max(AgeStage.MIN_AGE, Math.min(ElderConfig.maxEditableAge, years));
        if (clamped == this.mcaage$currentYears()) {
            return;
        }
        this.mcaage$wantedYears = clamped;
        this.mcaage$lastChangeMs = System.currentTimeMillis();
        this.mcaage$touched = true;

        GeneSliderWidget slider = EditorAge.slider();
        if (slider != null) {
            this.mcaage$setSlider(slider, clamped);
        }
    }

    @Unique
    private void mcaage$setSlider(GeneSliderWidget slider, int years) {
        ((SliderInvoker) slider).mcaage$setValue(this.mcaage$fraction(years));
        slider.setMessage(AgeText.of(years));
        // Keep the editor's own field in step with the handle we just placed. MCA writes this
        // value into the save patch, so leaving it at the age the screen opened with made "done"
        // restore the previous age.
        this.villagerBreedingAge = mcaage$nativeAge(years);
    }

    /** The native MCA age that matches a numeric year; negative below eighteen. */
    @Unique
    private static int mcaage$nativeAge(int years) {
        if (years < Lifetimes.ADULT_AGE) {
            int maxAge = Math.max(1, AgeState.getMaxAge());
            return (int) Math.round(years / (double) Lifetimes.ADULT_AGE * maxAge) - maxAge;
        }
        return 0;
    }

    @Unique
    private int mcaage$currentYears() {
        if (this.mcaage$wantedYears != null) {
            return this.mcaage$wantedYears;
        }
        return this.mcaage$villagerYears();
    }

    @Unique
    private int mcaage$liveLifespan() {
        VillagerEntityMCA real = this.mcaage$realVillager();
        if (real != null) {
            return VillagerAgeSync.lifespan(real);
        }
        return this.villager == null ? 100 : VillagerAgeSync.lifespan(this.villager);
    }

    /** Local value while a click is pending, then the value the server actually holds. */
    @Unique
    private int mcaage$currentLifespan() {
        int live = this.mcaage$liveLifespan();
        if (this.mcaage$wantedLifespan == null) {
            this.mcaage$wantedLifespan = live;
            return live;
        }
        if (live != this.mcaage$wantedLifespan
                && System.currentTimeMillis() - this.mcaage$lifespanChangedMs > 1500L) {
            this.mcaage$wantedLifespan = live;
        }
        return this.mcaage$wantedLifespan;
    }

    @Unique
    private void mcaage$stepLifespan(int step) {
        int current = this.mcaage$currentLifespan();
        // Lifespan is an independent 1..100 value.  It may be lower than the current age; the
        // next tick then treats the villager as having reached the end of life.
        int wanted = Math.max(1, Math.min(100, current + step));
        if (wanted != current) {
            this.mcaage$wantedLifespan = wanted;
            this.mcaage$lifespanChangedMs = System.currentTimeMillis();
            this.mcaage$lifespanTouched = true;
            this.mcaage$flushLifespan();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mcaage$renderLifespan(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                       float partialTick, CallbackInfo ci) {
        if (!ElderConfig.editorShowLifespan || this.mcaage$lifespanX < 0) {
            return;
        }
        int value = this.mcaage$currentLifespan();
        String locale = Minecraft.getInstance().getLanguageManager().getSelected();
        if (this.mcaage$lifespanLabel == null || this.mcaage$lifespanLabelValue != value
                || !locale.equals(this.mcaage$lifespanLabelLocale)) {
            this.mcaage$lifespanLabelValue = value;
            this.mcaage$lifespanLabelLocale = locale;
            this.mcaage$lifespanLabel = Component.translatable("mcaage.label.lifespan",
                            Integer.toString(value))
                    .withStyle(ChatFormatting.WHITE);
        }
        graphics.text(Minecraft.getInstance().font, this.mcaage$lifespanLabel,
                this.mcaage$lifespanX, this.mcaage$lifespanY, 0xFFFFFFFF, true);
    }

    /** The real villager standing in the world, looked up by UUID; the editor field is a copy. */
    @Unique
    private VillagerEntityMCA mcaage$realVillager() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || this.villagerUUID == null) {
            return null;
        }
        VillagerEntityMCA cached = this.mcaage$cachedReal;
        long now = System.currentTimeMillis();
        if (cached != null && cached.isAlive() && cached.level() == minecraft.level
                && now - this.mcaage$cachedRealAt < 500) {
            return cached;
        }
        // The editor normally holds the entity the player right-clicked, so the own instance is
        // the real one. Only search the level when that instance is no longer part of it; the
        // editor is opened from arm's reach, so the box stays small instead of a 64-block sweep
        // running on the render thread.
        VillagerEntityMCA real = this.villager;
        if (real == null || !real.isAlive() || real.level() != minecraft.level
                || !this.villagerUUID.equals(real.getUUID())) {
            List<VillagerEntityMCA> found = minecraft.level.getEntitiesOfClass(VillagerEntityMCA.class,
                    minecraft.player.getBoundingBox().inflate(16.0),
                    candidate -> this.villagerUUID.equals(candidate.getUUID()));
            real = found.isEmpty() ? null : found.get(0);
        }
        this.mcaage$cachedReal = real;
        this.mcaage$cachedRealAt = now;
        return real;
    }

    @Unique
    private int mcaage$liveYears() {
        VillagerEntityMCA real = this.mcaage$realVillager();
        if (real != null) {
            return Math.max(AgeStage.MIN_AGE, VillagerAgeSync.currentYears(real));
        }
        return this.villager == null ? AgeStage.MIN_AGE
                : Math.max(AgeStage.MIN_AGE, VillagerAgeSync.currentYears(this.villager));
    }

    @Unique
    private int mcaage$villagerYears() {
        // Same value as liveYears; the villager field is nullable while the screen resolves the
        // entity, so delegate instead of duplicating the lookup without its null guard.
        return mcaage$liveYears();
    }

    /** The slider has one stop per life stage; the buttons pick the exact year. */
    @Unique
    private double mcaage$fraction(int years) {
        int stops = Math.max(1, AgeStage.count() - 1);
        if (years >= AgeStage.MAX_AGE) {
            // 100 must be the far right of the track. Mapping it to ANCIENT.from() left the
            // handle at 90 and made the slider look capped at ninety years.
            return 1.0;
        }
        return Math.min(1.0, Math.max(0.0, AgeStage.indexOf(years) / (double) stops));
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void mcaage$trackSliderPress(MouseButtonEvent event, boolean doubleClick,
                                         CallbackInfoReturnable<Boolean> cir) {
        this.mcaage$sliderPressed = event.button() == 0 && this.mcaage$overAgeSlider(event);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"))
    private void mcaage$trackSliderDrag(MouseButtonEvent event, double offsetX, double offsetY,
                                        CallbackInfoReturnable<Boolean> cir) {
        if (event.button() == 0 && this.mcaage$overAgeSlider(event)) {
            this.mcaage$sliderPressed = true;
        }
    }

    @Unique
    private boolean mcaage$overAgeSlider(MouseButtonEvent event) {
        GeneSliderWidget slider = EditorAge.slider();
        return slider != null && slider.isMouseOver(event.x(), event.y());
    }

    /**
     * A slider drag or click only picks a life stage; the handle is read once the mouse is up.
     *
     * <p>This used to hook MCA's applyValue, which fires on every page rebuild too. Reading the
     * handle at release time means a rebuild can never look like a player edit, and MCA's own
     * breeding-age callback keeps running so the save patch carries the year the player chose.</p>
     */
    @Inject(method = "mouseReleased", at = @At("TAIL"))
    private void mcaage$applySliderOnRelease(MouseButtonEvent event,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (this.mcaage$sliderPressed) {
            this.mcaage$sliderPressed = false;
            GeneSliderWidget slider = EditorAge.slider();
            if (slider != null) {
                this.mcaage$applyAge(EditorAge.yearsAt(((SliderInvoker) slider).mcaage$value()));
            }
        }
        this.mcaage$flush();
    }

    /**
     * MCA's "done" button copies its breeding-age field into the save patch. Write the exact year
     * into that field first, or the patch carries the age the editor opened with and the server
     * puts the old age straight back.
     */
    @Inject(method = "syncVillagerData", at = @At("HEAD"))
    private void mcaage$writeBreedingAgeBeforeSave(CallbackInfo ci) {
        if (this.mcaage$touched && this.mcaage$wantedYears != null) {
            this.villagerBreedingAge = mcaage$nativeAge(this.mcaage$wantedYears);
        }
    }

    /** MCA's "done" button re-reads the villager data; re-assert ours after it. */
    @Inject(method = "syncVillagerData", at = @At("TAIL"))
    private void mcaage$flushAfterSave(CallbackInfo ci) {
        this.mcaage$flush();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mcaage$flushAfterIdle(CallbackInfo ci) {
        this.mcaage$flushLifespan();
        if (!this.mcaage$touched || this.mcaage$wantedYears == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if ((this.mcaage$sentYears == null
                || this.mcaage$sentYears.intValue() != this.mcaage$wantedYears.intValue())
                && now - this.mcaage$lastChangeMs > 150) {
            this.mcaage$flush();
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void mcaage$flushOnClose(CallbackInfo ci) {
        this.mcaage$flush();
        EditorAge.unbind();
    }

    @Unique
    private void mcaage$flushLifespan() {
        Integer value = this.mcaage$wantedLifespan;
        if (!this.mcaage$lifespanTouched || value == null) {
            return;
        }
        if (this.mcaage$sentLifespan == null || this.mcaage$sentLifespan.intValue() != value) {
            this.mcaage$lifespanAttempts = 0;
        }
        if (this.mcaage$sentLifespan != null && this.mcaage$sentLifespan.intValue() == value
                && (System.currentTimeMillis() - this.mcaage$sentLifespanAtMs < 1200L
                        || this.mcaage$liveLifespan() == value)) {
            return;
        }
        if (this.mcaage$lifespanAttempts >= MAX_EDIT_ATTEMPTS) {
            return;
        }

        UUID target = this.villagerUUID;
        if (target == null && this.villager != null) {
            target = this.villager.getUUID();
        }
        if (target == null || !ClientPlayNetworking.canSend(SetLifespanPayload.TYPE)) {
            return;
        }

        this.mcaage$sentLifespan = value;
        this.mcaage$sentLifespanAtMs = System.currentTimeMillis();
        this.mcaage$lifespanAttempts++;
        ClientPlayNetworking.send(new SetLifespanPayload(target, value));
    }

    @Unique
    private void mcaage$flush() {
        this.mcaage$flushLifespan();
        Integer years = this.mcaage$wantedYears;
        if (!this.mcaage$touched || years == null) {
            return;
        }
        // The synced age is the single source of truth: once the server echoes the year back the
        // edit has landed and there is nothing to send. Until then a repeat is only suppressed for
        // a moment, so a dropped or rejected packet cannot leave the editor showing a value the
        // world does not have.
        if (this.mcaage$liveYears() == years) {
            return;
        }
        if (this.mcaage$sentYears == null || this.mcaage$sentYears.intValue() != years) {
            this.mcaage$ageAttempts = 0;
        }
        if (this.mcaage$sentYears != null && this.mcaage$sentYears.intValue() == years
                && System.currentTimeMillis() - this.mcaage$sentAtMs < 1500L) {
            return;
        }
        if (this.mcaage$ageAttempts >= MAX_EDIT_ATTEMPTS) {
            return;
        }

        UUID target = this.villagerUUID;
        if (target == null && this.villager != null) {
            target = this.villager.getUUID();
        }
        if (target == null) {
            return;
        }
        if (!ClientPlayNetworking.canSend(SetAgePayload.TYPE)) {
            return;
        }

        this.mcaage$sentYears = years;
        this.mcaage$sentAtMs = System.currentTimeMillis();
        this.mcaage$ageAttempts++;
        ClientPlayNetworking.send(new SetAgePayload(target, years));
    }
}
