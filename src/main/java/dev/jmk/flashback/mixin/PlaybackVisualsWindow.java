package dev.jmk.flashback.mixin;

import com.moulberry.flashback.editor.ui.windows.VisualsWindow;
import dev.jmk.flashback.playback.PlaybackOptions;
import imgui.moulberry90.ImGui;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VisualsWindow.class, remap = false)
abstract class PlaybackVisualsWindow {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/moulberry/flashback/editor/ui/ImGuiHelper;separatorWithText(Ljava/lang/String;)V", ordinal = 1))
    private static void jmk$visualsOptions(CallbackInfo ci) {
        boolean smooth = PlaybackOptions.isSmoothAttachment();
        if (ImGui.checkbox(I18n.get("flashback_jmk.playback.spectator_smoothing"), smooth)) {
            PlaybackOptions.setSmoothAttachment(!smooth);
        }
        boolean syncUi = PlaybackOptions.isUiSyncEnabled();
        if (ImGui.checkbox(I18n.get("flashback_jmk.playback.sync_ui"), syncUi)) {
            PlaybackOptions.setUiSyncEnabled(!syncUi);
        }
        if (ImGui.checkbox(I18n.get("flashback_jmk.playback.fullscreen"), PlaybackOptions.isFullscreen())) {
            PlaybackOptions.startFullscreen();
        }
    }
}
