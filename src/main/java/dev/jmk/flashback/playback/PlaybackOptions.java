package dev.jmk.flashback.playback;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlaybackOptions {
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("flashback-jmk-playback.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings settings = load();
    private static ReplayServer loadedReplay;

    private PlaybackOptions() {
    }

    public record Options(boolean smoothAttachment, boolean syncUi, boolean fullscreen) {
        public Options withSmoothAttachment(boolean enabled) {
            return new Options(enabled, syncUi, fullscreen);
        }

        public Options withSyncUi(boolean enabled) {
            return new Options(smoothAttachment, enabled, fullscreen);
        }

        public Options withFullscreen(boolean enabled) {
            return new Options(smoothAttachment, syncUi, enabled);
        }
    }

    private record Settings(Options defaults, Map<UUID, Options> replays) {
    }

    private static Settings load() {
        try {
            if (Files.isRegularFile(CONFIG)) {
                Settings stored = GSON.fromJson(Files.readString(CONFIG), Settings.class);
                if (stored != null && stored.defaults != null && stored.replays != null) {
                    return stored;
                }
            }
            Path legacy = CONFIG.resolveSibling("flashback-jmk-ui-sync.txt");
            boolean syncUi = Files.isRegularFile(legacy) && Boolean.parseBoolean(Files.readString(legacy).strip());
            return new Settings(new Options(false, syncUi, false), new HashMap<>());
        } catch (IOException | RuntimeException error) {
            Flashback.LOGGER.warn("Unable to read Flashback JMK playback options", error);
            return new Settings(new Options(false, false, false), new HashMap<>());
        }
    }

    public static Options defaults() {
        return settings.defaults;
    }

    public static boolean saveDefaults(Options defaults) {
        if (!write(new Settings(defaults, settings.replays))) {
            return false;
        }
        settings = new Settings(defaults, settings.replays);
        return true;
    }

    private static boolean write(Settings values) {
        try {
            Files.createDirectories(CONFIG.getParent());
            Path temp = Files.createTempFile(CONFIG.getParent(), "flashback-jmk-playback-", ".tmp");
            try {
                Files.writeString(temp, GSON.toJson(values));
                try {
                    Files.move(temp, CONFIG, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException error) {
                    Files.move(temp, CONFIG, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException error) {
            Flashback.LOGGER.warn("Unable to save Flashback JMK playback options", error);
            return false;
        }
    }

    public static void update(Minecraft client) {
        ReplayServer replay = Flashback.getReplayServer();
        if (replay == null) {
            loadedReplay = null;
            return;
        }
        if (replay == loadedReplay || Flashback.isExporting() || client.level == null
                || client.player == null || client.getConnection() == null || !client.getConnection().hasClientLoaded()) {
            return;
        }
        loadedReplay = replay;
        opened(replay);
        if (current().fullscreen()) {
            enterFullscreen(replay);
        }
    }

    public static void opened(ReplayServer replay) {
        UUID id = replay.getMetadata().replayIdentifier;
        if (settings.replays.putIfAbsent(id, settings.defaults) == null) {
            write(settings);
        }
    }

    private static Options current() {
        ReplayServer replay = Flashback.getReplayServer();
        return replay == null ? settings.defaults
            : settings.replays.getOrDefault(replay.getMetadata().replayIdentifier, settings.defaults);
    }

    private static void setCurrent(Options options) {
        ReplayServer replay = Flashback.getReplayServer();
        if (replay != null) {
            settings.replays.put(replay.getMetadata().replayIdentifier, options);
            write(settings);
        }
    }

    public static boolean isFullscreen() {
        return loadedReplay != null && loadedReplay == Flashback.getReplayServer()
            && !Flashback.isExporting() && current().fullscreen();
    }

    public static void startFullscreen() {
        ReplayServer replay = Flashback.getReplayServer();
        if (replay != null && !Flashback.isExporting()) {
            loadedReplay = replay;
            setCurrent(current().withFullscreen(true));
            enterFullscreen(replay);
        }
    }

    private static void enterFullscreen(ReplayServer replay) {
        Minecraft.getInstance().options.hideGui = false;
        replay.replayPaused = false;
    }

    public static void stopFullscreen() {
        setCurrent(current().withFullscreen(false));
    }

    public static boolean isSmoothAttachment() {
        return current().smoothAttachment();
    }

    public static void setSmoothAttachment(boolean enabled) {
        setCurrent(current().withSmoothAttachment(enabled));
    }

    public static boolean isUiSyncEnabled() {
        return current().syncUi();
    }

    public static void setUiSyncEnabled(boolean enabled) {
        setCurrent(current().withSyncUi(enabled));
    }
}
