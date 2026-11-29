package dev.jmk.flashback.mixin;

import com.moulberry.flashback.editor.ui.CustomImGuiImplGlfw;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.exporting.AsyncFileDialogs;
import dev.jmk.flashback.inventory.InventoryPlayback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CustomImGuiImplGlfw.class, remap = false)
abstract class PlaybackInventoryKey {
    @Inject(method = "keyCallback", at = @At("HEAD"), cancellable = true)
    private void jmk$openInventoryFromEditor(long window, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (action != GLFW.GLFW_PRESS || window != client.getWindow().handle() || client.player == null
                || client.screen != null || client.getOverlay() != null || !ReplayUI.isActive()
                || AsyncFileDialogs.hasDialog() || ReplayUI.hasAnyPopupOpen || ReplayUI.getIO().getWantTextInput()
                || !client.options.keyInventory.matches(new KeyEvent(key, scanCode, modifiers))) {
            return;
        }
        var inventory = InventoryPlayback.createInspection(client.player);
        if (inventory != null) {
            client.setScreen(inventory);
            ci.cancel();
        }
    }
}
