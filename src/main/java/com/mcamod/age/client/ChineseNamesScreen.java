package com.mcamod.age.client;

import com.mcamod.age.ElderConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Mod Menu page for the three-state Chinese-name mode. */
public final class ChineseNamesScreen extends Screen {
    private final Screen parent;
    private String pendingMode;
    private Button modeButton;
    private String status = "";

    public ChineseNamesScreen(Screen parent) {
        super(Component.translatable("mcaage.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.pendingMode = normalize(ElderConfig.chineseNamesMode);
        int center = this.width / 2;
        int y = this.height / 2 - 24;

        this.modeButton = Button.builder(modeLabel(), button -> this.cycle())
                .bounds(center - 120, y, 240, 20)
                .build();
        this.addRenderableWidget(this.modeButton);

        this.addRenderableWidget(Button.builder(Component.translatable("mcaage.config.save"),
                        button -> this.save())
                .bounds(center - 100, y + 34, 95, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("mcaage.config.cancel"),
                        button -> this.close())
                .bounds(center + 5, y + 34, 95, 20).build());
    }

    private void cycle() {
        this.pendingMode = switch (this.pendingMode) {
            case "auto" -> "chinese";
            case "chinese" -> "english";
            default -> "auto";
        };
        this.modeButton.setMessage(modeLabel());
        this.status = "";
    }

    private Component modeLabel() {
        return Component.translatable("mcaage.config." + this.pendingMode);
    }

    private void save() {
        if (ElderConfig.saveChineseNamesMode(this.pendingMode)) {
            this.close();
        } else {
            this.status = Component.translatable("mcaage.config.saveFailed").getString();
        }
    }

    private void close() {
        this.minecraft.setScreenAndShow(this.parent);
    }

    private static String normalize(String mode) {
        return "chinese".equals(mode) || "english".equals(mode) ? mode : "auto";
    }

    @Override
    public void onClose() {
        // Closing without Save deliberately keeps the stored mode.
        this.close();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                   float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 32, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.translatable("mcaage.config.desc"),
                this.width / 2, 48, 0xFFA0A0A0);
        graphics.centeredText(this.font, Component.translatable("mcaage.config.nameLanguage"),
                this.width / 2, this.height / 2 - 40, 0xFFFFFFFF);
        graphics.centeredText(this.font,
                Component.translatable("mcaage.config.current",
                        Component.translatable("mcaage.config." + this.pendingMode)),
                this.width / 2, this.height / 2 + 68, 0xFFD0D0D0);
        if (!this.status.isEmpty()) {
            graphics.centeredText(this.font, Component.literal(this.status),
                    this.width / 2, this.height / 2 + 84, 0xFFFF8080);
        }
    }
}
