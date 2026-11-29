package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.record.ReplayExporter;
import dev.jmk.flashback.recording.RecordingGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.File;
import java.io.IOException;

@Mixin(value = ReplayExporter.class, remap = false)
abstract class RecordingExportMixin {
    @WrapOperation(method = "export", at = @At(value = "INVOKE",
        target = "Lorg/apache/commons/io/FileUtils;deleteDirectory(Ljava/io/File;)V"))
    private static void jmk$keepSourceUntilCommit(File directory, Operation<Void> original) throws IOException {
        if (!RecordingGate.keepsSource(directory.toPath())) {
            original.call(directory);
        }
    }
}
