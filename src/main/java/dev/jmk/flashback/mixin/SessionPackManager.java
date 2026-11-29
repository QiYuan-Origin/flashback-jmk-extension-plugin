package dev.jmk.flashback.mixin;

import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPackManager.class)
public interface SessionPackManager {
    @Accessor("packPromptStatus")
    ServerPackManager.PackPromptStatus jmk$getPromptStatus();

    @Accessor("packPromptStatus")
    void jmk$setPromptStatus(ServerPackManager.PackPromptStatus value);
}
