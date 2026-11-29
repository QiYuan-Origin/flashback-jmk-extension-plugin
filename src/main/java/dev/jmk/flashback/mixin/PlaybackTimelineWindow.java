package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.editor.ui.windows.TimelineWindow;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.record.FlashbackMeta;
import dev.jmk.flashback.playback.TimelineBookmarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TimelineWindow.class, remap = false)
abstract class PlaybackTimelineWindow {
    @Shadow private static float x;
    @Shadow private static float y;
    @Shadow private static float width;
    @Shadow private static int middleX;
    @Shadow private static int middleY;
    @Shadow private static float mouseX;
    @Shadow private static float availableTicks;
    @Shadow private static int minTicks;

    @Shadow
    private static int timelineXToReplayTick(float x) {
        throw new AssertionError();
    }

    @Shadow
    private static int replayTickToTimelineX(int tick) {
        throw new AssertionError();
    }

    @Inject(method = "renderInner", at = @At(value = "INVOKE", target = "Lcom/moulberry/flashback/editor/ui/windows/TimelineWindow;renderSeparators(IFIFIFLimgui/moulberry90/ImDrawList;FIIIIZII)V", shift = At.Shift.AFTER))
    private static void jmk$bookmarks(ReplayServer replay, FlashbackMeta meta, CallbackInfo ci) {
        TimelineBookmarks.render(replay, x, y, x + middleX, x + width, y + middleY, availableTicks, minTicks,
            timelineXToReplayTick(mouseX - x), tick -> replayTickToTimelineX(tick));
    }

    @WrapOperation(method = "renderInner", at = @At(value = "INVOKE", target = "Limgui/moulberry90/ImGui;isMouseClicked(I)Z"))
    private static boolean jmk$preserveBookmarkClick(int button, Operation<Boolean> original) {
        return !TimelineBookmarks.handledClick() && original.call(button);
    }
}
