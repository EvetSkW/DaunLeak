package daunleak.base.screen;

import daunleak.base.theme.Theme;
import daunleak.base.theme.ThemeColor;
import daunleak.base.theme.ThemeManager;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import org.joml.Vector4f;

import java.awt.Color;
import java.util.HashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ThemesPanel {

    private final Vector4f bounds = new Vector4f(0.0f, 0.0f, 105.0f, 295.0f);
    private float scrollTarget = 0;
    private float scrollCurrent = 0;
    private float maxScroll = 0;

    private int activeColorIndex = -1;
    private float pickerHue = 0.75f;
    private float pickerSat = 0.6f;
    private float pickerBri = 0.95f;
    private float pickerAlpha = 1.0f;
    private boolean draggingSatBri = false;
    private boolean draggingHue = false;
    private boolean draggingAlpha = false;

    private final HashMap<String, Animation> anims = new HashMap<>();

    public Vector4f getBounds() {
        return bounds;
    }

    private Animation getAnim(String key) {
        return anims.computeIfAbsent(key, k -> new EaseInOutQuad(220, 1, Direction.BACKWARDS));
    }

    public void render(GuiGraphicsExtractor context, double mouseX, double mouseY, float delta, float globalAlpha) {
        float scale = MenuScreen.S;
        float x = bounds.x;
        float y = bounds.y;
        float w = bounds.z;
        float h = bounds.w;

        Theme activeTheme = ThemeManager.get().getActive();
        int hudColor = ThemeColor.getHudColor(globalAlpha);
        float panelRadius = 7.0f * scale;

        int panelBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * globalAlpha);
        RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.getColor(0, 0.18f * globalAlpha), panelRadius, 12, 1);
        RenderUtil.Blur.blur(x, y, w, h, 1.0f * globalAlpha, panelRadius, panelBg);
        RenderUtil.Render2D.rect(x, y, w, h, panelBg, panelRadius);
        RenderUtil.Render2D.outline(x, y, w, h, 0.5f * scale, ThemeColor.getHudOutline(globalAlpha * 0.35f), panelRadius);

        float headerBoxX = x + 5.0f * scale;
        float headerBoxY = y + 5.0f * scale;
        float headerBoxW = w - 10.0f * scale;
        float headerBoxH = 18.0f * scale;
        float headerCenterY = headerBoxY + (headerBoxH / 2.0f);

        String icon = "T";
        Font iconFont = Fonts.clickgui;
        float iconSize = 9.0f * scale;
        float iconX = headerBoxX + 4.0f * scale;

        iconFont.draw(
                icon,
                iconX,
                headerCenterY - iconFont.getHeight(iconSize) / 2.0f + 0.4f * scale,
                iconSize,
                hudColor
        );

        float titleX = iconX + iconFont.getWidth(icon, iconSize) + 4.0f * scale;
        int titleColor = hudColor;
        Fonts.gt_regular.draw(
                "Themes",
                titleX,
                headerCenterY - Fonts.gt_regular.getHeight(6.2f * scale) / 2.0f + 0.3f * scale,
                6.2f * scale,
                titleColor
        );

        String countStr = String.valueOf(ThemeManager.get().getThemes().size());
        float countW = Fonts.gt_regular.getWidth(countStr, 4.8f * scale);
        float countX = (headerBoxX + headerBoxW) - 4.0f * scale - countW;
        int countColor = ColorUtil.multAlpha(ThemeColor.getHudText(), globalAlpha * 0.45f);
        Fonts.gt_regular.draw(
                countStr,
                countX,
                headerCenterY - Fonts.gt_regular.getHeight(4.8f * scale) / 2.0f + 0.3f * scale,
                4.8f * scale,
                countColor
        );

        float contentStartY = y + 26.0f * scale;
        float contentH = h - 33.0f * scale;
        float contentBottom = contentStartY + contentH;

        if (Float.isNaN(scrollCurrent) || Float.isInfinite(scrollCurrent)) scrollCurrent = 0;
        if (Float.isNaN(scrollTarget) || Float.isInfinite(scrollTarget)) scrollTarget = 0;
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        scrollCurrent += (scrollTarget - scrollCurrent) * 0.25f;
        if (Math.abs(scrollTarget - scrollCurrent) < 0.05f) {
            scrollCurrent = scrollTarget;
        }

        Scissor.enable(x + 2.0f * scale, contentStartY, w - 4.0f * scale, contentH, 2);

        float curY = contentStartY - scrollCurrent;
        float pad = 5.5f * scale;
        float itemW = w - pad * 2.0f;
        float itemX = x + pad;

        curY = renderSectionTitle("ТЕМЫ", itemX, curY, scale, globalAlpha);

        for (Theme theme : ThemeManager.get().getThemes()) {
            boolean isCurrent = (theme == activeTheme);
            float rowH = 12.5f * scale;

            boolean isHover = MathUtil.isHovered((float) mouseX, (float) mouseY, itemX, curY, itemW, rowH)
                    && curY >= contentStartY - rowH && curY <= contentBottom;

            Animation hoverAnim = getAnim("themeRow:" + theme.name);
            hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
            float hProgress = hoverAnim.getOutput();

            int baseRowBg = isCurrent
                    ? ColorUtil.getColor(34, 33, 46, (int) (globalAlpha * 255))
                    : ColorUtil.getColor(24 + (int) (8 * hProgress), 23 + (int) (8 * hProgress), 32 + (int) (10 * hProgress), (int) (globalAlpha * 230));

            float rowRadius = 5.5f * scale;
            RenderUtil.Render2D.rect(itemX, curY, itemW, rowH, baseRowBg, rowRadius);
            if (isCurrent) {
                RenderUtil.Render2D.outline(itemX, curY, itemW, rowH, 0.5f * scale, ThemeColor.getHudOutline(globalAlpha * 0.55f), rowRadius);
            }

            float dotSize = 3.6f * scale;
            float dotX = itemX + 4.0f * scale;
            float dotY = curY + (rowH - dotSize) / 2.0f;
            RenderUtil.Render2D.rect(dotX, dotY, dotSize, dotSize, ColorUtil.multAlpha(theme.get(Theme.ACCENT), globalAlpha), dotSize / 2.0f);

            float nameX = dotX + dotSize + 4.0f * scale;
            float rightAreaW = isCurrent ? (theme.builtin ? 0 : 14.0f * scale) : 22.0f * scale;
            float maxNameW = itemW - (nameX - itemX) - rightAreaW - 2.5f * scale;

            int nameColor = isCurrent ? ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)) : ColorUtil.multAlpha(ThemeColor.getHudText(), globalAlpha * 0.75f);
            Fonts.gt_regular.drawFadingText(theme.name, nameX, curY + 2.2f * scale, maxNameW, nameColor, 5.0f * scale);

            if (!isCurrent) {
                String copyText = "копия";
                float copyW = Fonts.gt_regular.getWidth(copyText, 4.2f * scale);
                float copyX = itemX + itemW - copyW - 4.0f * scale;
                Fonts.gt_regular.draw(copyText, copyX, curY + 2.6f * scale, 4.2f * scale, ColorUtil.multAlpha(ThemeColor.getHudText(), globalAlpha * 0.60f));
            } else if (!theme.builtin) {
                float delX = itemX + itemW - 9.0f * scale;
                Fonts.gt_regular.draw("✕", delX, curY + 2.2f * scale, 4.8f * scale, ColorUtil.getColor(200, 100, 110, (int) (globalAlpha * 230)));
            }

            curY += rowH + 1.8f * scale;
        }

        float btnH = 11.0f * scale;
        float btnW = (itemW - 2.5f * scale) / 2.0f;
        float btnRadius = btnH / 2.0f;

        boolean hoverNew = MathUtil.isHovered((float) mouseX, (float) mouseY, itemX, curY, btnW, btnH);
        int newBg = hoverNew ? ColorUtil.getColor(38, 37, 50, (int) (globalAlpha * 255)) : ColorUtil.getColor(28, 27, 38, (int) (globalAlpha * 230));
        RenderUtil.Render2D.rect(itemX, curY, btnW, btnH, newBg, btnRadius);
        RenderUtil.Render2D.outline(itemX, curY, btnW, btnH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * (hoverNew ? 0.45f : 0.2f)), btnRadius);
        Fonts.gt_regular.drawCentered("+ Новая", itemX + btnW / 2.0f, curY + 2.0f * scale, 4.6f * scale, ThemeColor.getHudText(globalAlpha));

        float folderX = itemX + btnW + 2.5f * scale;
        boolean hoverFolder = MathUtil.isHovered((float) mouseX, (float) mouseY, folderX, curY, btnW, btnH);
        int folderBg = hoverFolder ? ColorUtil.getColor(38, 37, 50, (int) (globalAlpha * 255)) : ColorUtil.getColor(28, 27, 38, (int) (globalAlpha * 230));
        RenderUtil.Render2D.rect(folderX, curY, btnW, btnH, folderBg, btnRadius);
        RenderUtil.Render2D.outline(folderX, curY, btnW, btnH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * (hoverFolder ? 0.45f : 0.2f)), btnRadius);
        Fonts.gt_regular.drawCentered("Папка", folderX + btnW / 2.0f, curY + 2.0f * scale, 4.6f * scale, ThemeColor.getHudText(globalAlpha));

        curY += btnH + 4.0f * scale;

        curY = renderSectionTitle("ОСНОВНОЕ", itemX, curY, scale, globalAlpha);
        curY = renderColorRow("Акцент темы", Theme.ACCENT, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderRainbowRow("Радуга", Theme.RAINBOW, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);

        curY = renderSectionTitle("ИНТЕРФЕЙС", itemX, curY, scale, globalAlpha);
        curY = renderColorRow("Акцент меню", Theme.MENU_ACCENT_1, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Акцент меню 2", Theme.MENU_ACCENT_2, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Акцент плашек", Theme.PANEL_ACCENT, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Фон плашек", Theme.PANEL_BG, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Стекло", Theme.GLASS, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Обводка стекла", Theme.GLASS_OUTLINE, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);

        curY = renderSectionTitle("ХУД", itemX, curY, scale, globalAlpha);
        curY = renderColorRow("Акцент худа", Theme.HUD_ACCENT, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Фон худа", Theme.HUD_BG, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Текст худа", Theme.HUD_TEXT, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);
        curY = renderColorRow("Обводка худа", Theme.HUD_OUTLINE, activeTheme, itemX, curY, itemW, scale, globalAlpha, mouseX, mouseY);

        float totalContentHeight = (curY + scrollCurrent) - contentStartY;
        maxScroll = Math.max(0, totalContentHeight - contentH);

        Scissor.disable();

        if (activeColorIndex != -1) {
            renderColorPickerModal(x, y, w, h, scale, globalAlpha, mouseX, mouseY, activeTheme);
        }
    }

    private float renderSectionTitle(String title, float x, float y, float scale, float globalAlpha) {
        y += 2.0f * scale;
        Fonts.gt_regular.draw(title, x + 1.0f * scale, y, 4.8f * scale, ThemeColor.getHudColor(globalAlpha * 0.85f));
        return y + 7.0f * scale;
    }

    private float renderColorRow(String title, int colorIndex, Theme theme, float x, float y, float w, float scale, float globalAlpha, double mouseX, double mouseY) {
        float rowH = 12.0f * scale;
        float maxTitleW = w - 16.0f * scale;

        Fonts.gt_regular.drawFadingText(title, x + 1.0f * scale, y + 0.8f * scale, maxTitleW, ThemeColor.getHudText(globalAlpha), 5.6f * scale);

        float dotSize = 6.5f * scale;
        float dotX = x + w - dotSize - 1.0f * scale;
        float dotY = y + (rowH - dotSize) / 2.0f;

        int col = theme.get(colorIndex);
        RenderUtil.Render2D.rect(dotX, dotY, dotSize, dotSize, ColorUtil.multAlpha(col, globalAlpha), dotSize / 2.0f);
        RenderUtil.Render2D.outline(dotX, dotY, dotSize, dotSize, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * 0.4f), dotSize / 2.0f);

        return y + rowH + 1.2f * scale;
    }

    private float renderRainbowRow(String title, int boolIndex, Theme theme, float x, float y, float w, float scale, float globalAlpha, double mouseX, double mouseY) {
        float rowH = 12.0f * scale;
        float maxTitleW = w - 20.0f * scale;

        Fonts.gt_regular.drawFadingText(title, x + 1.0f * scale, y + 0.8f * scale, maxTitleW, ThemeColor.getHudText(globalAlpha), 5.6f * scale);

        float swW = 11.5f * scale;
        float swH = 6.5f * scale;
        float swX = x + w - swW - 1.0f * scale;
        float swY = y + (rowH - swH) / 2.0f;

        boolean isOn = theme.getBool(boolIndex);
        Animation toggleAnim = getAnim("rainbowToggle");
        toggleAnim.setDirection(isOn ? Direction.FORWARDS : Direction.BACKWARDS);
        float progress = toggleAnim.getOutput();

        int offBg = ColorUtil.getColor(30, 29, 38, (int) (globalAlpha * 240));
        int onBg = ColorUtil.multAlpha(ThemeColor.getHudColor(), globalAlpha);
        int trackBg = ColorUtil.overCol(offBg, onBg, progress);

        RenderUtil.Render2D.rect(swX, swY, swW, swH, trackBg, swH / 2.0f);
        RenderUtil.Render2D.outline(swX, swY, swW, swH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * 0.3f), swH / 2.0f);

        float knobSize = 4.2f * scale;
        float knobX = swX + 1.1f * scale + (swW - knobSize - 2.2f * scale) * progress;
        float knobY = swY + (swH - knobSize) / 2.0f;
        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), knobSize / 2.0f);

        return y + rowH + 1.2f * scale;
    }

    private void renderColorPickerModal(float panelX, float panelY, float panelW, float panelH, float scale, float globalAlpha, double mouseX, double mouseY, Theme theme) {
        float pickerW = 98.0f * scale;
        float pickerH = 90.0f * scale;
        float px = panelX + (panelW - pickerW) / 2.0f;
        float py = panelY + 36.0f * scale;

        RenderUtil.Render2D.glow(px, py, pickerW, pickerH, ColorUtil.getColor(0, (int) (globalAlpha * 0.25f * 255)), 5.0f * scale, 12, 1);
        RenderUtil.Blur.blur(px, py, pickerW, pickerH, globalAlpha, 5.0f * scale, ThemeColor.getHudBg(globalAlpha * 0.95f));
        RenderUtil.Render2D.rect(px, py, pickerW, pickerH, ThemeColor.getHudBg(globalAlpha * 0.95f), 5.0f * scale);
        RenderUtil.Render2D.outline(px, py, pickerW, pickerH, 0.5f * scale, ThemeColor.getHudOutline(globalAlpha * 0.6f), 5.0f * scale);

        String title = (activeColorIndex >= 0 && activeColorIndex < Theme.COLOR_NAMES.length) ? Theme.COLOR_NAMES[activeColorIndex] : "Выбор цвета";
        Fonts.gt_regular.drawFadingText(title, px + 5.0f * scale, py + 3.5f * scale, pickerW - 18.0f * scale, ThemeColor.getHudText(globalAlpha), 5.4f * scale);
        Fonts.gt_regular.draw("✕", px + pickerW - 9.0f * scale, py + 3.2f * scale, 5.2f * scale, ColorUtil.getColor(200, 100, 110, (int) (globalAlpha * 240)));

        float boxX = px + 5.0f * scale;
        float boxY = py + 13.0f * scale;
        float boxW = pickerW - 10.0f * scale;
        float boxH = 38.0f * scale;

        int baseHueCol = Color.HSBtoRGB(pickerHue, 1.0f, 1.0f);
        RenderUtil.Render2D.rect(boxX, boxY, boxW, boxH, baseHueCol, 3.0f * scale);

        for (int i = 0; i < 8; i++) {
            float f = i / 8.0f;
            int blackAlpha = (int) (f * 255);
            RenderUtil.Render2D.rect(boxX, boxY + boxH * f, boxW, boxH / 8.0f + 0.5f, ColorUtil.getColor(0, 0, 0, (int) (blackAlpha * 0.9f * globalAlpha)), 0);
        }

        float cursorX = boxX + boxW * pickerSat;
        float cursorY = boxY + boxH * (1.0f - pickerBri);
        RenderUtil.Render2D.rect(cursorX - 2.0f * scale, cursorY - 2.0f * scale, 4.0f * scale, 4.0f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), 2.0f * scale);
        RenderUtil.Render2D.outline(cursorX - 2.0f * scale, cursorY - 2.0f * scale, 4.0f * scale, 4.0f * scale, 0.4f * scale, ColorUtil.getColor(0, 0, 0, (int) (globalAlpha * 200)), 2.0f * scale);

        float hueY = boxY + boxH + 4.0f * scale;
        float hueH = 4.5f * scale;
        for (int i = 0; i < 16; i++) {
            float hf = i / 16.0f;
            int segCol = Color.HSBtoRGB(hf, 1.0f, 1.0f);
            RenderUtil.Render2D.rect(boxX + boxW * hf, hueY, boxW / 16.0f + 0.6f, hueH, ColorUtil.multAlpha(segCol, globalAlpha), 1.5f * scale);
        }
        float hueThumbX = boxX + boxW * pickerHue;
        RenderUtil.Render2D.rect(hueThumbX - 1.5f * scale, hueY - 0.5f * scale, 3.0f * scale, hueH + 1.0f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), 1.5f * scale);

        float swatchY = hueY + hueH + 4.0f * scale;
        int[] swatches = { 0xFF9B96F6, 0xFF5B8BFF, 0xFF46C9E5, 0xFF56E39F, 0xFFF5B73B, 0xFFFF9F43, 0xFFFF6B6B, 0xFFFF74B1, 0xFFB575FF, 0xFFFFFFFF };
        float swatchSize = (boxW - (swatches.length - 1) * 2.0f * scale) / swatches.length;

        for (int i = 0; i < swatches.length; i++) {
            float sx = boxX + i * (swatchSize + 2.0f * scale);
            RenderUtil.Render2D.rect(sx, swatchY, swatchSize, swatchSize, ColorUtil.multAlpha(swatches[i], globalAlpha), swatchSize / 2.0f);
        }

        int curRgb = Color.HSBtoRGB(pickerHue, pickerSat, pickerBri);
        int finalArgb = ((int) (pickerAlpha * 255) << 24) | (curRgb & 0xFFFFFF);
        theme.set(activeColorIndex, finalArgb);
    }

    public float getScale() {
        if (bounds.z > 0) {
            return bounds.z / 105.0f;
        }
        return MenuScreen.S;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float scale = getScale();
        float x = bounds.x;
        float y = bounds.y;
        float w = bounds.z;
        float h = bounds.w;

        Theme activeTheme = ThemeManager.get().getActive();

        if (activeColorIndex != -1) {
            float pickerW = 98.0f * scale;
            float pickerH = 90.0f * scale;
            float px = panelX(w, pickerW);
            float py = y + 36.0f * scale;

            if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, px + pickerW - 14.0f * scale, py + 1.0f * scale, 12.0f * scale, 12.0f * scale)) {
                activeColorIndex = -1;
                ThemeManager.get().saveActive();
                GuiSounds.picker(false);
                return true;
            }

            float boxX = px + 5.0f * scale;
            float boxY = py + 13.0f * scale;
            float boxW = pickerW - 10.0f * scale;
            float boxH = 38.0f * scale;

            if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, boxX, boxY, boxW, boxH)) {
                draggingSatBri = true;
                updateSatBri(mouseX, mouseY, boxX, boxY, boxW, boxH);
                return true;
            }

            float hueY = boxY + boxH + 4.0f * scale;
            float hueH = 4.5f * scale;
            if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, boxX, hueY - 2.0f * scale, boxW, hueH + 4.0f * scale)) {
                draggingHue = true;
                updateHue(mouseX, boxX, boxW);
                return true;
            }

            float swatchY = hueY + hueH + 4.0f * scale;
            int[] swatches = { 0xFF9B96F6, 0xFF5B8BFF, 0xFF46C9E5, 0xFF56E39F, 0xFFF5B73B, 0xFFFF9F43, 0xFFFF6B6B, 0xFFFF74B1, 0xFFB575FF, 0xFFFFFFFF };
            float swatchSize = (boxW - (swatches.length - 1) * 2.0f * scale) / swatches.length;

            for (int i = 0; i < swatches.length; i++) {
                float sx = boxX + i * (swatchSize + 2.0f * scale);
                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, sx, swatchY, swatchSize, swatchSize)) {
                    int col = swatches[i];
                    float[] hsb = Color.RGBtoHSB((col >> 16) & 0xFF, (col >> 8) & 0xFF, col & 0xFF, null);
                    pickerHue = hsb[0];
                    pickerSat = hsb[1];
                    pickerBri = hsb[2];
                    activeTheme.set(activeColorIndex, col);
                    ThemeManager.get().saveActive();
                    GuiSounds.button();
                    return true;
                }
            }

            if (!MathUtil.isHovered((float) mouseX, (float) mouseY, px, py, pickerW, pickerH)) {
                activeColorIndex = -1;
                ThemeManager.get().saveActive();
                return true;
            }
            return true;
        }

        if (!MathUtil.isHovered((float) mouseX, (float) mouseY, x, y, w, h)) {
            return false;
        }

        float contentStartY = y + 26.0f * scale;
        float contentH = h - 33.0f * scale;
        float contentBottom = contentStartY + contentH;

        if (mouseY < contentStartY || mouseY > contentBottom) {
            return false;
        }

        float curY = contentStartY - scrollCurrent;
        float pad = 5.5f * scale;
        float itemW = w - pad * 2.0f;
        float itemX = x + pad;

        curY += 9.0f * scale;

        int themeIndex = 0;
        int totalThemes = ThemeManager.get().getThemes().size();
        for (Theme theme : ThemeManager.get().getThemes()) {
            boolean isCurrent = (theme == activeTheme);
            float rowH = 12.5f * scale;

            if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, itemX, curY, itemW, rowH)
                    && curY + rowH >= contentStartY && curY <= contentBottom) {
                if (!isCurrent) {
                    float copyW = 22.0f * scale;
                    float copyX = itemX + itemW - copyW - 4.0f * scale;
                    if (mouseX >= copyX) {
                        ThemeManager.get().duplicateTheme(theme);
                        GuiSounds.button();
                    } else {
                        ThemeManager.get().setActive(theme);
                        GuiSounds.theme(themeIndex, totalThemes);
                    }
                } else if (!theme.builtin) {
                    float delX = itemX + itemW - 14.0f * scale;
                    if (mouseX >= delX) {
                        ThemeManager.get().deleteTheme(theme);
                        GuiSounds.button();
                    }
                }
                return true;
            }
            curY += rowH + 1.8f * scale;
            themeIndex++;
        }

        float btnH = 11.0f * scale;
        float btnW = (itemW - 2.5f * scale) / 2.0f;

        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, itemX, curY, btnW, btnH)
                && curY + btnH >= contentStartY && curY <= contentBottom) {
            ThemeManager.get().createTheme("Тема");
            GuiSounds.button();
            return true;
        }

        float folderX = itemX + btnW + 2.5f * scale;
        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, folderX, curY, btnW, btnH)
                && curY + btnH >= contentStartY && curY <= contentBottom) {
            ThemeManager.get().openFolder();
            GuiSounds.button();
            return true;
        }

        curY += btnH + 4.0f * scale;

        curY += 9.0f * scale;
        if (checkColorClick(itemX, curY, itemW, 12.0f * scale, Theme.ACCENT, mouseX, mouseY, button, activeTheme, contentStartY, contentBottom)) return true;
        curY += 12.0f * scale + 1.2f * scale;

        if (checkToggleClick(itemX, curY, itemW, 12.0f * scale, Theme.RAINBOW, mouseX, mouseY, button, activeTheme, contentStartY, contentBottom)) return true;
        curY += 12.0f * scale + 1.2f * scale;

        curY += 9.0f * scale;
        int[] interfaceIndices = { Theme.MENU_ACCENT_1, Theme.MENU_ACCENT_2, Theme.PANEL_ACCENT, Theme.PANEL_BG, Theme.GLASS, Theme.GLASS_OUTLINE };
        for (int idx : interfaceIndices) {
            if (checkColorClick(itemX, curY, itemW, 12.0f * scale, idx, mouseX, mouseY, button, activeTheme, contentStartY, contentBottom)) return true;
            curY += 12.0f * scale + 1.2f * scale;
        }

        curY += 9.0f * scale;
        int[] hudIndices = { Theme.HUD_ACCENT, Theme.HUD_BG, Theme.HUD_TEXT, Theme.HUD_OUTLINE };
        for (int idx : hudIndices) {
            if (checkColorClick(itemX, curY, itemW, 12.0f * scale, idx, mouseX, mouseY, button, activeTheme, contentStartY, contentBottom)) return true;
            curY += 12.0f * scale + 1.2f * scale;
        }

        return false;
    }

    private boolean checkColorClick(float x, float y, float w, float h, int colorIndex, double mouseX, double mouseY, int button, Theme theme, float startY, float bottomY) {
        if (y + h < startY || y > bottomY) return false;
        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, x, y, w, h)) {
            activeColorIndex = colorIndex;
            int col = theme.get(colorIndex);
            float[] hsb = Color.RGBtoHSB((col >> 16) & 0xFF, (col >> 8) & 0xFF, col & 0xFF, null);
            pickerHue = hsb[0];
            pickerSat = hsb[1];
            pickerBri = hsb[2];
            pickerAlpha = ((col >> 24) & 0xFF) / 255.0f;
            if (pickerAlpha == 0) pickerAlpha = 1.0f;
            GuiSounds.picker(true);
            return true;
        }
        return false;
    }

    private boolean checkToggleClick(float x, float y, float w, float h, int boolIndex, double mouseX, double mouseY, int button, Theme theme, float startY, float bottomY) {
        if (y + h < startY || y > bottomY) return false;
        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, x, y, w, h)) {
            theme.setBool(boolIndex, !theme.getBool(boolIndex));
            ThemeManager.get().saveActive();
            GuiSounds.toggle(theme.getBool(boolIndex));
            return true;
        }
        return false;
    }

    public void mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (draggingSatBri || draggingHue || draggingAlpha) {
                ThemeManager.get().saveActive();
            }
            draggingSatBri = false;
            draggingHue = false;
            draggingAlpha = false;
        }
    }

    public void mouseDragged(double mouseX, double mouseY, int button) {
        if (button == 0 && activeColorIndex != -1) {
            float scale = getScale();
            float pickerW = 98.0f * scale;
            float px = panelX(bounds.z, pickerW);
            float py = bounds.y + 36.0f * scale;
            float boxX = px + 5.0f * scale;
            float boxY = py + 13.0f * scale;
            float boxW = pickerW - 10.0f * scale;
            float boxH = 38.0f * scale;

            if (draggingSatBri) {
                updateSatBri(mouseX, mouseY, boxX, boxY, boxW, boxH);
            } else if (draggingHue) {
                updateHue(mouseX, boxX, boxW);
            }
        }
    }

    private void updateSatBri(double mouseX, double mouseY, float boxX, float boxY, float boxW, float boxH) {
        pickerSat = (float) MathHelperClamp((mouseX - boxX) / boxW, 0.0, 1.0);
        pickerBri = (float) MathHelperClamp(1.0 - (mouseY - boxY) / boxH, 0.0, 1.0);
        applyPickerColor();
    }

    private void updateHue(double mouseX, float boxX, float boxW) {
        pickerHue = (float) MathHelperClamp((mouseX - boxX) / boxW, 0.0, 1.0);
        applyPickerColor();
    }

    private void applyPickerColor() {
        if (activeColorIndex >= 0 && activeColorIndex < Theme.COLOR_COUNT) {
            int rgb = Color.HSBtoRGB(pickerHue, pickerSat, pickerBri) & 0xFFFFFF;
            int alphaInt = (int) (pickerAlpha * 255) & 0xFF;
            if (alphaInt == 0) alphaInt = 255;
            int fullCol = (alphaInt << 24) | rgb;
            ThemeManager.get().getActive().set(activeColorIndex, fullCol);
        }
    }

    private double MathHelperClamp(double v, double min, double max) {
        return v < min ? min : (v > max ? max : v);
    }

    private float panelX(float w, float pickerW) {
        return bounds.x + (w - pickerW) / 2.0f;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!MathUtil.isHovered((float) mouseX, (float) mouseY, bounds.x, bounds.y, bounds.z, bounds.w)) {
            return false;
        }
        float scale = getScale();
        scrollTarget -= (float) (amount * 18.0f * scale);
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        return true;
    }
}
