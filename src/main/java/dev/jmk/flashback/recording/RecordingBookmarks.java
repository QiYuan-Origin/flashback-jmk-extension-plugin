package dev.jmk.flashback.recording;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.playback.TimelineBookmarks;
import dev.jmk.flashback.playback.TimelineBookmarks.Bookmark;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.ref.WeakReference;
import java.util.Locale;

public final class RecordingBookmarks {
    private static WeakReference<Recorder> pending = new WeakReference<>(null);
    private static int pendingTick;
    private static final int MAX_NAME_LENGTH = 80;

    private RecordingBookmarks() {
    }

    public interface Access {
        int jmk$bookmarkTick();
        void jmk$addBookmark(int tick, Bookmark bookmark);
    }

    public static void quick(Minecraft client) {
        Recorder recorder = Flashback.RECORDER;
        if (recorder == null) {
            return;
        }
        Access access = (Access) recorder;
        pending.clear();
        client.setScreen(null);
        String name = Component.translatable("flashback_jmk.bookmark.quick_name").getString();
        add(client, access, access.jmk$bookmarkTick(), name, TimelineBookmarks.DEFAULT_COLOR);
    }

    public static void requestName(Minecraft client) {
        Recorder recorder = Flashback.RECORDER;
        if (recorder == null) {
            return;
        }
        pending = new WeakReference<>(recorder);
        pendingTick = ((Access) recorder).jmk$bookmarkTick();
        client.setScreen(null);
        feedback(client, "chat_format");
    }

    public static boolean handleChat(Minecraft client, String message) {
        Recorder recorder = Flashback.RECORDER;
        String text = message.strip();
        boolean command = text.equals("//m") || text.startsWith("//m ");
        boolean naming = recorder != null && pending.get() == recorder;
        if (!command && !naming) {
            pending.clear();
            return false;
        }
        if (recorder == null) {
            feedback(client, "recording_required");
            return true;
        }
        String input = command ? text.substring(3).strip() : text;
        if (naming && !command && input.equalsIgnoreCase("cancel")) {
            pending.clear();
            feedback(client, "cancelled");
            return true;
        }
        int split = input.lastIndexOf(' ');
        String name = split < 0 ? "" : input.substring(0, split).strip();
        String color = split < 0 ? "" : input.substring(split + 1).toLowerCase(Locale.ROOT);
        if (name.isEmpty() || name.codePointCount(0, name.length()) > MAX_NAME_LENGTH || !TimelineBookmarks.hasColor(color)) {
            feedback(client, command ? "command_format" : "chat_format");
            return true;
        }
        Access access = (Access) recorder;
        pending.clear();
        add(client, access, command ? access.jmk$bookmarkTick() : pendingTick, name, color);
        return true;
    }

    private static void add(Minecraft client, Access access, int tick, String name, String color) {
        access.jmk$addBookmark(tick, new Bookmark(name, color));
        feedback(client, "added", name);
    }

    private static void feedback(Minecraft client, String key, Object... args) {
        client.gui.getChat().addMessage(Component.translatable("flashback_jmk.bookmark." + key, args));
    }
}
