package daunleak.base.mixin;

import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import daunleak.base.Client;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.List;

@Mixin(ChatScreen.class)
public class ChatScreenMixin {

    @Shadow
    protected TextFieldWidget chatField;

    @Unique private List<String> Exclusive$suggestions = Collections.emptyList();
    @Unique private int Exclusive$selected = 0;

    @Unique private int Exclusive$boxX, Exclusive$boxY, Exclusive$boxW, Exclusive$boxCount;
    @Unique private static final int Exclusive_LINE_H = 12;

    @Inject(method = "sendMessage", at = @At("HEAD"), cancellable = true)
    private void interceptMessage(String message, boolean addToHistory, CallbackInfo ci) {
        if (message.isEmpty()) return;

        char prefix = Client.get().commandManager().getPrefix();
        if (message.charAt(0) != prefix) return;

        MinecraftClient.getInstance().inGameHud.getChatHud().addToMessageHistory(message);

        ci.cancel();
        Client.get().commandManager().handleMessage(message);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void Exclusive$renderSuggestions(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Exclusive$boxCount = 0;

        String text = chatField.getText();
        char prefix = Client.get().commandManager().getPrefix();
        if (text.isEmpty() || text.charAt(0) != prefix) {
            Exclusive$suggestions = Collections.emptyList();
            return;
        }

        Exclusive$suggestions = Client.get().commandManager().getSuggestions(text);
        if (Exclusive$suggestions.isEmpty()) return;

        if (Exclusive$selected >= Exclusive$suggestions.size()) Exclusive$selected = 0;

        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int count = Math.min(Exclusive$suggestions.size(), 10);

        int width = 0;
        for (int i = 0; i < count; i++) {
            width = Math.max(width, tr.getWidth(Exclusive$suggestions.get(i)));
        }
        width += 6;

        int boxH = count * Exclusive_LINE_H;
        int x = chatField.getX() - 2;
        int y = chatField.getY() - boxH - 1;

        Exclusive$boxX = x;
        Exclusive$boxY = y;
        Exclusive$boxW = width;
        Exclusive$boxCount = count;

        context.fill(x, y, x + width, y + boxH, 0xE6000000);
        context.fill(x, y, x + width, y + 1, 0x40FFFFFF);

        for (int i = 0; i < count; i++) {
            int ly = y + i * Exclusive_LINE_H;
            boolean sel = i == Exclusive$selected;
            if (sel) context.fill(x, ly, x + width, ly + Exclusive_LINE_H, 0x55FFFFFF);
            context.drawText(tr, Exclusive$suggestions.get(i), x + 3, ly + 2,
                    sel ? 0xFFFFFF55 : 0xFFBBBBBB, false);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void Exclusive$keyPressed(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        if (Exclusive$suggestions.isEmpty()) return;
        int n = Exclusive$suggestions.size();

        switch (input.getKeycode()) {
            case GLFW.GLFW_KEY_TAB -> {
                Exclusive$apply(Exclusive$suggestions.get(Math.min(Exclusive$selected, n - 1)));
                cir.setReturnValue(true);
            }
            case GLFW.GLFW_KEY_UP -> {
                Exclusive$selected = (Exclusive$selected - 1 + n) % n;
                cir.setReturnValue(true);
            }
            case GLFW.GLFW_KEY_DOWN -> {
                Exclusive$selected = (Exclusive$selected + 1) % n;
                cir.setReturnValue(true);
            }
            default -> {}
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void Exclusive$mouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {

        int button = click.button();

        double mouseX = click.x();
        double mouseY = click.y();

        if (Exclusive$suggestions.isEmpty() || Exclusive$boxCount == 0 || button != 0) return;

        if (mouseX >= Exclusive$boxX && mouseX <= Exclusive$boxX + Exclusive$boxW
                && mouseY >= Exclusive$boxY && mouseY <= Exclusive$boxY + Exclusive$boxCount * Exclusive_LINE_H) {
            int idx = (int) ((mouseY - Exclusive$boxY) / Exclusive_LINE_H);
            if (idx >= 0 && idx < Exclusive$boxCount && idx < Exclusive$suggestions.size()) {
                Exclusive$apply(Exclusive$suggestions.get(idx));
                cir.setReturnValue(true);
            }
        }
    }

    @Unique
    private void Exclusive$apply(String suggestion) {
        chatField.setText(suggestion);
        chatField.setCursorToEnd(false);
        Exclusive$selected = 0;
    }
}
