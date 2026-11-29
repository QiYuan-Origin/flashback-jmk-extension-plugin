package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryRecording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMountScreenOpenPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class InventoryPacketMixin {
    @Inject(method = "handleTakeItemEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
        shift = At.Shift.AFTER))
    private void jmk$pickup(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.level != null && client.screen instanceof MenuAccess<?>
            && packet.getPlayerId() == client.player.getId() && client.level.getEntity(packet.getItemId()) instanceof ItemEntity item) {
            recording.registerPickup(client.screen, client.player.getInventory(), item.getItem(), packet.getAmount());
        }
    }

    @Inject(method = "handleMountScreenOpen", at = @At("RETURN"))
    private void jmk$mount(ClientboundMountScreenOpenPacket packet, CallbackInfo ci) {
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null) {
            recording.setMount(packet.getEntityId(), packet.getInventoryColumns());
        }
    }

    @Inject(method = {"handleContainerSetSlot", "handleContainerContent", "handleSetPlayerInventory", "handleSetCursorItem"}, at = @At("RETURN"))
    private void jmk$observeServerUpdate(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        InventoryRecording recording = InventoryRecording.current();
        if (recording != null && client.player != null && client.screen instanceof MenuAccess<?>) {
            recording.observe(client.screen, client.player.getInventory());
        }
    }
}
