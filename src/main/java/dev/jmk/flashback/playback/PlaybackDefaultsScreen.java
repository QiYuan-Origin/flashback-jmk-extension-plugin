package dev.jmk.flashback.playback;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class PlaybackDefaultsScreen extends Screen {
    private final Screen parent;
    private PlaybackOptions.Options options = PlaybackOptions.defaults();
    private boolean saveFailed;

    public PlaybackDefaultsScreen(Screen parent) {
        super(Component.translatable("flashback_jmk.playback.defaults"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = this.height / 2 - 44;
        this.addRenderableWidget(CycleButton.onOffBuilder(this.options.smoothAttachment())
            .create(x, y, 200, 20, Component.translatable("flashback_jmk.playback.spectator_smoothing"),
                (button, value) -> this.options = this.options.withSmoothAttachment(value)));
        this.addRenderableWidget(CycleButton.onOffBuilder(this.options.syncUi())
            .create(x, y + 24, 200, 20, Component.translatable("flashback_jmk.playback.sync_ui"),
                (button, value) -> this.options = this.options.withSyncUi(value)));
        this.addRenderableWidget(CycleButton.onOffBuilder(this.options.fullscreen())
            .create(x, y + 48, 200, 20, Component.translatable("flashback_jmk.playback.fullscreen"),
                (button, value) -> this.options = this.options.withFullscreen(value)));
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            this.saveFailed = !PlaybackOptions.saveDefaults(this.options);
            if (!this.saveFailed) {
                this.onClose();
            }
        }).bounds(x, y + 82, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        gui.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 68, 0xFFFFFFFF);
        if (this.saveFailed) {
            gui.drawCenteredString(this.font, Component.translatable("flashback_jmk.playback.defaults_failed"),
                this.width / 2, this.height / 2 + 65, 0xFFFF5555);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return this.parent.isPauseScreen();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
