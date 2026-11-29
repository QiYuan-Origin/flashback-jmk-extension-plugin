package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.editor.ui.ReplayUI;
import dev.jmk.flashback.playback.PlaybackOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ReplayUI.class, remap = false)
abstract class PlaybackReplayUi {
    @Inject(method = "isActiveInternal", at = @At("HEAD"), cancellable = true)
    private static void jmk$hideReplayInterface(CallbackInfoReturnable<Boolean> cir) {
        if (PlaybackOptions.isFullscreen()) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "drawOverlayInternal", at = @At(value = "INVOKE",
        target = "Lcom/moulberry/flashback/editor/ui/ReplayUI;transitionActiveState(Z)V"))
    private static void jmk$releaseEditorInputOnEntry(boolean active, Operation<Void> original) {
        // The fullscreen checkbox can change during this frame, after the initial activity check.
        original.call(active && !PlaybackOptions.isFullscreen());
    }
}
