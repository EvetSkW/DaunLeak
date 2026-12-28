package daunleak.base.display.interfaceimpl;

import daunleak.base.Client;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;

import java.util.List;
import net.minecraft.client.gui.screens.ChatScreen;

public class ArrayListHud implements element {

    private static float S = 1.0F;

    private static float getAlpha() {
        float opacity = ThemeColor.getOpacity();
        return opacity < 0.98f ? opacity : 0.98f;
    }

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {
        if (mc.player == null || mc.level == null) {
            return;
        }

        S = 1.0F;

        final float TEXT_SIZE = 7f * S;
        final float ROW_H = 12f * S;
        final float BAR_W = Math.max(1f, 1f * S);
        final float ROW_RADIUS = 4f * S;

        List<Module> activeModules = Client.get().moduleManager().values().stream()
                .filter(module -> module.getAnimation().getOutput() > 0 && module.getCategory() != Category.RENDER)
                .sorted((m1, m2) -> {
                    int width1 = (int) Fonts.gt_regular.getWidth(m1.getBigName(), TEXT_SIZE);
                    int width2 = (int) Fonts.gt_regular.getWidth(m2.getBigName(), TEXT_SIZE);
                    return Integer.compare(width2, width1);
                })
                .toList();

        boolean chatOpen = mc.gui.screen() instanceof ChatScreen;
        if (activeModules.isEmpty() && !chatOpen) {
            dragSetting.active = false;
            return;
        }

        dragSetting.active = true;

        float maxTextW = 0;
        for (Module module : activeModules) {
            maxTextW = Math.max(maxTextW, Fonts.gt_regular.getWidth(module.getBigName(), TEXT_SIZE));
        }

        float listW = maxTextW + 11f * S;
        float dragX = dragSetting.position.x;
        float dragY = dragSetting.position.y;

        float scaleFix = (float) mc.getWindow().getGuiScale();
        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        boolean rightSide = dragX + listW / 2F > screenWidth / 2F;

        float yOffset = dragY;

        for (Module module : activeModules) {
            module.animation15.setDirection(module.isEnabled() ? Direction.FORWARDS : Direction.BACKWARDS);

            String moduleName = module.getBigName();
            float textWidth = Fonts.gt_regular.getWidth(moduleName, TEXT_SIZE);
            float mAnim = module.animation15.getOutput();
            if (mAnim <= 0) {
                continue;
            }

            float xPosition = rightSide
                    ? dragX + listW - 5f * S - (textWidth + 4f * S) - 2f * S
                    : dragX + 7f * S + 2f * S;

            float rowW = textWidth + 8f * S;

            float aHud = 0.75F;
            int bg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * aHud * mAnim);
            RenderUtil.Render2D.glow(xPosition - 2f * S, yOffset - 1f * S, rowW, ROW_H, ColorUtil.getColor(0, 0.18F * mAnim), ROW_RADIUS, 12, 1);
            if (aHud > 0.01F) {
                RenderUtil.Blur.blur(xPosition - 2f * S, yOffset - 1f * S, rowW, ROW_H, mAnim, ROW_RADIUS, bg);
            }
            RenderUtil.Render2D.rect(xPosition - 2f * S, yOffset - 1f * S, rowW, ROW_H, bg, ROW_RADIUS);
            RenderUtil.Render2D.outline(xPosition - 2f * S, yOffset - 1f * S, rowW, ROW_H, 0.5F * S, ThemeColor.getHudOutline(0.35F * mAnim), ROW_RADIUS);

            Fonts.gt_regular.draw(moduleName, xPosition + 1.5F * S, yOffset + 0.5F * S, TEXT_SIZE, ThemeColor.getHudText(mAnim));

            yOffset += (ROW_H + 0.5F * S) * mAnim;
        }

        float listH = Math.max(yOffset - dragY, ROW_H);
        if (!activeModules.isEmpty()) {
            float barX = rightSide ? dragX + listW - 5f * S : dragX + 4f * S;

            RenderUtil.Render2D.rect(barX, dragY - 1f * S, BAR_W, listH, ThemeColor.getHudColor(), 3f * S);
        }

        dragSetting.size.set(listW, listH);
    }
}