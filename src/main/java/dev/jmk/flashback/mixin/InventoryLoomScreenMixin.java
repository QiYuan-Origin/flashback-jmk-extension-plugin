package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LoomScreen.class)
public abstract class InventoryLoomScreenMixin implements InventoryScreenState {
    @Shadow private float scrollOffs;
    @Shadow private int startRow;

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        data.putFloat("loomScroll", this.scrollOffs);
        data.putInt("loomRow", this.startRow);
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        this.scrollOffs = Math.clamp(data.getFloatOr("loomScroll", 0), 0, 1);
        this.startRow = Math.clamp(data.getIntOr("loomRow", 0), 0, 128);
    }
}
