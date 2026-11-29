package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(IntegratedServer.class)
public abstract class SessionIntegratedServer {
    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isPaused()Z"))
    private boolean jmk$pauseParkedWorld(Minecraft client, Operation<Boolean> original) {
        IntegratedServer server = (IntegratedServer) (Object) this;
        return ReplaySession.isParked(server) ? !server.isPublished() : original.call(client);
    }
}
