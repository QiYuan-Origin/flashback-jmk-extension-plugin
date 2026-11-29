package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryPlayback;
import dev.jmk.flashback.inventory.InventoryRecording;
import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilScreen.class)
public abstract class InventoryAnvilScreenMixin implements InventoryScreenState {
    @Shadow private EditBox name;

    @Inject(method = "onNameChanged", at = @At("HEAD"), cancellable = true)
    private void jmk$rename(String text, CallbackInfo ci) {
        if (InventoryPlayback.isSynthetic()) {
            ci.cancel();
        }
    }

    @Inject(method = "onNameChanged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/inventory/AnvilMenu;setItemName(Ljava/lang/String;)Z"))
    private void jmk$beforeRename(String text, CallbackInfo ci) {
        var recording = InventoryRecording.current();
        var client = Minecraft.getInstance();
        if (recording != null && client.player != null && client.screen == (Object) this) {
            recording.registerServerAction(client.screen, client.player.getInventory());
        }
    }

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        if (this.name != null) {
            data.putString("anvilName", this.name.getValue());
        }
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        String value = data.getStringOr("anvilName", "");
        if (this.name != null && !this.name.getValue().equals(value)) {
            this.name.setValue(value);
        }
    }
}
