package daunleak.base.screen.csgui;

import daunleak.base.theme.Theme;
import daunleak.base.theme.ThemeColor;
import daunleak.base.theme.ThemeManager;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class CsThemeRenderer {

    private static final Identifier THEME_FRAME = Identifier.fromNamespaceAndPath("client", "textures/frame/rectthemegui.png");

    private final Map<String, Animation> themeHoverAnims = new HashMap<>();

    private Animation getHoverAnim(String key) {
        return themeHoverAnims.computeIfAbsent(key, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    public void render(GuiGraphicsExtractor context, float startX, float startY, float width, float height,
                       float scrollOffset, String searchQuery,
                       double mouseX, double mouseY, float delta, float globalAlpha, float scale) {

        int hudColor = ThemeColor.getHudColor(globalAlpha);
        List<Theme> themes = ThemeManager.get().getThemes();

        // Top bar with Title and Open Folder button
        float topH = 16.0f * scale;
        Fonts.sf_bold.draw("Список тем", startX + 4.0f * scale, startY + 4.0f * scale, 5.2f * scale, ColorUtil.getColor(240, 238, 250, (int) (globalAlpha * 255)));

        float folderBtnW = 60.0f * scale;
        float folderBtnH = 12.0f * scale;
        float folderBtnX = startX + width - folderBtnW - 4.0f * scale;
        float folderBtnY = startY + 2.0f * scale;
        boolean isFolderHover = MathUtil.isHovered((float) mouseX, (float) mouseY, folderBtnX, folderBtnY, folderBtnW, folderBtnH);

        RenderUtil.Render2D.rect(folderBtnX, folderBtnY, folderBtnW, folderBtnH,
                ColorUtil.getColor(28 + (isFolderHover ? 8 : 0), 27, 36, (int) (globalAlpha * 255)), 3.0f * scale);
        RenderUtil.Render2D.outline(folderBtnX, folderBtnY, folderBtnW, folderBtnH, 0.4f * scale,
                ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 3.0f * scale);
        Fonts.gt_regular.drawCentered("📁 Папка с темами", folderBtnX + folderBtnW / 2.0f, folderBtnY + 2.5f * scale, 4.2f * scale,
                ColorUtil.getColor(200, 198, 215, (int) (globalAlpha * 255)));

        float listY = startY + topH + 4.0f * scale;
        float listH = height - topH - 4.0f * scale;

        int columns = 3;
        float spacing = 6.0f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float itemH = 22.0f * scale;

        Scissor.enable(startX - 2.0f * scale, listY, width + 4.0f * scale, listH, 2);

        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = listY - scrollOffset;
        }

        for (Theme t : themes) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) targetCol = i;
            }

            float itemX = startX + targetCol * (colWidth + spacing);
            float itemCurrentY = colY[targetCol];

            if (itemCurrentY + itemH >= listY - 10.0f * scale && itemCurrentY <= listY + listH + 10.0f * scale) {
                renderThemeCard(t, itemX, itemCurrentY, colWidth, itemH, (float) mouseX, (float) mouseY, globalAlpha, scale, hudColor);
            }

            colY[targetCol] += itemH + spacing;
        }

        Scissor.disable();
    }

    private void renderThemeCard(Theme t, float x, float y, float w, float h,
                                 float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        boolean isSelected = (t == ThemeManager.get().getActive());
        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x, y, w, h);
        float radius = 5.5f * scale;

        Animation hoverAnim = getHoverAnim(t.name);
        hoverAnim.setDirection((isHover || isSelected) ? Direction.FORWARDS : Direction.BACKWARDS);
        float hp = hoverAnim.getOutput();

        int themeAccent = t.get(Theme.ACCENT);

        // Base card background
        int cardBg = ColorUtil.getColor(20 + (int) (6 * hp), 19 + (int) (5 * hp), 26 + (int) (7 * hp), (int) (globalAlpha * 240));
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, radius);

        // Render theme frame with wing tinted with the theme color
        float frameAlpha = isSelected ? 1.0f : (0.5f + 0.5f * hp);
        RenderUtil.Images.texture(THEME_FRAME, x, y, w, h, ColorUtil.multAlpha(themeAccent, globalAlpha * frameAlpha));

        if (isSelected) {
            RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.multAlpha(themeAccent, globalAlpha * 0.25f), radius, 6, 1);
        }

        // Theme color swatch circle
        float dotSize = 8.5f * scale;
        float dotX = x + 7.0f * scale;
        float dotY = y + (h - dotSize) / 2.0f;
        RenderUtil.Render2D.glow(dotX - 1.0f * scale, dotY - 1.0f * scale, dotSize + 2.0f * scale, dotSize + 2.0f * scale,
                ColorUtil.multAlpha(themeAccent, globalAlpha * 0.35f), dotSize / 2.0f, 6, 1);
        RenderUtil.Render2D.rect(dotX, dotY, dotSize, dotSize, ColorUtil.multAlpha(themeAccent, globalAlpha), dotSize / 2.0f);

        // Theme Name
        int textCol = isSelected
                ? ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255))
                : ColorUtil.getColor(200 + (int) (35 * hp), 198 + (int) (35 * hp), 215 + (int) (35 * hp), (int) (globalAlpha * 240));
        float textX = dotX + dotSize + 6.0f * scale;
        float maxTextW = w - (textX - x) - (isSelected ? 18.0f * scale : 8.0f * scale);
        Fonts.sf_bold.drawFadingText(t.name, textX, y + (h - Fonts.sf_bold.getHeight(4.8f * scale)) / 2.0f + 0.1f * scale, maxTextW, textCol, 4.8f * scale);

        // Active Checkmark icon
        if (isSelected) {
            float checkSize = 7.0f * scale;
            float checkX = x + w - checkSize - 6.0f * scale;
            float checkY = y + (h - checkSize) / 2.0f;
            drawCheckmark(checkX, checkY, checkSize, scale, ColorUtil.multAlpha(themeAccent, globalAlpha));
        }
    }

    public float getTotalContentHeight(float scale) {
        int count = ThemeManager.get().getThemes().size();
        int rows = (int) Math.ceil((double) count / 3);
        float itemH = 22.0f * scale;
        float spacing = 6.0f * scale;
        return rows * (itemH + spacing) + 30.0f * scale;
    }

    public boolean mouseClicked(float mouseX, float mouseY, int button, float startX, float startY, float width, float height,
                                float scrollOffset, float scale) {
        float topH = 16.0f * scale;
        float folderBtnW = 60.0f * scale;
        float folderBtnH = 12.0f * scale;
        float folderBtnX = startX + width - folderBtnW - 4.0f * scale;
        float folderBtnY = startY + 2.0f * scale;

        if (MathUtil.isHovered(mouseX, mouseY, folderBtnX, folderBtnY, folderBtnW, folderBtnH)) {
            ThemeManager.get().openFolder();
            GuiSounds.button();
            return true;
        }

        float listY = startY + topH + 4.0f * scale;
        float listH = height - topH - 4.0f * scale;

        if (!MathUtil.isHovered(mouseX, mouseY, startX, listY, width, listH)) return false;

        List<Theme> themes = ThemeManager.get().getThemes();
        int columns = 3;
        float spacing = 6.0f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float itemH = 22.0f * scale;

        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = listY - scrollOffset;
        }

        for (Theme t : themes) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) targetCol = i;
            }

            float itemX = startX + targetCol * (colWidth + spacing);
            float itemCurrentY = colY[targetCol];

            if (MathUtil.isHovered(mouseX, mouseY, itemX, itemCurrentY, colWidth, itemH)) {
                ThemeManager.get().setActive(t);
                GuiSounds.toggle(true);
                return true;
            }

            colY[targetCol] += itemH + spacing;
        }

        return false;
    }

    private static void drawCheckmark(float boxX, float boxY, float boxSize, float scale, int color) {
        float t = 0.8f * scale;
        float x1 = boxX + boxSize * 0.22f;
        float y1 = boxY + boxSize * 0.52f;
        float x2 = boxX + boxSize * 0.44f;
        float y2 = boxY + boxSize * 0.74f;
        float x3 = boxX + boxSize * 0.78f;
        float y3 = boxY + boxSize * 0.26f;

        drawLine(x1, y1, x2, y2, t, color);
        drawLine(x2, y2, x3, y3, t, color);
    }

    private static void drawLine(float x1, float y1, float x2, float y2, float thickness, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= 0.001f) return;
        int steps = Math.max(2, (int) Math.ceil(dist / Math.max(0.5f, thickness * 0.8f)));
        float rad = thickness / 2.0f;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            RenderUtil.Render2D.rect(x1 + dx * t - rad, y1 + dy * t - rad, thickness, thickness, color, rad);
        }
    }
}
