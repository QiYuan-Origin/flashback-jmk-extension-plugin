package dev.jmk.flashback.recording;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.record.ReplayExporter;
import com.moulberry.flashback.screen.SaveReplayScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FileUtil;
import net.minecraft.util.Util;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipFile;

public final class RecordingGate {
    public static final String KEY = "flashback_jmk.recording.";
    private static final String FINISHED = ".jmk-awaiting-name";
    private static final ThreadLocal<Path> KEPT_SOURCE = new ThreadLocal<>();
    private static Path noticeFolder;
    private static long noticeStart;
    private static Path saving;

    private RecordingGate() {}

    public static void restoreFinished(List<Path> recovery, List<Path> queue) {
        recovery.removeIf(folder -> {
            if (!Files.isRegularFile(folder.resolve(FINISHED))) {
                return false;
            }
            queue.add(folder);
            return true;
        });
    }

    public static void rememberFinished(Path folder) {
        try {
            Files.writeString(folder.resolve(FINISHED), "1");
        } catch (IOException exception) {
            Flashback.LOGGER.warn("Failed to mark pending JMK recording {}", folder, exception);
        }
    }

    public static Path pending(List<Path> queue) {
        // Flashback can discover stale or externally removed temp folders on startup.
        while (!queue.isEmpty() && !Files.isDirectory(queue.getFirst())) {
            queue.removeFirst();
        }
        Path first = queue.isEmpty() ? null : queue.getFirst();
        if (first == null || !first.equals(noticeFolder)) {
            noticeFolder = first;
            noticeStart = Util.getMillis();
        }
        return first;
    }

    public static long noticeAge() {
        return Util.getMillis() - noticeStart;
    }

    public static boolean canStart(List<Path> queue, boolean report) {
        Minecraft client = Minecraft.getInstance();
        String reason = null;
        if (Flashback.isInReplay() || Flashback.getReplayServer() != null) {
            reason = "in_replay";
        } else if (pending(queue) != null) {
            reason = "unnamed";
        }
        if (reason != null && report) {
            client.gui.getChat().addMessage(Component.translatable(KEY + reason).withStyle(ChatFormatting.RED));
        }
        return reason == null && client.player != null;
    }

    public static void openNaming(PauseScreen pause, Path folder) {
        Minecraft client = Minecraft.getInstance();
        if (saving == null && client.screen == pause) {
            client.setScreen(new NamingScreen(pause, folder));
        }
    }

    public static void save(Screen screen, Screen previous, Path folder, Path requestedOutput, String enteredName) {
        if (saving != null) {
            return;
        }
        String name = enteredName.strip();
        Minecraft client = Minecraft.getInstance();
        if (name.isEmpty()) {
            client.setScreen(new AlertScreen(() -> client.setScreen(screen),
                Component.translatable(KEY + "name_required"), Component.translatable(KEY + "name_required_detail")));
            return;
        }

        saving = folder;
        CompletableFuture.runAsync(() -> {
            try {
                exportAndCommit(folder, requestedOutput, name);
            } catch (IOException | RuntimeException exception) {
                throw new IllegalStateException("Failed to save Flashback replay", exception);
            }
        }, Util.backgroundExecutor()).whenComplete((ignored, failure) -> client.execute(() -> {
            saving = null;
            if (failure == null) {
                Flashback.removePendingReplaySave(folder);
                try {
                    FileUtils.deleteDirectory(folder.toFile());
                } catch (IOException exception) {
                    Flashback.LOGGER.warn("Failed to clean exported JMK recording {}", folder, exception);
                }
                if (client.screen == screen) {
                    client.setScreen(previous instanceof PauseScreen ? new PauseScreen(true) : previous);
                }
            } else {
                Flashback.LOGGER.error("Failed to save JMK recording {}", folder, failure);
                if (client.screen == screen) {
                    client.setScreen(new AlertScreen(() -> client.setScreen(screen),
                        Component.translatable(KEY + "save_failed"), Component.translatable(KEY + "save_failed_detail")));
                } else {
                    client.gui.getChat().addMessage(Component.translatable(KEY + "save_failed").withStyle(ChatFormatting.RED));
                }
            }
        }));
    }

    private static void exportAndCommit(Path folder, Path requestedOutput, String name) throws IOException {
        Path output = requestedOutput.toAbsolutePath();
        Path parent = output.getParent();
        Files.createDirectories(parent);
        String filename = output.getFileName().toString();
        String stem = filename.toLowerCase(Locale.ROOT).endsWith(".zip")
            ? filename.substring(0, filename.length() - 4) : filename;
        Path temporary = Files.createTempFile(parent, ".flashback-jmk-", ".part");
        try {
            KEPT_SOURCE.set(folder);
            try {
                ReplayExporter.export(folder, temporary, name);
            } finally {
                KEPT_SOURCE.remove();
            }
            try (ZipFile replay = new ZipFile(temporary.toFile())) {
                if (replay.getEntry("metadata.json") == null) {
                    throw new IOException("Replay metadata is missing from the exported ZIP");
                }
            }
            Path destination = parent.resolve(FileUtil.findAvailableName(parent, stem, ".zip"));
            Files.move(temporary, destination);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static boolean keepsSource(Path path) {
        return path.equals(KEPT_SOURCE.get());
    }

    public static boolean isSaving(Path folder) {
        return folder.equals(saving);
    }

    public static final class NamingScreen extends SaveReplayScreen {
        private NamingScreen(PauseScreen previous, Path folder) {
            super(previous, folder, "");
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return true;
        }

        @Override
        public void onClose() {
            Minecraft.getInstance().setScreen(new PauseScreen(true));
        }
    }
}
