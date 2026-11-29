package dev.jmk.flashback.mixin;

import com.moulberry.flashback.Flashback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class PlaybackHands {
    @Shadow @Final private ItemInHandRenderer itemInHandRenderer;

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void jmk$syncSelectedHand(CallbackInfo ci) {
        AbstractClientPlayer camera = Flashback.getSpectatingPlayer();
        if (camera == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }

        // The hotbar reads this inventory too. A cached item from an earlier equip animation
        // must not appear after a slot change, a replay seek, or a camera switch.
        PlaybackHandRendererAccess hands = (PlaybackHandRendererAccess) this.itemInHandRenderer;
        hands.jmk$setMainHandItem(camera.getInventory().getSelectedItem());
        hands.jmk$setOffHandItem(camera.getOffhandItem());
    }
}
