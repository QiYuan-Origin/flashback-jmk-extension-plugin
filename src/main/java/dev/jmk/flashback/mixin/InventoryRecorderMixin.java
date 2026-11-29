package dev.jmk.flashback.mixin;

import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.inventory.InventoryRecording;
import dev.jmk.flashback.inventory.InventoryRecordingAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

@Mixin(value = Recorder.class, remap = false)
public abstract class InventoryRecorderMixin implements InventoryRecordingAccess {
    @Shadow private int writtenTicks;
    @Shadow private boolean closeForWriting;
    @Unique private final InventoryRecording jmk$recording = new InventoryRecording();
    @Unique private int jmk$previousTick;
    @Unique private boolean jmk$recordingTick;

    @Override
    public InventoryRecording jmk$inventoryRecording() {
        return this.jmk$recording;
    }

    @Inject(method = "endTick", at = @At("HEAD"))
    private void jmk$captureInitialInventory(boolean close, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        this.jmk$previousTick = this.writtenTicks;
        this.jmk$recordingTick = !this.closeForWriting && client.level != null
            && (client.getOverlay() == null || !client.getOverlay().isPauseScreen())
            && !client.isPaused() && !((Recorder) (Object) this).isPaused()
            && !(client.screen instanceof LevelLoadingScreen);
        if (this.jmk$recordingTick && this.writtenTicks == 0) {
            this.jmk$recording.capture(client, 0);
        }
    }

    @Inject(method = "endTick", at = @At("TAIL"))
    private void jmk$captureInventory(boolean close, CallbackInfo ci) {
        if (this.jmk$recordingTick && this.writtenTicks > this.jmk$previousTick) {
            this.jmk$recording.capture(Minecraft.getInstance(), this.writtenTicks);
        }
    }

    @Inject(method = "finish", at = @At("RETURN"))
    private void jmk$saveInventory(CallbackInfoReturnable<Path> cir) {
        this.jmk$recording.save(cir.getReturnValue());
    }
}
