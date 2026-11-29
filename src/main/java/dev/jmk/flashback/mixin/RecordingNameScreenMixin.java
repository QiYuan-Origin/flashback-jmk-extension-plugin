package dev.jmk.flashback.mixin;

import com.moulberry.flashback.screen.SaveReplayScreen;
import dev.jmk.flashback.recording.RecordingGate;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;

@Mixin(value = SaveReplayScreen.class, remap = false)
abstract class RecordingNameScreenMixin {
    @Shadow private Path recordFolder;
    @Shadow private String replayName;
    @Shadow private Path savePath;
    @Shadow private Screen previousScreen;

    @Inject(method = "lambda$init$2", at = @At("HEAD"), cancellable = true)
    private void jmk$saveNamedReplay(Button button, CallbackInfo ci) {
        if ((Object) this instanceof RecordingGate.NamingScreen screen) {
            ci.cancel();
            RecordingGate.save(screen, this.previousScreen, this.recordFolder, this.savePath, this.replayName);
        }
    }

    @Inject(method = {"lambda$init$3"}, at = @At("HEAD"), cancellable = true)
    private void jmk$protectRecordingWhileSaving(boolean confirmed, CallbackInfo ci) {
        if (confirmed && RecordingGate.isSaving(this.recordFolder)) {
            ci.cancel();
        }
    }
}
