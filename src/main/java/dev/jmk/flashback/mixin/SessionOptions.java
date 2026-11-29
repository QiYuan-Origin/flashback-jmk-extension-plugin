package dev.jmk.flashback.mixin;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Options.class)
public interface SessionOptions {
    @Accessor("serverRenderDistance")
    int jmk$getServerRenderDistance();
}
