package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.context.CommandContext;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.FlashbackSystemToasts;
import com.moulberry.flashback.configuration.FlashbackConfigV1;
import dev.jmk.flashback.recording.RecordingGate;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.List;

@Mixin(value = Flashback.class, remap = false)
abstract class RecordingFlashbackMixin {
    @Shadow @Final private static List<Path> pendingReplaySave;
    @Shadow @Final private static List<Path> pendingReplayRecovery;

    @Inject(method = "onInitializeClient", at = @At("TAIL"))
    private void jmk$restoreCompletedPendingReplays(CallbackInfo ci) {
        RecordingGate.restoreFinished(pendingReplayRecovery, pendingReplaySave);
    }

    @WrapOperation(method = "openNewScreen", at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z"))
    private static boolean jmk$deferNaming(List<?> list, Operation<Boolean> original) {
        if (list == pendingReplaySave) {
            RecordingGate.pending(pendingReplaySave);
            return true;
        }
        return original.call(list);
    }

    @Inject(method = "startRecordingReplay()V", at = @At("HEAD"), cancellable = true)
    private static void jmk$blockInvalidRecording(CallbackInfo ci) {
        if (!RecordingGate.canStart(pendingReplaySave, true)) {
            ci.cancel();
        }
    }

    @Inject(method = "startRecordingReplay(Lcom/mojang/brigadier/context/CommandContext;)I", at = @At("HEAD"), cancellable = true)
    private void jmk$blockCommand(CommandContext<FabricClientCommandSource> command, CallbackInfoReturnable<Integer> cir) {
        if (!RecordingGate.canStart(pendingReplaySave, true)) {
            cir.setReturnValue(0);
        }
    }

    @WrapOperation(method = "finishRecordingReplay()V", at = @At(value = "FIELD",
        target = "Lcom/moulberry/flashback/configuration/FlashbackConfigV1$SubcategoryRecordingControls;quicksave:Z"))
    private static boolean jmk$requireName(FlashbackConfigV1.SubcategoryRecordingControls controls, Operation<Boolean> original) {
        return false;
    }

    @WrapOperation(method = "finishRecordingReplay()V", at = @At(value = "FIELD",
        target = "Lcom/moulberry/flashback/configuration/FlashbackConfigV1$SubcategoryRecordingControls;showRecordingToasts:Z"))
    private static boolean jmk$useNamingNotice(FlashbackConfigV1.SubcategoryRecordingControls controls, Operation<Boolean> original) {
        return false;
    }

    @Inject(method = "finishRecordingReplay()V", at = @At("RETURN"))
    private static void jmk$rememberFinishedReplay(CallbackInfo ci) {
        if (!pendingReplaySave.isEmpty()) {
            RecordingGate.rememberFinished(pendingReplaySave.getLast());
            SystemToast.forceHide(Minecraft.getInstance().getToastManager(), FlashbackSystemToasts.RECORDING_TOAST);
        }
    }
}
