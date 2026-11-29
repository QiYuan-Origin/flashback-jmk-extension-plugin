package dev.jmk.flashback.playback;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.io.AsyncReplaySaver;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.record.Recorder;
import dev.jmk.flashback.playback.RecordedCameraAction.Batch;
import dev.jmk.flashback.playback.RecordedCameraAction.Sample;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;

public final class RecordedCamera {
    private static final int CACHED_TICKS = 96;
    private static final TreeMap<Float, Sample> samples = new TreeMap<>();
    private static final WeakHashMap<ReplayServer, LinkedHashMap<Integer, Batch>> playback = new WeakHashMap<>();
    private static Recorder activeRecorder;
    private static LocalPlayer recordingPlayer;
    private static Identifier recordingDimension;

    private RecordedCamera() {
    }

    public interface PlaybackClock {
        Clock jmk$cameraClock();
    }

    public record Clock(int tick, long tickStart, long nanosPerTick) {
        double time() {
            return this.tick + Mth.clamp((Util.getNanos() - this.tickStart) / (double) this.nanosPerTick, 0, 1);
        }
    }

    public static void capture(Recorder recorder, LocalPlayer player, Level level, Camera camera, float phase) {
        Identifier dimension = level.dimension().identifier();
        if (activeRecorder != recorder || recordingPlayer != player || !dimension.equals(recordingDimension)) {
            resetCapture();
            activeRecorder = recorder;
            recordingPlayer = player;
            recordingDimension = dimension;
        }
        Vec3 eye = camera.position();
        Sample sample = new Sample(Mth.clamp(phase, 0, 1), eye.x, eye.y, eye.z, camera.yRot(), camera.xRot());
        if (sample.valid()) {
            if (samples.size() >= RecordedCameraAction.MAX_SAMPLES_PER_TICK && !samples.containsKey(sample.phase())) {
                // Keep the endpoints and make room for further frames if running at an unusually high frame rate.
                samples.remove(samples.higherKey(samples.firstKey()));
            }
            samples.put(sample.phase(), sample);
        }
    }

    public static void flush(Recorder recorder, AsyncReplaySaver saver) {
        if (activeRecorder != recorder || samples.isEmpty()) {
            return;
        }
        Batch batch = new Batch(recordingPlayer.getUUID(), recordingDimension, List.copyOf(samples.values()));
        samples.clear();
        saver.submit(writer -> {
            writer.startAction(RecordedCameraAction.INSTANCE);
            RecordedCameraAction.write(writer.friendlyByteBuf(), batch);
            writer.finishAction(RecordedCameraAction.INSTANCE);
        });
    }

    public static void resetCapture() {
        activeRecorder = null;
        recordingPlayer = null;
        recordingDimension = null;
        samples.clear();
    }

    static synchronized void receive(ReplayServer replay, int tick, Batch batch) {
        LinkedHashMap<Integer, Batch> ticks = playback.computeIfAbsent(replay, ignored -> new LinkedHashMap<>());
        ticks.put(tick, batch);
        while (ticks.size() > CACHED_TICKS) {
            ticks.pollFirstEntry();
        }
    }

    public static synchronized void clearPlayback(ReplayServer replay) {
        playback.remove(replay);
    }

    public static synchronized @Nullable Sample sample(ReplayServer replay, Entity camera, Level level) {
        Map<Integer, Batch> ticks = playback.get(replay);
        if (ticks == null) {
            return null;
        }
        double replayTime = time(replay);
        int currentTick = (int) Math.floor(replayTime);
        double phase = replayTime - currentTick;
        Identifier dimension = level.dimension().identifier();
        UUID player = camera.getUUID();
        Batch batch = ticks.get(currentTick);
        Batch previous = ticks.get(currentTick - 1);
        if (!matches(batch, player, dimension)) {
            if (!matches(previous, player, dimension)) {
                return null;
            }
            // The server decodes the sample batch after advancing its playback clock.
            // Hold the last recorded pose at the boundary so the render thread never flashes the entity camera.
            return previous.samples().getLast();
        }

        Sample before = null;
        for (Sample sample : batch.samples()) {
            if (sample.phase() >= phase) {
                if (before == null && matches(previous, player, dimension)) {
                    Sample last = previous.samples().getLast();
                    before = new Sample(last.phase() - 1, last.x(), last.y(), last.z(), last.yaw(), last.pitch());
                }
                return before == null ? sample : interpolate(before, sample, phase);
            }
            before = sample;
        }
        Batch next = ticks.get(currentTick + 1);
        if (!matches(next, player, dimension)) {
            return before;
        }
        Sample first = next.samples().getFirst();
        return interpolate(before, new Sample(first.phase() + 1, first.x(), first.y(), first.z(), first.yaw(), first.pitch()), phase);
    }

    private static double time(ReplayServer replay) {
        if (Flashback.EXPORT_JOB != null) {
            return Flashback.EXPORT_JOB.getCurrentTickDouble();
        }
        if (replay.replayPaused || replay.isPaused()) {
            return replay.getReplayTick();
        }
        Clock clock = ((PlaybackClock) replay).jmk$cameraClock();
        return clock == null ? replay.getReplayTick() : clock.time();
    }

    private static boolean matches(@Nullable Batch batch, UUID player, Identifier dimension) {
        return batch != null && batch.player().equals(player) && batch.dimension().equals(dimension);
    }

    private static Sample interpolate(Sample from, Sample to, double phase) {
        // Camera cuts, including same-dimension teleports, must not render a path through the world.
        double distanceSquared = Mth.lengthSquared(to.x() - from.x(), to.y() - from.y(), to.z() - from.z());
        if (distanceSquared > 16) {
            return phase < to.phase() ? from : to;
        }
        double delta = to.phase() == from.phase() ? 1 : Mth.clamp((phase - from.phase()) / (to.phase() - from.phase()), 0, 1);
        return new Sample((float) phase, Mth.lerp(delta, from.x(), to.x()), Mth.lerp(delta, from.y(), to.y()),
            Mth.lerp(delta, from.z(), to.z()), Mth.rotLerp((float) delta, from.yaw(), to.yaw()),
            Mth.rotLerp((float) delta, from.pitch(), to.pitch()));
    }

    public static boolean useRecordedAttachment(Entity camera) {
        Minecraft client = Minecraft.getInstance();
        return camera != null && camera == Flashback.getSpectatingPlayer() && client.options.getCameraType().isFirstPerson()
            && !PlaybackOptions.isSmoothAttachment();
    }
}
