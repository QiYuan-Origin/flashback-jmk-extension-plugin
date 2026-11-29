package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryPlayback;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(InventoryScreen.class)
abstract class PlaybackInventoryModel {
    @ModifyArg(method = "renderBg", index = 9, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private LivingEntity jmk$renderAttachedPlayer(LivingEntity vanillaModel) {
        return InventoryPlayback.inventoryModel((InventoryScreen) (Object) this, vanillaModel);
    }
}
