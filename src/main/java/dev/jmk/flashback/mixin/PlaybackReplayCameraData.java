package dev.jmk.flashback.mixin;

import com.moulberry.flashback.playback.ReplayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ReplayServer.class, remap = false)
public interface PlaybackReplayCameraData {
    @Accessor("currentTick")
    int jmk$getCurrentTick();
}
