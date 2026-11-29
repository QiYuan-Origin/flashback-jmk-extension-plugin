package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(EnchantmentScreen.class)
public abstract class InventoryEnchantScreenMixin implements InventoryScreenState {
    @Shadow public float flip;
    @Shadow public float oFlip;
    @Shadow public float open;
    @Shadow public float oOpen;

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        data.putFloat("enchantFlip", this.flip);
        data.putFloat("enchantPreviousFlip", this.oFlip);
        data.putFloat("enchantOpen", this.open);
        data.putFloat("enchantPreviousOpen", this.oOpen);
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        this.flip = data.getFloatOr("enchantFlip", 0);
        this.oFlip = data.getFloatOr("enchantPreviousFlip", this.flip);
        this.open = data.getFloatOr("enchantOpen", 0);
        this.oOpen = data.getFloatOr("enchantPreviousOpen", this.open);
    }
}
