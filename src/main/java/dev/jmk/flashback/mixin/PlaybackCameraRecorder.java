package dev.jmk.flashback.mixin;

import com.moulberry.flashback.io.AsyncReplaySaver;
import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.playback.RecordedCamera;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Recorder.class, remap = false)
abstract class PlaybackCameraRecorder {
    @Shadow @Final private AsyncReplaySaver asyncReplaySaver;

    @Inject(method = "endTick", at = @At(value = "INVOKE", target = "Lcom/moulberry/flashback/record/Recorder;writeLocalData()V", shift = At.Shift.AFTER))
    private void jmk$writeRecordedCamera(boolean close, CallbackInfo ci) {
        RecordedCamera.flush((Recorder) (Object) this, this.asyncReplaySaver);
    }

    @Inject(method = "endTick", at = @At("RETURN"))
    private void jmk$clearRecordedCameraSamples(boolean close, CallbackInfo ci) {
        RecordedCamera.resetCapture();
    }
}
