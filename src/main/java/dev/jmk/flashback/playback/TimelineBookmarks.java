package dev.jmk.flashback.playback;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ImGuiHelper;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.playback.ReplayServer;
import imgui.moulberry90.ImDrawList;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiCond;
import imgui.moulberry90.flag.ImGuiMouseButton;
import imgui.moulberry90.flag.ImGuiPopupFlags;
import imgui.moulberry90.type.ImString;
import net.minecraft.client.resources.language.I18n;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.function.IntUnaryOperator;

public final class TimelineBookmarks {
    private static final String POPUP = "##FlashbackJmkBookmark";
    private static final ImString name = new ImString(257);
    private static final String ARCHIVE_ENTRY = "flashback-jmk/bookmarks.json";
    public static final String DEFAULT_COLOR = "o";
    private static final Map<String, Integer> colors = Map.of(
        "r", 0xFF4B4BFF, "b", 0xFFFF9648, "g", 0xFF63DF46, "y", 0xFF38DEFF, "p", 0xFFF46DAB,
        "w", 0xFFFFFFFF, "o", 0xFF3D85F2, "c", 0xFFFFE555, "k", 0xFF454545);
    private static final Map<ReplayServer, NavigableMap<Integer, Bookmark>> recorded = new WeakHashMap<>();
    private static final NavigableMap<Integer, Bookmark> bookmarks = new TreeMap<>();
    private static WeakReference<ReplayServer> lastReplay = new WeakReference<>(null);
    private static UUID replayId;
    private static int editTick;
    private static boolean saveFailed;
    private static boolean handledClick;

    private TimelineBookmarks() {
    }

    public record Bookmark(String name, String color) {
        int tint() {
            return colors.getOrDefault(this.color, colors.get(DEFAULT_COLOR));
        }
    }

    public static boolean hasColor(String color) {
        return colors.containsKey(color);
    }

    public static boolean handledClick() {
        return handledClick;
    }

    public static void render(ReplayServer replay, float x, float y, float left, float right, float rulerBottom,
                              float availableTicks, int minTick, int hoveredTick, IntUnaryOperator tickToX) {
        handledClick = false;
        UUID id = replay.getMetadata().replayIdentifier;
        if (lastReplay.get() != replay || !Objects.equals(id, replayId)) {
            load(replay, id);
        }
        if (right <= left || rulerBottom <= y || availableTicks <= 0 || !Float.isFinite(availableTicks)) {
            return;
        }

        float triangleHeight = Math.min(rulerBottom - y, Math.max(10, ImGui.getFontSize() * 1.65f));
        float halfWidth = (float) (triangleHeight / Math.sqrt(3));
        float tipY = rulerBottom - triangleHeight;
        float mouseX = ReplayUI.getIO().getMousePosX();
        float mouseY = ReplayUI.getIO().getMousePosY();
        int minVisibleTick = Math.max(0, minTick - 2);
        int maxVisibleTick = Math.min(replay.getTotalReplayTicks(), minTick + (int) Math.ceil(availableTicks) + 2);
        Map.Entry<Integer, Bookmark> hovered = null;
        float hoverDistance = Float.POSITIVE_INFINITY;

        if (maxVisibleTick >= minVisibleTick) {
            ImDrawList draw = ImGui.getWindowDrawList();
            draw.pushClipRect(left, y, right, rulerBottom, true);
            for (Map.Entry<Integer, Bookmark> entry : bookmarks.subMap(minVisibleTick, true, maxVisibleTick, true).entrySet()) {
                float markerX = x + tickToX.applyAsInt(entry.getKey());
                if (markerX < left || markerX > right) {
                    continue;
                }
                draw.addTriangleFilled(markerX, tipY, markerX - halfWidth, rulerBottom, markerX + halfWidth, rulerBottom, entry.getValue().tint());
                String value = entry.getValue().name();
                String label = value.substring(0, value.offsetByCodePoints(0, 1));
                draw.addText(markerX - ImGui.calcTextSizeX(label) / 2, rulerBottom - ImGui.getFontSize() - 1, entry.getValue().color().equals("k") ? 0xFFFFFFFF : 0xFF20150A, label);

                float relativeY = mouseY - tipY;
                float distance = Math.abs(mouseX - markerX);
                if (mouseX >= left && mouseX <= right && relativeY >= 0 && relativeY <= triangleHeight
                        && distance <= halfWidth * relativeY / triangleHeight + 2 && distance < hoverDistance) {
                    hovered = entry;
                    hoverDistance = distance;
                }
            }
            draw.popClipRect();
        }

        boolean input = ImGui.isWindowHovered() && !ImGui.isPopupOpen("", ImGuiPopupFlags.AnyPopup) && !ReplayUI.getIO().getWantTextInput();
        boolean onRuler = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= rulerBottom;
        boolean open = input && (onRuler || hovered != null) && ImGui.isMouseClicked(ImGuiMouseButton.Right);
        if (open) {
            editTick = hovered != null ? hovered.getKey() : hoveredTick;
            editTick = Math.max(0, Math.min(replay.getTotalReplayTicks(), editTick));
            Bookmark existing = bookmarks.get(editTick);
            name.set(existing == null ? "" : existing.name());
            handledClick = true;
            saveFailed = false;
            ImGui.openPopup(POPUP);
        } else if (input && hovered != null) {
            if (ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
                replay.goToReplayTick(hovered.getKey());
                handledClick = true;
            } else if (!ImGui.isAnyMouseDown()) {
                float markerX = x + tickToX.applyAsInt(hovered.getKey());
                ImGui.setNextWindowPos(markerX, tipY - 4, ImGuiCond.Always, 0.5f, 1.0f);
                ImGuiHelper.drawTooltip(hovered.getValue().name());
            }
        }

        renderEditor(open);
    }

