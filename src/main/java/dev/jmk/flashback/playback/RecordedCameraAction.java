package dev.jmk.flashback.playback;

import com.moulberry.flashback.action.Action;
import com.moulberry.flashback.playback.ReplayServer;
import dev.jmk.flashback.mixin.PlaybackReplayCameraData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RecordedCameraAction implements Action {
    public static final RecordedCameraAction INSTANCE = new RecordedCameraAction();
    private static final Identifier ID = Identifier.fromNamespaceAndPath("flashback-jmk-extension-plugin", "action/recorded_camera_v1_optional");
    static final int MAX_SAMPLES_PER_TICK = 256;
    private static final int SAMPLE_BYTES = 3 * Float.BYTES + 3 * Double.BYTES;
    private static final int MIN_PAYLOAD_BYTES = 2 * Long.BYTES + 3 + SAMPLE_BYTES;

    private RecordedCameraAction() {
    }

    @Override
    public Identifier name() {
        return ID;
    }

    @Override
    public void handle(ReplayServer replay, RegistryFriendlyByteBuf buffer) {
        Batch batch = read(buffer);
        if (batch == null) {
            buffer.skipBytes(buffer.readableBytes());
            return;
        }
        PlaybackReplayCameraData access = (PlaybackReplayCameraData) replay;
        RecordedCamera.receive(replay, access.jmk$getCurrentTick(), batch);
    }

    static @Nullable Batch read(RegistryFriendlyByteBuf buffer) {
        if (buffer.readableBytes() < MIN_PAYLOAD_BYTES) {
            return null;
        }

        UUID player;
        Identifier dimension;
        int count;
        try {
            player = buffer.readUUID();
            dimension = buffer.readIdentifier();
            count = buffer.readVarInt();
        } catch (RuntimeException invalidHeader) {
            return null;
        }
        if (count < 1 || count > MAX_SAMPLES_PER_TICK || buffer.readableBytes() != count * SAMPLE_BYTES) {
            return null;
        }

        List<Sample> samples = new ArrayList<>(count);
        float lastPhase = -1;
        for (int i = 0; i < count; i++) {
            Sample sample = new Sample(buffer.readFloat(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                buffer.readFloat(), buffer.readFloat());
            if (sample.phase() <= lastPhase || !sample.valid()) {
                return null;
            }
            lastPhase = sample.phase();
            samples.add(sample);
        }
        return new Batch(player, dimension, List.copyOf(samples));
    }

    static void write(RegistryFriendlyByteBuf buffer, Batch batch) {
        buffer.writeUUID(batch.player());
        buffer.writeIdentifier(batch.dimension());
        buffer.writeVarInt(batch.samples().size());
        for (Sample sample : batch.samples()) {
            buffer.writeFloat(sample.phase());
            buffer.writeDouble(sample.x());
            buffer.writeDouble(sample.y());
            buffer.writeDouble(sample.z());
            buffer.writeFloat(sample.yaw());
            buffer.writeFloat(sample.pitch());
        }
    }

    record Batch(UUID player, Identifier dimension, List<Sample> samples) {
    }

    public record Sample(float phase, double x, double y, double z, float yaw, float pitch) {
        boolean valid() {
            return phase >= 0 && phase <= 1 && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Float.isFinite(yaw) && Float.isFinite(pitch);
        }
    }
}
