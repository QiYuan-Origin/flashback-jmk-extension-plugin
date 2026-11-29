package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(StonecutterScreen.class)
public abstract class InventoryStonecutterScreenMixin implements InventoryScreenState {
    @Shadow private float scrollOffs;
    @Shadow private int startIndex;
    @Shadow protected abstract void containerChanged();

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        data.putFloat("stonecutterScroll", this.scrollOffs);
        data.putInt("stonecutterStart", this.startIndex);
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        var menu = ((StonecutterScreen) (Object) this).getMenu();
        this.containerChanged();
        this.scrollOffs = Math.clamp(data.getFloatOr("stonecutterScroll", 0), 0, 1);
        this.startIndex = Math.clamp(data.getIntOr("stonecutterStart", 0), 0, menu.getNumberOfVisibleRecipes());
    }
}
