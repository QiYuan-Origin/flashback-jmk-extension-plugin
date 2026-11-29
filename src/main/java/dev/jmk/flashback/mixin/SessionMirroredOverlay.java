package dev.jmk.flashback.mixin;

import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class SessionMirroredOverlay {
    @Inject(method = "setOverlayMessage", at = @At("TAIL"))
    private void jmk$mirrorOverlay(Component message, boolean animated, CallbackInfo ci) {
        Gui mirror = ReplaySession.mirroredGui();
        if (mirror != null && mirror != (Object) this) {
            mirror.setOverlayMessage(message, animated);
        }
    }
}
