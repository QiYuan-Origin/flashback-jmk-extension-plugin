package dev.jmk.flashback.mixin;

import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.playback.TimelineBookmarks;
import dev.jmk.flashback.playback.TimelineBookmarks.Bookmark;
import dev.jmk.flashback.recording.RecordingBookmarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

@Mixin(value = Recorder.class, remap = false)
abstract class RecordingBookmarkRecorder implements RecordingBookmarks.Access {
    @Shadow private int writtenTicks;
    @Unique private final Map<Integer, Bookmark> jmk$bookmarks = new TreeMap<>();

    @Override
    public int jmk$bookmarkTick() {
        return this.writtenTicks;
    }

    @Override
    public void jmk$addBookmark(int tick, Bookmark bookmark) {
        this.jmk$bookmarks.put(tick, bookmark);
    }

    @Inject(method = "finish", at = @At("RETURN"))
    private void jmk$saveBookmarks(CallbackInfoReturnable<Path> cir) {
        TimelineBookmarks.saveRecorded(cir.getReturnValue(), this.jmk$bookmarks);
    }
}
