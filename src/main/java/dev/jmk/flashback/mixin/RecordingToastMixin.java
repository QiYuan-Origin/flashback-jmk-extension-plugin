package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.recording.RecordingGate;
import dev.jmk.flashback.recording.RecordingNotice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ToastManager.class)
abstract class RecordingToastMixin {
    @WrapMethod(method = "render")
    private void jmk$drawRecordingNotice(GuiGraphics graphics, Operation<Void> original) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.getOverlay() != null || Flashback.isInReplay()
                || (client.screen != null && !(client.screen instanceof PauseScreen pause && pause.showsPauseMenu()))
                || RecordingGate.pending(RecordingFlashbackAccessor.jmk$pendingReplays()) == null) {
            original.call(graphics);
            return;
        }

        long age = RecordingGate.noticeAge();
        RecordingNotice.Bounds bounds = RecordingNotice.bounds(graphics.guiWidth(), graphics.guiHeight(), age);
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            // Reserve the right-hand strip for the translucent notice while it is present.
            pose.translate(0, bounds.y() + bounds.height() + 3);
            original.call(graphics);
        } finally {
            pose.popMatrix();
        }
        graphics.nextStratum();
        RecordingNotice.render(graphics, age);
    }
}
