package dev.jmk.flashback;

import com.moulberry.flashback.action.ActionRegistry;
import dev.jmk.flashback.playback.RecordedCameraAction;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;

public final class FlashbackJmk implements ClientModInitializer {
    private boolean repositoryNoticeShown;

    @Override
    public void onInitializeClient() {
        ActionRegistry.register(RecordedCameraAction.INSTANCE);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
            if (repositoryNoticeShown) {
                return;
            }

            var metadata = FabricLoader.getInstance().getModContainer("flashback-jmk-extension-plugin")
                    .orElseThrow().getMetadata();
            String version = metadata.getVersion().getFriendlyString();
            String repository = metadata.getContact().get("sources").orElseThrow();
            Component link = Component.literal(repository).withStyle(style -> style
                    .withColor(ChatFormatting.AQUA)
                    .withUnderlined(true)
                    .withClickEvent(new ClickEvent.OpenUrl(URI.create(repository))));
            client.gui.getChat().addMessage(Component.literal("Flashback jmk插件 " + version + " · GitHub 公开仓库 ")
                    .append(link));
            repositoryNoticeShown = true;
        }));
    }
}
