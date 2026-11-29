package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryRecording;
import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class InventoryCreativeScreenMixin implements InventoryScreenState {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private EditBox searchBox;
    @Shadow private float scrollOffs;
    @Shadow protected abstract void selectTab(CreativeModeTab tab);
    @Shadow protected abstract void refreshSearchResults();

    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void jmk$beforeCreativeClick(Slot slot, int slotId, int button, ClickType action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        var recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen == (Object) this) {
            recording.beforeClick(client.screen, slotId, action, client.player.getInventory());
        }
    }

    @Inject(method = "slotClicked", at = @At("RETURN"))
    private void jmk$afterCreativeClick(Slot slot, int slotId, int button, ClickType action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        var recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen == (Object) this) {
            recording.afterClick(client.screen, client.player.getInventory());
        }
    }

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        Identifier tab = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(selectedTab);
        if (tab != null) {
            data.putString("creativeTab", tab.toString());
        }
        data.putFloat("creativeScroll", this.scrollOffs);
        if (this.searchBox != null) {
            data.putString("creativeSearch", this.searchBox.getValue());
        }
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        Identifier id = Identifier.tryParse(data.getStringOr("creativeTab", ""));
        CreativeModeTab tab = id == null ? null : BuiltInRegistries.CREATIVE_MODE_TAB.getValue(id);
        if (tab != null && tab != selectedTab) {
            this.selectTab(tab);
        }
        this.scrollOffs = Math.clamp(data.getFloatOr("creativeScroll", 0), 0, 1);
        String search = data.getStringOr("creativeSearch", "");
        if (this.searchBox != null && !this.searchBox.getValue().equals(search)) {
            this.searchBox.setValue(search);
            if (tab != null && tab.getType() == CreativeModeTab.Type.SEARCH) {
                this.refreshSearchResults();
            }
        }
    }
}
