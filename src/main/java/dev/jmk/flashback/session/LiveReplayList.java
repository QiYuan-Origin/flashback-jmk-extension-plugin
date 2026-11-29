package dev.jmk.flashback.session;

import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import net.minecraft.client.gui.screens.Screen;

public final class LiveReplayList extends SelectReplayScreen {
    public LiveReplayList(Screen parent) {
        super(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
