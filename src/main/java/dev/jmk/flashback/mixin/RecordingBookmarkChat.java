package dev.jmk.flashback.mixin;

import dev.jmk.flashback.recording.RecordingBookmarks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
abstract class RecordingBookmarkChat {
    @Shadow public abstract String normalizeChatMessage(String message);

    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
    private void jmk$readLocalBookmark(String message, boolean addToHistory, CallbackInfo ci) {
        String normalized = this.normalizeChatMessage(message);
        if (!normalized.isEmpty() && RecordingBookmarks.handleChat(Minecraft.getInstance(), normalized)) {
            ci.cancel();
        }
    }
}
