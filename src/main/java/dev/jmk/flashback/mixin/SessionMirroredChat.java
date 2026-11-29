package dev.jmk.flashback.mixin;

import dev.jmk.flashback.session.ReplaySession;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class SessionMirroredChat {
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At("TAIL"))
    private void jmk$mirrorChat(Component content, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
        Gui mirror = ReplaySession.mirroredGui();
        if (mirror != null && mirror.getChat() != (Object) this) {
            mirror.getChat().addMessage(content, signature, tag);
        }
    }

    @Inject(method = "deleteMessage", at = @At("TAIL"))
    private void jmk$mirrorChatDeletion(MessageSignature signature, CallbackInfo ci) {
        Gui mirror = ReplaySession.mirroredGui();
        if (mirror != null && mirror.getChat() != (Object) this) {
            mirror.getChat().deleteMessage(signature);
        }
    }

    @Inject(method = "logChatMessage", at = @At("HEAD"), cancellable = true)
    private void jmk$avoidDuplicateChatLog(GuiMessage message, CallbackInfo ci) {
        Gui mirror = ReplaySession.mirroredGui();
        if (mirror != null && mirror.getChat() == (Object) this) {
            ci.cancel();
        }
    }
}
