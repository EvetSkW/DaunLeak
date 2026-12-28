package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import daunleak.base.Client;
import daunleak.base.module.impl.render.BetterMinecraft;
import daunleak.base.module.impl.utils.ChatHelper;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {

    @Unique
    private static long Exclusive$lastMessageTime = 0L;
    @Unique
    private static ChatHudLine.Visible Exclusive$currentRenderingLine = null;

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("HEAD"))
    private void onAddMessage(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        Exclusive$lastMessageTime = System.currentTimeMillis();
    }

    @ModifyVariable(
            method = "method_75802",
            at = @At("HEAD"),
            ordinal = 2,
            argsOnly = true,
            require = 0
    )
    private static int onModifyChatWidth(
            int width,
            int y,
            int lineHeight,
            @Coerce Object backend,
            int origWidth,
            float opacity,
            ChatHudLine.Visible line,
            int lineIndex,
            float chatOpacity
    ) {
        Exclusive$currentRenderingLine = line;

        ChatHelper chatHelper = ChatHelper.get();
        if (chatHelper != null && chatHelper.isEnabled() && chatHelper.messageWidth.getValue() && line != null) {
            return MinecraftClient.getInstance().textRenderer.getWidth(line.content()) - 4;
        }
        return width;
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
            ),
            require = 0
    )
    private void wrapChatBackgroundFill(DrawContext context, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.customChatBackground.getValue() && Exclusive$currentRenderingLine != null) {
            MinecraftClient mc = MinecraftClient.getInstance();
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
        original.call(context, x1, y1, x2, y2, color);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void onRenderHead(DrawContext context, net.minecraft.client.font.TextRenderer textRenderer, int currentTick, int mouseX, int mouseY, boolean focused, boolean animated, CallbackInfo ci) {
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.chatAnimation.getValue()) {
            long elapsed = System.currentTimeMillis() - Exclusive$lastMessageTime;
            if (elapsed < 200L && elapsed >= 0L) {
                float progress = (float) elapsed / 200.0f;
                float slideOffset = (1.0f - progress) * 8.0f;
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(0.0f, slideOffset);
            }
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderTail(DrawContext context, net.minecraft.client.font.TextRenderer textRenderer, int currentTick, int mouseX, int mouseY, boolean focused, boolean animated, CallbackInfo ci) {
        BetterMinecraft bm = BetterMinecraft.get();
        if (bm != null && bm.isEnabled() && bm.chatAnimation.getValue()) {
            long elapsed = System.currentTimeMillis() - Exclusive$lastMessageTime;
            if (elapsed < 200L && elapsed >= 0L) {
                context.getMatrices().popMatrix();
            }
        }
    }

    @Unique
    private static String Exclusive$extractText(ChatHudLine.Visible line) {
        if (line == null || line.content() == null) return "";
        StringBuilder sb = new StringBuilder();
        line.content().accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }
}
