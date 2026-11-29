package dev.jmk.flashback.mixin;

import com.moulberry.flashback.playback.ReplayServer;
import dev.jmk.flashback.inventory.InventoryReplayAccess;
import dev.jmk.flashback.inventory.InventoryTrack;
import dev.jmk.flashback.playback.TimelineBookmarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.FileSystem;

@Mixin(value = ReplayServer.class, remap = false)
public abstract class InventoryReplayServerMixin implements InventoryReplayAccess {
    @Shadow private FileSystem playbackFileSystem;
    @Unique private InventoryTrack.Playback jmk$track;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void jmk$readInventory(CallbackInfo ci) {
        var root = this.playbackFileSystem.getPath("/");
        this.jmk$track = InventoryTrack.read(root);
        TimelineBookmarks.loadRecorded((ReplayServer) (Object) this, root);
    }

    @Override
    public InventoryTrack.Playback jmk$inventoryTrack() {
        return this.jmk$track;
    }
}
