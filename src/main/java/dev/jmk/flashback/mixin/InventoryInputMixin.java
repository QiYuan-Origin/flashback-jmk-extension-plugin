package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryRecording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class InventoryInputMixin {
    @Inject(method = "handleInventoryMouseClick", at = @At("HEAD"))
    private void jmk$before(int containerId, int slot, int button, ClickType action, Player player, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null && player == client.player && client.screen instanceof MenuAccess<?>) {
            recording.beforeClick(client.screen, slot, action, player.getInventory());
        }
    }

    @Inject(method = "handleInventoryMouseClick", at = @At("RETURN"))
    private void jmk$after(int containerId, int slot, int button, ClickType action, Player player, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null && player == client.player && client.screen instanceof MenuAccess<?>) {
            recording.afterClick(client.screen, player.getInventory());
        }
    }

    @Inject(method = {"handleInventoryButtonClick", "handlePlaceRecipe"}, at = @At("HEAD"))
    private void jmk$inventoryButton(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen instanceof MenuAccess<?>) {
            recording.registerServerAction(client.screen, client.player.getInventory());
        }
    }
}
