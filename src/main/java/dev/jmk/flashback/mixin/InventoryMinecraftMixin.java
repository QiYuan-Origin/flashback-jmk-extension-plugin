package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.jmk.flashback.inventory.InventoryPlayback;
import dev.jmk.flashback.inventory.InventoryRecording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class InventoryMinecraftMixin {
    @WrapOperation(method = "handleKeybinds", at = @At(value = "NEW",
        target = "(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;"))
    private InventoryScreen jmk$openRecordedInventory(Player player, Operation<InventoryScreen> original) {
        InventoryScreen inspection = player instanceof LocalPlayer localPlayer
            ? InventoryPlayback.createInspection(localPlayer) : null;
        return inspection == null ? original.call(player) : inspection;
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void jmk$interceptReplayOverlay(Screen screen, CallbackInfo ci) {
        if (InventoryPlayback.captureNativeScreen(screen)) {
            ci.cancel();
        }
    }

    @Inject(method = "setScreen", at = @At("RETURN"))
    private void jmk$recordScreenTransition(Screen screen, CallbackInfo ci) {
        var recording = InventoryRecording.current();
        if (recording != null) {
            recording.screenChanged(Minecraft.getInstance().screen);
        }
    }
}
