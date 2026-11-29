package dev.jmk.flashback.mixin;

import com.moulberry.flashback.Flashback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.file.Path;
import java.util.List;

@Mixin(value = Flashback.class, remap = false)
public interface RecordingFlashbackAccessor {
    @Accessor("pendingReplaySave")
    static List<Path> jmk$pendingReplays() {
        throw new AssertionError();
    }
}
