package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.playback.PlaybackOptions;
import dev.jmk.flashback.session.ReplaySession;
import org.spongepowered.asm.mixin.Mixin;

import java.nio.file.Path;

@Mixin(value = Flashback.class, remap = false)
public abstract class SessionOpenFlashback {
    @WrapMethod(method = "openReplayWorld")
    private static void jmk$openWithLiveWorldParked(Path path, Operation<Void> original) {
        var previous = Flashback.getReplayServer();
        ReplaySession.open(() -> original.call(path));
        var replay = Flashback.getReplayServer();
        if (replay != null && replay != previous) {
            PlaybackOptions.opened(replay);
        }
    }
}
