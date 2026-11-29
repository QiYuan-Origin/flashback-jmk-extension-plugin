package dev.jmk.flashback.mixin;

import dev.jmk.flashback.session.ReplaySession;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class SessionConnection {
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
        at = @At("HEAD"), cancellable = true)
    private void jmk$parkLivePacket(ChannelHandlerContext context, Packet<?> packet, CallbackInfo callback) {
        if (ReplaySession.receive((Connection) (Object) this, packet)) {
            callback.cancel();
        }
    }
}
