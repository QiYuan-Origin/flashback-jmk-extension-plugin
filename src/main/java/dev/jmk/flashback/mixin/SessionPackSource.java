package dev.jmk.flashback.mixin;

import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.server.packs.repository.PackSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DownloadedPackSource.class)
public interface SessionPackSource {
    @Accessor("manager")
    ServerPackManager jmk$getPackManager();

    @Accessor("packType")
    PackSource jmk$getPackType();

    @Accessor("packType")
    void jmk$setPackType(PackSource type);

    @Accessor("packFeedback")
    PackLoadFeedback jmk$getPackFeedback();

    @Accessor("packFeedback")
    void jmk$setPackFeedback(PackLoadFeedback feedback);
}
