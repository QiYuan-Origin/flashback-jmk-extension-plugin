package dev.jmk.flashback.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Mixin(WorldOpenFlows.class)
abstract class SessionWorldPacks {
    @WrapMethod(method = "loadBundledResourcePack")
    private CompletableFuture<Void> jmk$preserveRemotePackSettings(DownloadedPackSource source,
            LevelStorageSource.LevelStorageAccess storage, Operation<CompletableFuture<Void>> original) {
        if (!ReplaySession.canVisitSingleplayer(Minecraft.getInstance())) {
            return original.call(source, storage);
        }
        var settings = (SessionPackSource) source;
        var manager = (SessionPackManager) settings.jmk$getPackManager();
        var type = settings.jmk$getPackType();
        var feedback = settings.jmk$getPackFeedback();
        var prompt = manager.jmk$getPromptStatus();
        Runnable restore = () -> {
            settings.jmk$setPackType(type);
            settings.jmk$setPackFeedback(feedback);
            manager.jmk$setPromptStatus(prompt);
        };
        try {
            return original.call(source, storage).whenComplete((result, error) -> restore.run());
        } catch (RuntimeException error) {
            restore.run();
            throw error;
        }
    }

    @ModifyArg(method = "loadBundledResourcePack", index = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/server/DownloadedPackSource;waitForPackFeedback(Ljava/util/UUID;)Ljava/util/concurrent/CompletableFuture;"))
    private UUID jmk$waitForVisitingWorldPack(UUID vanillaId) {
        return ReplaySession.canVisitSingleplayer(Minecraft.getInstance()) ? ReplaySession.VISITING_PACK_ID : vanillaId;
    }

    @ModifyArg(method = "loadBundledResourcePack", index = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/server/DownloadedPackSource;pushLocalPack(Ljava/util/UUID;Ljava/nio/file/Path;)V"))
    private UUID jmk$loadVisitingWorldPack(UUID vanillaId) {
        return ReplaySession.canVisitSingleplayer(Minecraft.getInstance()) ? ReplaySession.VISITING_PACK_ID : vanillaId;
    }

    @WrapOperation(method = {"method_57774", "method_57777"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/server/DownloadedPackSource;popAll()V"))
    private void jmk$cancelOnlyVisitingWorldPack(DownloadedPackSource source, Operation<Void> original) {
        if (ReplaySession.canVisitSingleplayer(Minecraft.getInstance())) {
            source.popPack(ReplaySession.VISITING_PACK_ID);
        } else {
            original.call(source);
        }
    }
}
