package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.record.ReplayExporter;
import dev.jmk.flashback.inventory.InventoryTrack;
import dev.jmk.flashback.playback.TimelineBookmarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.nio.file.Path;
import java.util.zip.ZipOutputStream;

@Mixin(value = ReplayExporter.class, remap = false)
public abstract class InventoryExporterMixin {
    @WrapOperation(method = "export", at = @At(value = "INVOKE", target = "Ljava/util/zip/ZipOutputStream;close()V"))
    private static void jmk$appendReplayTracks(ZipOutputStream zip, Operation<Void> original,
                                            @Local(argsOnly = true, ordinal = 0) Path recordFolder) throws IOException {
        try {
            InventoryTrack.appendToArchive(recordFolder, zip);
            TimelineBookmarks.appendToArchive(recordFolder, zip);
        } finally {
            original.call(zip);
        }
    }
}
