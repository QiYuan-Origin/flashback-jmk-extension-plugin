package dev.jmk.flashback.mixin;

import com.moulberry.flashback.screen.select_replay.ReplaySelectionList;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import dev.jmk.flashback.playback.PlaybackDefaultsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SelectReplayScreen.class, remap = false)
abstract class PlaybackReplayList extends Screen {
    @Shadow private ReplaySelectionList list;
    protected PlaybackReplayList(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void jmk$addDefaults(CallbackInfo ci) {
        this.list.setHeight(Math.max(0, this.height - 125));
        this.addRenderableWidget(Button.builder(Component.translatable("flashback_jmk.playback.defaults"),
            button -> this.minecraft.setScreen(new PlaybackDefaultsScreen(this)))
            .bounds(this.width / 2 - 49, this.height - 75, 98, 20).build());
    }
}
