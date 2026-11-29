package dev.jmk.flashback.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemInHandRenderer.class)
public interface PlaybackHandRendererAccess {
    @Accessor("mainHandItem")
    void jmk$setMainHandItem(ItemStack stack);

    @Accessor("offHandItem")
    void jmk$setOffHandItem(ItemStack stack);
}
