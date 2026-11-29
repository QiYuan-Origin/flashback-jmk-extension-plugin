package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryRecording;
import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantScreen.class)
public abstract class InventoryMerchantScreenMixin implements InventoryScreenState {
    @Shadow private int shopItem;
    @Shadow int scrollOff;

    @Inject(method = "postButtonClick", at = @At("HEAD"))
    private void jmk$beforeTradeSelection(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        var recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen == (Object) this) {
            recording.beforeClick(client.screen, -1, null, client.player.getInventory());
        }
    }

    @Inject(method = "postButtonClick", at = @At("RETURN"))
    private void jmk$afterTradeSelection(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        var recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen == (Object) this) {
            recording.afterClick(client.screen, client.player.getInventory());
        }
    }

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        data.putInt("shopItem", this.shopItem);
        data.putInt("scrollOff", this.scrollOff);
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        MerchantMenu menu = ((MerchantScreen) (Object) this).getMenu();
        int size = menu.getOffers().size();
        this.shopItem = Math.clamp(data.getIntOr("shopItem", 0), 0, Math.max(0, size - 1));
        this.scrollOff = Math.clamp(data.getIntOr("scrollOff", 0), 0, Math.max(0, size - 7));
        menu.setSelectionHint(this.shopItem);
    }
}
