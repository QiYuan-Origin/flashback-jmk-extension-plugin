package dev.jmk.flashback.inventory;

import net.minecraft.nbt.CompoundTag;

public interface InventoryScreenState {
    void jmk$saveScreenState(CompoundTag tag);

    void jmk$loadScreenState(CompoundTag tag);
}
