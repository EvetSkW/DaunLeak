package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import daunleak.base.Client;
import daunleak.base.module.impl.render.BetterMinecraft;
import daunleak.base.module.impl.utils.ChatHelper;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatHudMixin {

    @Unique
    private static long Exclusive$lastMessageTime = 0L;
    @Unique
    private static GuiMessage.Line Exclusive$currentRenderingLine = null;
    @Unique
    private static GuiGraphicsExtractor Exclusive$currentContext;

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("HEAD"))
    private void onAddMessage(Component message, MessageSignature signature, GuiMessageSource source, GuiMessageTag indicator, CallbackInfo ci) {
        Exclusive$lastMessageTime = System.currentTimeMillis();
    }

    @ModifyVariable(
            method = "lambda$extractRenderState$1",
            at = @At("HEAD"),
            ordinal = 2,
            argsOnly = true,
            require = 0
    )
    private static int onModifyChatWidth(
            int chatBottom,
            int entryHeight,
            int maxWidth,
            ChatComponent.ChatGraphicsAccess graphics,
            int originalMaxWidth,
            float backgroundOpacity,
            GuiMessage.Line line,
            int lineIndex,
            float alpha
    ) {
        Exclusive$currentRenderingLine = line;

        ChatHelper chatHelper = ChatHelper.get();
        if (chatHelper != null && chatHelper.isEnabled() && chatHelper.messageWidth.getValue() && line != null) {
            return Minecraft.getInstance().font.width(line.content()) - 4;
        }
        return maxWidth;
    }

    @WrapOperation(
            method = "lambda$extractRenderState$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;fill(IIIII)V"
            ),
            require = 0
    )
    private static void wrapChatBackgroundFill(ChatComponent.ChatGraphicsAccess graphics, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
        GuiGraphicsExtractor context = Exclusive$currentContext;
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.customChatBackground.getValue() && Exclusive$currentRenderingLine != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                String lineText = Exclusive$extractText(Exclusive$currentRenderingLine);
                String selfName = mc.player.getGameProfile().name();

                boolean isSelf = selfName != null && !selfName.isEmpty() && lineText.toLowerCase().contains(selfName.toLowerCase());
                boolean isFriend = false;
                if (Client.get() != null && Client.get().friendManager() != null) {
                    for (String friend : Client.get().friendManager().getFriends()) {
                        if (friend != null && !friend.isEmpty() && lineText.toLowerCase().contains(friend.toLowerCase())) {
                            isFriend = true;
                            break;
                        }
                    }
                }

                if (isSelf) {
                    int customColor = ColorUtil.multAlpha(ThemeColor.getAccent(), 0.45f);
                    context.fill(x1, y1, x2, y2, customColor);
                    context.fill(x1, y1, x1 + 1, y2, ThemeColor.getAccent());
                    return;
                } else if (isFriend) {
                    int customColor = ColorUtil.multAlpha(0xFF55FF55, 0.45f);
                    context.fill(x1, y1, x2, y2, customColor);
                    context.fill(x1, y1, x1 + 1, y2, 0xFF55FF55);
                    return;
                }
            }
        }
        original.call(graphics, x1, y1, x2, y2, color);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("HEAD"))
    private void onRenderHead(GuiGraphicsExtractor context, Font textRenderer, int currentTick, int mouseX, int mouseY, ChatComponent.DisplayMode displayMode, boolean animated, CallbackInfo ci) {
        Exclusive$currentContext = context;
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.chatAnimation.getValue()) {
            long elapsed = System.currentTimeMillis() - Exclusive$lastMessageTime;
            if (elapsed < 200L && elapsed >= 0L) {
                float progress = (float) elapsed / 200.0f;
                float slideOffset = (1.0f - progress) * 8.0f;
                context.pose().pushMatrix();
                context.pose().translate(0.0f, slideOffset);
            }
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("TAIL"))
    private void onRenderTail(GuiGraphicsExtractor context, Font textRenderer, int currentTick, int mouseX, int mouseY, ChatComponent.DisplayMode displayMode, boolean animated, CallbackInfo ci) {
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.chatAnimation.getValue()) {
            long elapsed = System.currentTimeMillis() - Exclusive$lastMessageTime;
            if (elapsed < 200L && elapsed >= 0L) {
                context.pose().popMatrix();
            }
        }
        Exclusive$currentContext = null;
    }

    @Unique
    private static String Exclusive$extractText(GuiMessage.Line line) {
        if (line == null || line.content() == null) return "";
        StringBuilder sb = new StringBuilder();
        line.content().accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }
}
