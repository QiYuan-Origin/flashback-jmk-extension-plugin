package dev.jmk.flashback.inventory;

import com.mojang.serialization.DynamicOps;
import com.moulberry.flashback.Flashback;
import io.netty.buffer.Unpooled;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class InventoryTrack {
    private static final int VERSION = 2;
    private static final long READ_LIMIT = 128L * 1024L * 1024L;
    private static final String ENTRY = "flashback-jmk/inventory.nbt";

    private InventoryTrack() {
    }

    static DynamicOps<Tag> ops(HolderLookup.Provider registries) {
        return RegistryOps.create(NbtOps.INSTANCE, registries);
    }

    public static void appendToArchive(Path recordFolder, ZipOutputStream zip) throws IOException {
        Path track = recordFolder.resolve(ENTRY);
        if (Files.isRegularFile(track)) {
            zip.putNextEntry(new ZipEntry(ENTRY));
            Files.copy(track, zip);
            zip.closeEntry();
        }
    }

    public static Playback read(Path archiveRoot) {
        try {
            Path path = archiveRoot.resolve(ENTRY);
            if (!Files.isRegularFile(path) || Files.size(path) > READ_LIMIT) {
                return null;
            }
            CompoundTag root;
            try (var input = new java.io.DataInputStream(Files.newInputStream(path))) {
                root = NbtIo.read(input, NbtAccounter.create(READ_LIMIT));
            }
            int version = root.getIntOr("version", 0);
            if (version < 1 || version > VERSION) {
                return null;
            }
            NavigableMap<Integer, CompoundTag> frames = new TreeMap<>();
            for (Tag value : root.getListOrEmpty("frames")) {
                if (value instanceof CompoundTag frame) {
                    int tick = frame.getIntOr("tick", -1);
                    if (tick >= 0) {
                        frames.put(tick, frame);
                    }
                }
            }
            return frames.isEmpty() ? null : new Playback(frames, root.getListOrEmpty("items"), root.getListOrEmpty("screenData"));
        } catch (IOException | RuntimeException e) {
            Flashback.LOGGER.warn("Unable to read JMK replay inventory", e);
            return null;
        }
    }

    static int[] intArray(CompoundTag tag, String key) {
        return tag.getIntArray(key).orElseGet(() -> new int[0]);
    }

    static <T> byte[] encode(StreamCodec<RegistryFriendlyByteBuf, T> codec, RegistryAccess registries, T value) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            codec.encode(buffer, value);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    static <T> T decode(StreamCodec<RegistryFriendlyByteBuf, T> codec, RegistryAccess registries, byte[] bytes) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), registries);
        try {
            T value = codec.decode(buffer);
            if (buffer.isReadable()) {
                throw new IllegalArgumentException("Trailing data in JMK replay state");
            }
            return value;
        } finally {
            buffer.release();
        }
    }

    static final class Capture {
        private final Palette items = new Palette();
        private final Palette screenData = new Palette();
        private final NavigableMap<Integer, CompoundTag> frames = new TreeMap<>();
        private CompoundTag previous;

        int add(ItemStack item, DynamicOps<Tag> ops) {
            if (item.isEmpty()) {
                return 0;
            }
            var result = ItemStack.CODEC.encodeStart(ops, item);
            Tag encoded = result.result().orElse(null);
            if (encoded == null) {
                Flashback.LOGGER.debug("Unable to encode an item for JMK replay: {}", result.error());
                return 0;
            }
            return this.items.add(encoded);
        }

        int addScreenData(Tag tag) {
            return this.screenData.add(tag);
        }

        int addScreenBytes(byte[] bytes) {
            return this.addScreenData(new ByteArrayTag(bytes));
        }

        void addFrame(int tick, CompoundTag frame) {
            if (frame.equals(this.previous)) {
                return;
            }
            this.previous = frame.copy();
            frame.putInt("tick", tick);
            this.frames.put(tick, frame);
        }

        void write(Path folder) throws IOException {
            if (this.frames.isEmpty()) {
                return;
            }
            CompoundTag root = new CompoundTag();
            root.putInt("version", VERSION);
            root.put("items", this.items.tags);
            root.put("screenData", this.screenData.tags);
            ListTag values = new ListTag();
            values.addAll(this.frames.values());
            root.put("frames", values);
            Path path = folder.resolve(ENTRY);
            Files.createDirectories(path.getParent());
            NbtIo.write(root, path);
        }
    }

    private static final class Palette {
        private final Map<Tag, Integer> ids = new HashMap<>();
        private final ListTag tags = new ListTag();

        int add(Tag tag) {
            return this.ids.computeIfAbsent(tag, value -> {
                this.tags.add(value);
                return this.tags.size();
            });
        }
    }

    public static final class Playback {
        private final NavigableMap<Integer, CompoundTag> frames;
        private final ListTag palette;
        private final ListTag screenData;
        private final ItemStack[] items;
        private HolderLookup.Provider registries;

        private Playback(NavigableMap<Integer, CompoundTag> frames, ListTag palette, ListTag screenData) {
            this.frames = frames;
            this.palette = palette;
            this.screenData = screenData;
            this.items = new ItemStack[palette.size()];
        }

        Tag screenData(CompoundTag screen, String key) {
            int id = screen.getIntOr(key + "Id", 0);
            if (id == 0) {
                return screen.get(key);
            }
            return id > 0 && id <= this.screenData.size() ? this.screenData.get(id - 1) : null;
        }

        byte[] screenBytes(CompoundTag screen, String key) {
            return this.screenData(screen, key) instanceof ByteArrayTag bytes ? bytes.getAsByteArray() : null;
        }

        CompoundTag at(int tick) {
            var entry = this.frames.floorEntry(tick);
            return entry == null ? null : entry.getValue();
        }

        ItemStack item(int id, HolderLookup.Provider registries) {
            if (id <= 0 || id > this.items.length) {
                return ItemStack.EMPTY;
            }
            if (this.registries != registries) {
                this.registries = registries;
                Arrays.fill(this.items, null);
            }
            int index = id - 1;
            if (this.items[index] == null) {
                this.items[index] = ItemStack.CODEC.parse(ops(registries), this.palette.get(index))
                    .result().orElse(ItemStack.EMPTY);
            }
            return this.items[index];
        }
    }
}
