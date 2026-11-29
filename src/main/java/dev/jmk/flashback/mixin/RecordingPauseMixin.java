package dev.jmk.flashback.mixin;

import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.recording.RecordingGate;
import dev.jmk.flashback.recording.RecordingNoticeWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;

@Mixin(value = PauseScreen.class, priority = 900)
abstract class RecordingPauseMixin extends Screen {
    protected RecordingPauseMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void jmk$pendingReplayControls(CallbackInfo ci) {
        PauseScreen pause = (PauseScreen) (Object) this;
        if (!pause.showsPauseMenu()) {
            return;
        }
        Path pending = RecordingGate.pending(RecordingFlashbackAccessor.jmk$pendingReplays());
        if (pending != null || Flashback.isInReplay()) {
            children().stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(widget -> widget.getMessage().getContents() instanceof TranslatableContents text
                    && text.getKey().equals("flashback.recording_controls.start"))
                .toList().forEach(this::removeWidget);
        }
        if (pending != null && !Flashback.isInReplay()) {
            addRenderableWidget(new RecordingNoticeWidget(pause, pending));
        }
    }
}
