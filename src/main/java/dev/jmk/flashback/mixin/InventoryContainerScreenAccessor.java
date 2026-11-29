package dev.jmk.flashback.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface InventoryContainerScreenAccessor {
    @Accessor("leftPos")
    int jmk$leftPos();

    @Accessor("topPos")
    int jmk$topPos();
}
