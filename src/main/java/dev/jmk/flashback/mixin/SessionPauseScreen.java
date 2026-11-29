package dev.jmk.flashback.mixin;

import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.recording.RecordingBookmarks;
import dev.jmk.flashback.session.LiveReplayList;
import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class SessionPauseScreen extends Screen {
    @Shadow private Button disconnectButton;

    protected SessionPauseScreen(Component title) {
        super(title);
    }

    @Inject(method = "createPauseMenu", at = @At("TAIL"))
    private void jmk$addReplayList(CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (ReplaySession.hasParkedWorld()) {
            this.disconnectButton.setMessage(Component.translatable("flashback_jmk.session.return"));
            return;
        }
        if (Flashback.isInReplay() || client.level == null || client.getConnection() == null) {
            return;
        }
        int buttonWidth = Math.min(104, (this.width - 24) / 3);
        int right = this.width - buttonWidth - 8;
        int bottom = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.translatable("flashback_jmk.session.open"), button ->
            client.setScreen(new LiveReplayList(this)))
            .bounds(right, bottom, buttonWidth, 20).build());
        if (Flashback.RECORDER != null) {
            this.addRenderableWidget(Button.builder(Component.translatable("flashback_jmk.bookmark.quick"),
                button -> RecordingBookmarks.quick(client)).bounds(right - (buttonWidth + 4) * 2, bottom, buttonWidth, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("flashback_jmk.bookmark.custom"),
                button -> RecordingBookmarks.requestName(client)).bounds(right - buttonWidth - 4, bottom, buttonWidth, 20).build());
        }
        if (ReplaySession.canVisitSingleplayer(client)) {
            int top = bottom - 24;
            this.addRenderableWidget(Button.builder(Component.translatable("menu.singleplayer"), button ->
                ReplaySession.selectSingleplayer(client, this)).bounds(right, top, buttonWidth, 20).build());
            this.addRenderableWidget(CycleButton.onOffBuilder(ReplaySession.isChatSyncEnabled())
                .create(right - buttonWidth - 4, top, buttonWidth, 20, Component.translatable("flashback_jmk.session.sync_chat"),
                    (button, enabled) -> ReplaySession.setChatSyncEnabled(enabled)));
        }
    }
}
