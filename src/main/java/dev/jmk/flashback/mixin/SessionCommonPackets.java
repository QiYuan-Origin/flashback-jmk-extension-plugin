package dev.jmk.flashback.mixin;

import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientCommonPacketListenerImpl.class, priority = 1500)
public abstract class SessionCommonPackets {
    @Inject(method = "handleResourcePackPush", at = @At("HEAD"), cancellable = true)
    private void jmk$preserveLivePacksOnPush(ClientboundResourcePackPushPacket packet, CallbackInfo callback) {
        if (ReplaySession.skipReplayPackChanges()) {
            callback.cancel();
        }
    }

    @Inject(method = "handleResourcePackPop", at = @At("HEAD"), cancellable = true)
    private void jmk$preserveLivePacksOnPop(ClientboundResourcePackPopPacket packet, CallbackInfo callback) {
        if (ReplaySession.skipReplayPackChanges()) {
            callback.cancel();
        }
    }
}
