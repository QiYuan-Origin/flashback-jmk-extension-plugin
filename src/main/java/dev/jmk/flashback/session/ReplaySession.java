package dev.jmk.flashback.session;

import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.mixin.SessionConnectionAccess;
import io.netty.channel.Channel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ClientboundTransferPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.cookie.ClientboundCookieRequestPacket;
import net.minecraft.network.protocol.game.ClientboundDeleteChatPacket;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class ReplaySession {
    public static final UUID VISITING_PACK_ID = UUID.fromString("c2d409ac-68b8-4889-b266-fea565652f34");
    private static final int MAX_QUEUED_PACKETS = 65_536;
    private static final long MAX_ESTIMATED_BYTES = 64L * 1024 * 1024;
    private static final SystemToast.SystemToastId SESSION_TOAST = new SystemToast.SystemToastId();

    private static volatile ParkedWorld parked;
    private static boolean switchingReplay;
    private static boolean startingFromLive;
    private static boolean restoring;
    private static boolean syncChat;
    private static Gui mirroredGui;

    private ReplaySession() {
    }

    public static boolean hasParkedWorld() {
        return parked != null;
    }

    public static boolean isParked(IntegratedServer server) {
        ParkedWorld session = parked;
        return session != null && session.server == server;
    }

    public static boolean isStartingFromLive() {
        return startingFromLive;
    }

    public static boolean skipReplayPackChanges() {
        return hasParkedWorld() && Flashback.isInReplay();
    }

    public static boolean isSingleplayerVisit() {
        ParkedWorld session = parked;
        return session != null && session.singleplayer;
    }

    public static boolean canVisitSingleplayer(Minecraft client) {
        return client.level != null && client.getConnection() != null
            && !client.getConnection().getConnection().isMemoryConnection() && !hasParkedWorld() && !Flashback.isInReplay();
    }

    public static boolean isChatSyncEnabled() {
        return syncChat;
    }

    public static void setChatSyncEnabled(boolean enabled) {
        syncChat = enabled;
    }

    public static Gui mirroredGui() {
        return mirroredGui;
    }

    public static void selectSingleplayer(Minecraft client, Screen parent) {
        if (Flashback.RECORDER != null) {
            showNotice(client, "finish_recording_singleplayer");
            return;
        }
        client.setScreen(new SelectWorldScreen(parent));
    }

    public static boolean beginSingleplayer(Minecraft client) {
        ClientPacketListener listener = client.getConnection();
        if (listener == null || Flashback.RECORDER != null) {
            if (Flashback.RECORDER != null) {
                showNotice(client, "finish_recording_singleplayer");
            }
            return false;
        }
        if (!park(client, listener, true)) {
            return false;
        }
        startingFromLive = true;
        return true;
    }

    public static void finishSingleplayerLoad(Minecraft client, boolean loaded) {
        startingFromLive = false;
        if (!loaded) {
            restore(client, "singleplayer_load_failed", true);
        }
    }

    public static void open(Runnable loadReplay) {
        Minecraft client = Minecraft.getInstance();
        if (switchingReplay || restoring || isSingleplayerVisit()) {
            return;
        }
        ClientPacketListener listener = client.getConnection();
        boolean startFromLive = client.level != null && listener != null && !Flashback.isInReplay();
        if (!startFromLive && !hasParkedWorld()) {
            loadReplay.run();
            return;
        }
        if (startFromLive && Flashback.RECORDER != null) {
            client.setScreen(new PauseScreen(true));
            showNotice(client, "finish_recording");
            return;
        }
        if (startFromLive && !park(client, listener, false)) {
            return;
        }

        switchingReplay = true;
        startingFromLive = startFromLive;
        try {
            loadReplay.run();
        } catch (RuntimeException failure) {
            Flashback.LOGGER.error("Unable to open replay while keeping the current world", failure);
            startingFromLive = false;
            switchingReplay = false;
            restore(client, "load_failed", true);
            return;
        } finally {
            switchingReplay = false;
            startingFromLive = false;
        }
        if (Flashback.getReplayServer() == null) {
            restore(client, "load_failed", true);
        }
    }

    private static boolean park(Minecraft client, ClientPacketListener listener, boolean singleplayer) {
        Connection connection = listener.getConnection();
        Channel channel = ((SessionConnectionAccess) connection).jmk$getChannel();
        if (channel == null || !connection.isConnected() || !listener.hasClientLoaded()) {
            client.setScreen(new PauseScreen(true));
            showNotice(client, "world_not_ready");
            return false;
        }

        ParkedWorld session = new ParkedWorld(listener, connection, channel, client.getSingleplayerServer(), singleplayer);
        // Install the packet boundary on the event loop before draining packets already submitted to the client.
        channel.eventLoop().submit(() -> parked = session).syncUninterruptibly();
        client.packetProcessor().processQueuedPackets();
        if (client.getConnection() != listener || connection.getPacketListener() != listener || !connection.isConnected()) {
            release(client, session);
            return false;
        }
        session.restoreWorld = ((ClientSessionAccess) client).jmk$detachWorld();
        return true;
    }

    public static boolean receive(Connection connection, Packet<?> packet) {
        ParkedWorld session = parked;
        if (session == null || session.connection != connection) {
            return false;
        }
        if (packet instanceof ClientboundKeepAlivePacket keepAlive) {
            connection.send(new ServerboundKeepAlivePacket(keepAlive.getId()));
        } else if (packet instanceof ClientboundPingPacket ping) {
            connection.send(new ServerboundPongPacket(ping.getId()));
        } else {
            session.enqueuePacket(packet);
        }
        return true;
    }

    public static void tick() {
        ParkedWorld session = parked;
        if (session == null || session.restoreWorld == null || switchingReplay || startingFromLive || restoring) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (!session.connection.isConnected()) {
            restore(client, null, true);
        } else if (session.returnReason != null) {
            restore(client, session.returnReason, true);
        } else if (session.singleplayer) {
            if (client.getSingleplayerServer() == null || client.getSingleplayerServer().isShutdown()) {
                restore(client, null, true);
            } else {
                processParkedChat(client, session, true);
            }
        } else if (Flashback.getReplayServer() == null) {
            // Flashback's regular Exit Replay menu has closed its own server.
            restore(client, null, false);
        }
    }

    public static boolean returnToLive() {
        if (!hasParkedWorld() || switchingReplay || startingFromLive || restoring) {
            return false;
        }
        restore(Minecraft.getInstance(), null, true);
        return true;
    }

    private static void restore(Minecraft client, String notice, boolean stopChildWorld) {
        ParkedWorld session = parked;
        if (session == null || session.restoreWorld == null) {
            return;
        }
        restoring = true;
        try {
            if (stopChildWorld && session.singleplayer) {
                processParkedChat(client, session, false);
                if (Flashback.RECORDER != null) {
                    Flashback.finishRecordingReplay();
                }
                IntegratedServer server = client.getSingleplayerServer();
                if (server != null && !server.isShutdown()) {
                    if (client.level != null) {
                        client.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
                    }
                    ((ClientSessionAccess) client).jmk$closeLoadingConnection();
                    server.halt(false);
                }
                client.disconnectWithSavingScreen();
                client.getDownloadedPackSource().popPack(VISITING_PACK_ID);
            } else if (stopChildWorld && Flashback.getReplayServer() != null) {
                if (client.level == null) {
                    Flashback.getReplayServer().halt(false);
                } else {
                    client.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
                }
                client.disconnectWithProgressScreen();
            }
            session.restoreWorld.restore().run();
            Flashback.updateIsInReplay();
            Screen previousScreen = client.screen;
            release(client, session);
            if (client.getConnection() == session.listener && client.screen == previousScreen) {
                client.setScreen(new PauseScreen(true));
            }
            if (notice != null) {
                showNotice(client, notice);
            }
        } finally {
            restoring = false;
        }
    }

    private static void release(Minecraft client, ParkedWorld session) {
        Channel channel = session.channel;
        channel.eventLoop().submit(() -> {
            session.pauseReads();
            parked = null;
        }).syncUninterruptibly();
        try {
            PacketProcessor processor = client.packetProcessor();
            if (session.connection.isConnected() && session.connection.getPacketListener() == session.listener) {
                session.drainChat();
                for (Packet<?> packet : session.packets) {
                    schedule(processor, session.listener, packet);
                }
                processor.processQueuedPackets();
            }
            if (!session.connection.isConnected()) {
                session.connection.handleDisconnection();
            }
        } finally {
            channel.eventLoop().execute(() -> {
                if (session.restartReads && channel.isOpen()) {
                    channel.config().setAutoRead(true);
                }
            });
        }
    }

    private static void processParkedChat(Minecraft client, ParkedWorld session, boolean mirror) {
        if (!session.singleplayer || !session.connection.isConnected()) {
            return;
        }
        // Handle signed chat and its player-info updates with the original listener and acknowledgement state.
        // Its GUI keeps the history separately. The visiting world receives only the rendered messages.
        mirroredGui = mirror && syncChat && client.level != null ? client.gui : null;
        try {
            session.restoreWorld.withLiveChat().accept(session::drainChat);
        } finally {
            mirroredGui = null;
        }
    }

    private static boolean isChatPacket(Packet<?> packet) {
        return packet instanceof ClientboundPlayerInfoRemovePacket || packet instanceof ClientboundPlayerInfoUpdatePacket
            || packet instanceof ClientboundPlayerChatPacket || packet instanceof ClientboundSystemChatPacket
            || packet instanceof ClientboundDisguisedChatPacket || packet instanceof ClientboundDeleteChatPacket;
    }

    // The queue contains only packets decoded on the play connection owned by this listener.
    @SuppressWarnings("unchecked")
    private static void schedule(PacketProcessor processor, ClientPacketListener listener, Packet<?> packet) {
        processor.scheduleIfPossible(listener, (Packet<ClientPacketListener>) packet);
    }

    public static void close() {
        ParkedWorld session = parked;
        parked = null;
        if (session == null) {
            return;
        }
        session.connection.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
        if (session.server != null && !session.server.isShutdown()) {
            session.server.halt(true);
        }
    }

    private static void showNotice(Minecraft client, String key) {
        SystemToast.add(client.getToastManager(), SESSION_TOAST,
            Component.translatable("flashback_jmk.session.open"),
            Component.translatable("flashback_jmk.session." + key));
    }

    private static boolean requiresLiveClient(Packet<?> packet) {
        if (packet instanceof BundlePacket<?> bundle) {
            for (Packet<?> part : bundle.subPackets()) {
                if (requiresLiveClient(part)) {
                    return true;
                }
            }
        }
        return packet.isTerminal() || packet instanceof ClientboundDisconnectPacket
            || packet instanceof ClientboundTransferPacket || packet instanceof ClientboundCookieRequestPacket
            || packet instanceof ClientboundResourcePackPushPacket || packet instanceof ClientboundPlayerPositionPacket
            || packet instanceof ClientboundPlayerCombatKillPacket || packet instanceof ClientboundRespawnPacket;
    }

    private static long estimatedSize(Packet<?> packet) {
        if (packet instanceof BundlePacket<?> bundle) {
            long total = 0L;
            for (Packet<?> part : bundle.subPackets()) {
                total += estimatedSize(part);
            }
            return total;
        }
        if (packet instanceof ClientboundLevelChunkWithLightPacket chunk) {
            return 4096L + chunk.getChunkData().getReadBuffer().readableBytes() + estimatedLightSize(chunk.getLightData());
        }
        if (packet instanceof ClientboundLightUpdatePacket light) {
            return 1024L + estimatedLightSize(light.getLightData());
        }
        if (packet instanceof ClientboundCustomPayloadPacket) {
            return 256L * 1024;
        }
        // Fixed-size world updates can dominate the queue even while the player stands still.
        if (packet instanceof ClientboundMoveEntityPacket || packet instanceof ClientboundMoveVehiclePacket
                || packet instanceof ClientboundEntityPositionSyncPacket || packet instanceof ClientboundSetEntityMotionPacket
                || packet instanceof ClientboundRotateHeadPacket || packet instanceof ClientboundTeleportEntityPacket
                || packet instanceof ClientboundSetTimePacket) {
            return 256L;
        }
        return 4096L;
    }

    private static long estimatedLightSize(ClientboundLightUpdatePacketData light) {
        return (light.getBlockUpdates().size() + light.getSkyUpdates().size()) * 2048L;
    }

    private static final class ParkedWorld {
        private final ClientPacketListener listener;
        private final Connection connection;
        private final Channel channel;
        private final IntegratedServer server;
        private final Deque<Packet<?>> packets = new ArrayDeque<>();
        private final ConcurrentLinkedQueue<Packet<?>> chatPackets = new ConcurrentLinkedQueue<>();
        private final boolean singleplayer;
        private ClientSessionAccess.DetachedWorld restoreWorld;
        private long estimatedBytes;
        private boolean restartReads;
        private volatile String returnReason;

        private ParkedWorld(ClientPacketListener listener, Connection connection, Channel channel, IntegratedServer server, boolean singleplayer) {
            this.listener = listener;
            this.connection = connection;
            this.channel = channel;
            this.server = server;
            this.singleplayer = singleplayer;
        }

        private void enqueuePacket(Packet<?> packet) {
            if (this.singleplayer && this.returnReason == null) {
                if (packet instanceof BundlePacket<?> bundle && !requiresLiveClient(bundle)) {
                    for (Packet<?> part : bundle.subPackets()) {
                        this.enqueuePacket(part);
                    }
                    return;
                }
                if (isChatPacket(packet)) {
                    this.chatPackets.add(packet);
                    return;
                }
            }
            this.packets.addLast(packet);
            if (this.returnReason != null) {
                return;
            }
            this.estimatedBytes += estimatedSize(packet);
            if (requiresLiveClient(packet)) {
                this.returnReason = "server_update";
            } else if (this.packets.size() >= MAX_QUEUED_PACKETS || this.estimatedBytes >= MAX_ESTIMATED_BYTES) {
                this.returnReason = "buffer_limit";
            }
            if (this.returnReason != null) {
                this.pauseReads();
            }
        }

        private void drainChat() {
            Packet<?> packet;
            while (this.connection.isConnected() && (packet = this.chatPackets.poll()) != null) {
                handleChatPacket(this.listener, packet);
            }
        }

        @SuppressWarnings("unchecked")
        private static void handleChatPacket(ClientPacketListener listener, Packet<?> packet) {
            ((Packet<ClientPacketListener>) packet).handle(listener);
        }

        private void pauseReads() {
            if (this.channel.config().isAutoRead()) {
                this.restartReads = true;
                this.channel.config().setAutoRead(false);
            }
        }
    }
}
