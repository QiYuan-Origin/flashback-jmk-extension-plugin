package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryPlayback;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class InventorySuppressSendMixin {
    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void jmk$ignoreOverlayPackets(Packet<?> packet, CallbackInfo ci) {
        if (InventoryPlayback.isSynthetic() && net.minecraft.client.Minecraft.getInstance().isSameThread()) {
            ci.cancel();
        }
    }
}
