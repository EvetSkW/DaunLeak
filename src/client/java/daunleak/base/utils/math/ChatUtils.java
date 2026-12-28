package daunleak.base.utils.math;

import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import lombok.experimental.UtilityClass;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import java.awt.*;

@UtilityClass
public class ChatUtils implements IMinecraft {

    public void addChatMessage(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        if (!mc.isSameThread()) {
            mc.execute(() -> addChatMessage(text));
            return;
        }

        if (mc.gui == null || mc.gui.hud.getChat() == null) {
            System.out.println("[Exclusive] " + text);
            return;
        }

        Component message = Component.literal("").append(gradientText("Exclusive", new Color(ColorUtil.fade(90)),new Color(ColorUtil.fade(180))).copy().withStyle(ChatFormatting.BOLD)).append(Component.literal(" » ").withStyle(ChatFormatting.GRAY)).append(Component.literal(text).withStyle(ChatFormatting.WHITE));

        mc.gui.hud.getChat().addClientSystemMessage(message);
    }

    public void addChatMessageDev(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        if (!mc.isSameThread()) {
            mc.execute(() -> addChatMessageDev(text));
            return;
        }

        if (mc.gui == null || mc.gui.hud.getChat() == null) {
            System.out.println("[Exclusive] " + text);
            return;
        }

        Component message = Component.literal("").append(gradientText("Exclusive [Dev]", new Color(ColorUtil.fade(90)),new Color(ColorUtil.fade(180))).copy().withStyle(ChatFormatting.BOLD)).append(Component.literal(" » ").withStyle(ChatFormatting.GRAY)).append(Component.literal(text).withStyle(ChatFormatting.WHITE));

        mc.gui.hud.getChat().addClientSystemMessage(message);
    }

    public Component gradientText(String text, Color start, Color end) {
        Component result = Component.empty();
        int length = text.length();

        for (int i = 0; i < length; i++) {
            float ratio = i / (float) (length - 1);
            int r = (int) (start.getRed()   * (1 - ratio) + end.getRed()   * ratio);
            int g = (int) (start.getGreen() * (1 - ratio) + end.getGreen() * ratio);
            int b = (int) (start.getBlue()  * (1 - ratio) + end.getBlue()  * ratio);

            TextColor mcColor = TextColor.fromRgb((r << 16) | (g << 8) | b);

            Component charText = Component.literal(String.valueOf(text.charAt(i)))
                    .copy()
                    .withStyle(style -> style.withColor(mcColor));

            result = result.copy().append(charText);
        }
        return result;
    }

    public static Component solidText(String text, int color) {
        TextColor mcColor = TextColor.fromRgb(color);
        return Component.literal(text)
                .withStyle(style -> style.withColor(mcColor));
    }

}
