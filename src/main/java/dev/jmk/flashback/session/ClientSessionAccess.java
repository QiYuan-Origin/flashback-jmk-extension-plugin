package dev.jmk.flashback.session;

import java.util.function.Consumer;

public interface ClientSessionAccess {
    record DetachedWorld(Runnable restore, Consumer<Runnable> withLiveChat) {
    }

    DetachedWorld jmk$detachWorld();
    void jmk$closeLoadingConnection();
}