    private static void renderEditor(boolean open) {
        if (!ImGuiHelper.beginPopup(POPUP)) {
            return;
        }
        try {
            ImGui.textUnformatted(I18n.get("flashback_jmk.bookmark.title"));
            if (open) {
                ImGui.setKeyboardFocusHere();
            }
            ImGui.inputText(I18n.get("flashback_jmk.bookmark.name") + "##FlashbackJmkBookmarkName", name);
            String value = name.get().strip();
            ImGui.beginDisabled(value.isEmpty());
            boolean save = ImGui.button(I18n.get("gui.done"));
            ImGui.endDisabled();
            if (!value.isEmpty() && (save || ReplayUI.consumeConfirm())) {
                saveFailed = !save(value);
                if (!saveFailed) {
                    ImGui.closeCurrentPopup();
                }
            }
            ImGui.sameLine();
            if (ImGui.button(I18n.get("gui.cancel")) || ReplayUI.consumeCancel()) {
                ImGui.closeCurrentPopup();
            }
            if (saveFailed) {
                ImGui.textUnformatted(I18n.get("flashback_jmk.bookmark.save_failed"));
            }
        } finally {
            ImGui.endPopup();
        }
    }

    private static Path path(UUID id) {
        return Flashback.getDataDirectory().resolve("jmk_bookmarks").resolve(id + ".json");
    }

    private static void load(ReplayServer replay, UUID id) {
        lastReplay = new WeakReference<>(replay);
        replayId = id;
        bookmarks.clear();
        Map<Integer, Bookmark> embedded = recorded.get(replay);
        if (embedded != null) {
            bookmarks.putAll(embedded);
        }
        bookmarks.putAll(read(path(id)));
    }

    public static void loadRecorded(ReplayServer replay, Path archiveRoot) {
        recorded.put(replay, read(archiveRoot.resolve(ARCHIVE_ENTRY)));
    }

    private static NavigableMap<Integer, Bookmark> read(Path file) {
        NavigableMap<Integer, Bookmark> result = new TreeMap<>();
        if (!Files.isRegularFile(file)) {
            return result;
        }
        try {
            JsonObject parsed = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : parsed.entrySet()) {
                Bookmark bookmark = decode(entry.getValue());
                try {
                    int tick = Integer.parseInt(entry.getKey());
                    if (tick >= 0 && bookmark != null) {
                        result.put(tick, bookmark);
                    }
                } catch (NumberFormatException ignored) {
                    // Invalid entries should not prevent other bookmarks from loading.
                }
            }
        } catch (IOException | RuntimeException error) {
            Flashback.LOGGER.warn("Could not load replay bookmarks from {}", file, error);
        }
        return result;
    }

    private static Bookmark decode(JsonElement value) {
        if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            String label = string(object.get("name"));
            String color = string(object.get("color"));
            return label.isEmpty() ? null : new Bookmark(label, hasColor(color) ? color : DEFAULT_COLOR);
        }
        String label = string(value);
        return label.isEmpty() ? null : new Bookmark(label, DEFAULT_COLOR);
    }

    private static String string(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
            ? value.getAsString().strip() : "";
    }

    private static JsonObject encode(Map<Integer, Bookmark> values) {
        JsonObject data = new JsonObject();
        values.forEach((tick, bookmark) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", bookmark.name());
            entry.addProperty("color", bookmark.color());
            data.add(Integer.toString(tick), entry);
        });
        return data;
    }

    public static void saveRecorded(Path folder, Map<Integer, Bookmark> values) {
        if (folder != null && !values.isEmpty()) {
            write(folder.resolve(ARCHIVE_ENTRY), values);
        }
    }

    public static void appendToArchive(Path folder, ZipOutputStream zip) throws IOException {
        Path bookmarks = folder.resolve(ARCHIVE_ENTRY);
        if (Files.isRegularFile(bookmarks)) {
            zip.putNextEntry(new ZipEntry(ARCHIVE_ENTRY));
            Files.copy(bookmarks, zip);
            zip.closeEntry();
        }
    }

    private static boolean save(String value) {
        Path output = path(replayId);
        Bookmark previous = bookmarks.get(editTick);
        Bookmark updated = new Bookmark(value, previous == null ? DEFAULT_COLOR : previous.color());
        NavigableMap<Integer, Bookmark> edits = read(output);
        edits.put(editTick, updated);
        if (!write(output, edits)) {
            return false;
        }
        bookmarks.put(editTick, updated);
        return true;
    }

    private static boolean write(Path output, Map<Integer, Bookmark> values) {
        try {
            Files.createDirectories(output.getParent());
            Path temp = Files.createTempFile(output.getParent(), "bookmarks-", ".tmp");
            try {
                Files.writeString(temp, encode(values).toString());
                try {
                    Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException exception) {
            Flashback.LOGGER.warn("Could not save replay bookmarks to {}", output, exception);
            return false;
        }
    }
}
