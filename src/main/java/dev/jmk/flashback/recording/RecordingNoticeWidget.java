package dev.jmk.flashback.recording;

import dev.jmk.flashback.mixin.RecordingFlashbackAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;

public final class RecordingNoticeWidget extends AbstractWidget {
    private final PauseScreen pause;
    private final Path pending;

    public RecordingNoticeWidget(PauseScreen pause, Path pending) {
        super(0, 0, 0, 0, Component.translatable(RecordingGate.KEY + "notice"));
        this.pause = pause;
        this.pending = pending;
        updateBounds();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        updateBounds();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        updateBounds();
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        RecordingGate.openNaming(pause, pending);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    private void updateBounds() {
        boolean shown = pending.equals(RecordingGate.pending(RecordingFlashbackAccessor.jmk$pendingReplays()));
        RecordingNotice.Bounds bounds = RecordingNotice.bounds(pause.width, pause.height, RecordingGate.noticeAge());
        setRectangle(bounds.width(), bounds.height(), bounds.x(), bounds.y());
        active = shown && bounds.width() > 0;
    }
}
