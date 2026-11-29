package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.minecraft.UserApiService;
import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.session.ClientSessionAccess;
import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, priority = 1100)
public abstract class SessionMinecraft implements ClientSessionAccess {
    @Shadow @Final public Options options;
    @Shadow @Final @Mutable public Gui gui;
    @Shadow @Final @Mutable private ChatListener chatListener;
    @Shadow @Final @Mutable private PlayerSocialManager playerSocialManager;
    @Shadow @Final private UserApiService userApiService;
    @Shadow private ReportingContext reportingContext;
    @Shadow private IntegratedServer singleplayerServer;
    @Shadow private boolean isLocalServer;
    @Shadow private volatile boolean pause;
    @Shadow public ClientLevel level;
    @Shadow public LocalPlayer player;
    @Shadow public MultiPlayerGameMode gameMode;
    @Shadow private Entity cameraEntity;
    @Shadow private Connection pendingConnection;

    @Shadow public abstract void setLevel(ClientLevel level);
    @Shadow public abstract void setCameraEntity(Entity entity);

    @Override
    public DetachedWorld jmk$detachWorld() {
        Minecraft client = (Minecraft) (Object) this;
        ClientLevel liveLevel = this.level;
        LocalPlayer livePlayer = this.player;
        MultiPlayerGameMode liveGameMode = this.gameMode;
        Entity liveCamera = this.cameraEntity;
        IntegratedServer liveServer = this.singleplayerServer;
        boolean wasLocal = this.isLocalServer;
        boolean wasPaused = this.pause;
        Gui liveGui = this.gui;
        ChatListener liveChat = this.chatListener;
        PlayerSocialManager liveSocial = this.playerSocialManager;
        ReportingContext liveReporting = this.reportingContext;
        int liveRenderDistance = ((SessionOptions) this.options).jmk$getServerRenderDistance();
        CameraType livePerspective = this.options.getCameraType();
        boolean liveHideGui = this.options.hideGui;

        this.gui = new Gui(client);
        this.chatListener = new ChatListener(client);
        this.playerSocialManager = new PlayerSocialManager(client, this.userApiService);
        this.singleplayerServer = null;
        this.isLocalServer = false;
        this.pause = false;
        this.player = null;
        this.gameMode = null;
        this.options.hideGui = false;
        this.setLevel(null);

        return new DetachedWorld(() -> {
            this.singleplayerServer = liveServer;
            this.isLocalServer = wasLocal;
            this.pause = wasPaused;
            this.gui = liveGui;
            this.chatListener = liveChat;
            this.playerSocialManager = liveSocial;
            this.reportingContext = liveReporting;
            this.gameMode = liveGameMode;
            this.player = livePlayer;
            this.options.hideGui = liveHideGui;
            this.options.setServerRenderDistance(liveRenderDistance);
            this.options.setCameraType(livePerspective);
            this.setLevel(liveLevel);
            this.setCameraEntity(liveCamera);
        }, task -> {
            Gui visitingGui = this.gui;
            ChatListener visitingChat = this.chatListener;
            PlayerSocialManager visitingSocial = this.playerSocialManager;
            ReportingContext visitingReporting = this.reportingContext;
            LocalPlayer visitingPlayer = this.player;
            this.gui = liveGui;
            this.chatListener = liveChat;
            this.playerSocialManager = liveSocial;
            this.reportingContext = liveReporting;
            this.player = livePlayer;
            try {
                task.run();
                liveChat.tick();
            } finally {
                this.gui = visitingGui;
                this.chatListener = visitingChat;
                this.playerSocialManager = visitingSocial;
                this.reportingContext = visitingReporting;
                this.player = visitingPlayer;
            }
        });
    }

    @Override
    public void jmk$closeLoadingConnection() {
        if (this.pendingConnection != null) {
            this.pendingConnection.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
            this.pendingConnection = null;
        }
    }

    @WrapMethod(method = "doWorldLoad")
    private void jmk$loadSingleplayerWithoutLeavingServer(LevelStorageSource.LevelStorageAccess storage,
            PackRepository packs, WorldStem stem, boolean newWorld, Operation<Void> original) {
        Minecraft client = (Minecraft) (Object) this;
        if (!ReplaySession.canVisitSingleplayer(client)) {
            original.call(storage, packs, stem, newWorld);
            return;
        }
        if (!ReplaySession.beginSingleplayer(client)) {
            client.getDownloadedPackSource().popPack(ReplaySession.VISITING_PACK_ID);
            try {
                stem.close();
            } finally {
                try {
                    storage.close();
                } catch (java.io.IOException error) {
                    Flashback.LOGGER.warn("Unable to close the cancelled singleplayer world", error);
                }
            }
            return;
        }
        boolean loaded = false;
        try {
            original.call(storage, packs, stem, newWorld);
            loaded = true;
        } catch (RuntimeException error) {
            Flashback.LOGGER.error("Unable to start the singleplayer world while connected to a server", error);
            if (this.singleplayerServer == null) {
                try {
                    stem.close();
                } finally {
                    try {
                        storage.close();
                    } catch (java.io.IOException closeError) {
                        error.addSuppressed(closeError);
                    }
                }
            }
        } finally {
            ReplaySession.finishSingleplayerLoad(client, loaded);
        }
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"), cancellable = true)
    private void jmk$skipOrdinaryDisconnectDuringSwap(Screen screen, boolean transferring, boolean stopSounds,
                                                       CallbackInfo callback) {
        if (ReplaySession.isStartingFromLive()) {
            callback.cancel();
        }
    }

    @Inject(method = "clearDownloadedResourcePacks", at = @At("HEAD"), cancellable = true)
    private void jmk$retainLiveResourcePacks(CallbackInfo callback) {
        if (ReplaySession.hasParkedWorld()) {
            callback.cancel();
        }
    }

    @Inject(method = "disconnectFromWorld", at = @At("HEAD"), cancellable = true)
    private void jmk$returnToLiveGame(Component reason, CallbackInfo callback) {
        if (ReplaySession.returnToLive()) {
            callback.cancel();
        }
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void jmk$maintainParkedConnection(boolean processTick, CallbackInfo callback) {
        if (processTick) {
            ReplaySession.tick();
        }
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void jmk$closeParkedConnection(CallbackInfo callback) {
        ReplaySession.close();
    }
}
