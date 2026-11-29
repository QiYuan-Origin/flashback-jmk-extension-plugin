package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryPlayback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class InventoryGuiMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void jmk$renderInventory(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        InventoryPlayback.render(Minecraft.getInstance(), graphics, delta.getGameTimeDeltaPartialTick(false));
    }
}
