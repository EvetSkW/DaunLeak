package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

@ModuleInfo(
        name = "Better Minecraft",
        desc = "Улучшения интерфейса таба и чата",
        category = Category.RENDER
)
public class BetterMinecraft extends Module {

    public static BetterMinecraft get() {
        return Instance.get(BetterMinecraft.class);
    }

    public static BetterMinecraft getInstance() {
        return get();
    }

    public final BooleanSetting customTab = new BooleanSetting(this, "Показывать в табе", true);
    public final BooleanSetting customChatBackground = new BooleanSetting(this, "Задний фон в чате", true);
    public final BooleanSetting chatAnimation = new BooleanSetting(this, "Анимация чата", true);

    public boolean renderTabBackground(DrawContext context, int x1, int y1, int x2, int y2, PlayerListEntry entry) {
        if (!this.isEnabled() || !this.customTab.getValue()) {
            return false;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || entry == null || entry.getProfile() == null) {
            return false;
        }

        String entryName = entry.getProfile().name();
        boolean isSelf = mc.player.getName().getString().equalsIgnoreCase(entryName);
        boolean isFriend = Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(entryName);

        int bgColor;
        if (isSelf) {
            bgColor = ColorUtil.multAlpha(ThemeColor.getAccent(), 0.45f);
        } else if (isFriend) {
            bgColor = ColorUtil.multAlpha(0xFF55FF55, 0.45f);
        } else {
            bgColor = ColorUtil.getColor(20, 20, 25, 120);
        }

        context.fill(x1, y1, x2, y2, bgColor);

        if (isSelf) {
            context.fill(x1, y1, x1 + 1, y2, ThemeColor.getAccent());
        } else if (isFriend) {
            context.fill(x1, y1, x1 + 1, y2, 0xFF55FF55);
        }

        return true;
    }
}
