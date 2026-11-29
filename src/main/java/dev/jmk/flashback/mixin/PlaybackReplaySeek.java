package dev.jmk.flashback.mixin;

import com.moulberry.flashback.io.ReplayReader;
import com.moulberry.flashback.playback.ReplayServer;
import dev.jmk.flashback.playback.RecordedCamera;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ReplayServer.class, remap = false)
abstract class PlaybackReplaySeek implements RecordedCamera.PlaybackClock {
    @Shadow private int lastReplayTick;
    @Shadow private long lastTickTimeNanos;
    @Unique private volatile RecordedCamera.Clock jmk$clock;

    @Override
    public RecordedCamera.Clock jmk$cameraClock() {
        return this.jmk$clock;
    }

    @Inject(method = "tickServer", at = @At(value = "FIELD",
        target = "Lcom/moulberry/flashback/playback/ReplayServer;lastTickTimeNanos:J",
        opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void jmk$publishClock(java.util.function.BooleanSupplier hasTime, CallbackInfo ci) {
        ReplayServer replay = (ReplayServer) (Object) this;
        // Publish the tick and its time together to the render thread.
        this.jmk$clock = new RecordedCamera.Clock(this.lastReplayTick, this.lastTickTimeNanos,
            replay.tickRateManager().nanosecondsPerTick());
    }

    @Inject(method = "playSnapshot", at = @At("HEAD"))
    private void jmk$clearCameraSamplesOnSnapshot(ReplayReader reader, CallbackInfo ci) {
        RecordedCamera.clearPlayback((ReplayServer) (Object) this);
    }
}
