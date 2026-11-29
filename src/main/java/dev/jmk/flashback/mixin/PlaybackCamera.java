package dev.jmk.flashback.mixin;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.playback.RecordedCamera;
import dev.jmk.flashback.playback.RecordedCameraAction;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class PlaybackCamera {
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("RETURN"))
    private void jmk$recordOrReplayFirstPersonCamera(Level level, Entity entity, boolean detached, boolean mirrored,
                                                   float partialTick, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        Camera camera = (Camera) (Object) this;
        if (client.gameRenderer.getMainCamera() != camera) {
            return;
        }
        if (detached) {
            RecordedCamera.resetCapture();
            return;
        }

        ReplayServer replay = Flashback.getReplayServer();
        if (replay != null) {
            if (RecordedCamera.useRecordedAttachment(entity)) {
                RecordedCameraAction.Sample pose = RecordedCamera.sample(replay, entity, level);
                if (pose != null) {
                    this.setRotation(pose.yaw(), pose.pitch());
                    this.setPosition(pose.x(), pose.y(), pose.z());
                }
            }
            return;
        }

        Recorder recorder = Flashback.RECORDER;
        if (recorder != null && !recorder.isPaused() && !client.isPaused() && entity instanceof LocalPlayer player
                && player == client.player && client.options.getCameraType().isFirstPerson()) {
            RecordedCamera.capture(recorder, player, level, camera, partialTick);
        } else {
            RecordedCamera.resetCapture();
        }
    }
}
