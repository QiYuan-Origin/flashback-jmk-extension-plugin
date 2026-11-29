package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryPlayback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class InventoryRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void jmk$updateInventory(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        InventoryPlayback.applyBeforeRender(Minecraft.getInstance());
    }
}
