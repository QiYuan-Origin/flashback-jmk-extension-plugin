package dev.jmk.flashback.mixin;

import dev.jmk.flashback.playback.PlaybackOptions;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class PlaybackKeyboard {
    @Unique
    private boolean jmk$swallowF1Release;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void jmk$exitFullscreenWithF1(long window, int action, KeyEvent keyEvent, CallbackInfo ci) {
        if (keyEvent.key() != GLFW.GLFW_KEY_F1) {
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            this.jmk$swallowF1Release = PlaybackOptions.isFullscreen();
            if (this.jmk$swallowF1Release) {
                PlaybackOptions.stopFullscreen();
            }
        }
        if (this.jmk$swallowF1Release) {
            ci.cancel();
            if (action == GLFW.GLFW_RELEASE) {
                this.jmk$swallowF1Release = false;
            }
        }
    }
}
