package daunleak.base.screen;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.api.settings.impl.*;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.Keyboard;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class GUIPanel {

    private final Vector4f bounds = new Vector4f(0.0f, 0.0f, 105.0f, 295.0f);
    private final daunleak.base.utils.animation.Animation scrollAnimation = new daunleak.base.utils.animation.Animation();
    private final daunleak.base.utils.animation.Animation openAnimation = new daunleak.base.utils.animation.Animation();
    private final Category category;
    private List<Module> modules = new ArrayList<>();
    private Module hoveredModule;
    private Module lastHoveredModule = null;

    private float scrollTarget = 0;
    private float scrollCurrent = 0;
    private float maxScroll = 0;

    private final HashMap<String, Animation> moduleHoverAnims = new HashMap<>();
    private final HashMap<String, Animation> moduleExpandAnims = new HashMap<>();
    private final HashMap<String, Animation> moduleEnableAnims = new HashMap<>();
    private final IdentityHashMap<Setting<?>, HashMap<String, Animation>> settingIdentityAnims = new IdentityHashMap<>();

    private final HashMap<String, Animation> moduleOutlineAnims = new HashMap<>();

    private double lastMouseX = 0;
    private double lastMouseY = 0;

    public GUIPanel(Category category) {
        this.category = category;
        openAnimation.run(1, 0.25f, Easings.SINE_OUT);
    }

    public void setModules(List<Module> modules) {
        this.modules = modules;
    }

    public Vector4f getBounds() {
        return bounds;
    }

    public Category getCategory() {
        return category;
    }

    public List<Module> getModules() {
        return modules;
    }

    public Module getHoveredModule() {
        return hoveredModule;
    }

    public daunleak.base.utils.animation.Animation getScrollAnimation() {
        return scrollAnimation;
    }

    public daunleak.base.utils.animation.Animation getOpenAnimation() {
        return openAnimation;
    }

    private Animation getAnim(String key) {
        return moduleHoverAnims.computeIfAbsent(key, k -> new EaseInOutQuad(220, 1));
    }

    private Animation getSettingAnim(Setting<?> setting, String key) {
        return settingIdentityAnims.computeIfAbsent(setting, k -> new HashMap<>()).computeIfAbsent(key, k -> new EaseInOutQuad(220, 1));
    }

    private static void drawLine(float x1, float y1, float x2, float y2, float thickness, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= 0.001f) return;
        float stepSize = Math.max(0.08f, thickness * 0.12f);
        int steps = Math.max(10, (int) Math.ceil(dist / stepSize));
        float rad = thickness / 2.0f;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float px = x1 + dx * t;
            float py = y1 + dy * t;
            RenderUtil.Render2D.rect(px - rad, py - rad, thickness, thickness, color, rad);
        }
    }

    private static void drawCheckmark(float boxX, float boxY, float boxSize, float scale, int color) {
        float t = 0.72f * scale;
        float x1 = boxX + boxSize * 0.22f;
        float y1 = boxY + boxSize * 0.52f;
        float x2 = boxX + boxSize * 0.44f;
        float y2 = boxY + boxSize * 0.74f;
        float x3 = boxX + boxSize * 0.78f;
        float y3 = boxY + boxSize * 0.26f;

        drawLine(x1, y1, x2, y2, t, color);
        drawLine(x2, y2, x3, y3, t, color);
    }

    private static void drawCross(float boxX, float boxY, float boxSize, float scale, int color) {
        float t = 0.72f * scale;
        float pad = boxSize * 0.28f;
        float x1 = boxX + pad;
        float y1 = boxY + pad;
        float x2 = boxX + boxSize - pad;
        float y2 = boxY + boxSize - pad;

        drawLine(x1, y1, x2, y2, t, color);
        drawLine(x1, y2, x2, y1, t, color);
    }

    private static void drawCheckmarkCircle(float circleX, float circleY, float circleSize, float scale, float alpha) {
        int circleBg = ColorUtil.getColor(255, 255, 255, (int) (alpha * 255));
        RenderUtil.Render2D.rect(circleX, circleY, circleSize, circleSize, circleBg, circleSize / 2.0f);
        int checkCol = ColorUtil.replAlpha(ThemeColor.getHudColor(), alpha);
        drawCheckmark(circleX, circleY, circleSize, scale, checkCol);
    }

    public static float getModuleHeaderHeight(Module module, float moduleW, float scale) {
        float textX = 5.0f * scale;
        String desc = (module.getDesc() != null && !module.getDesc().trim().isEmpty()) ? module.getDesc() : "У модуля нету описания";
        float descFontSize = 4.0f * scale;
        float descW = moduleW - textX - 5.0f * scale;
        float descH = Fonts.gt_regular.getWrappedHeight(desc, descW, descFontSize);
        float titleAreaH = 12.0f * scale;
        return Math.max(22.0f * scale, titleAreaH + descH + 3.0f * scale);
    }

    public void render(GuiGraphicsExtractor context, double mouseX, double mouseY, float delta, float globalAlpha) {
        float scale = MenuScreen.S;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        openAnimation.update();
        float openProgress = (float) openAnimation.get();
        float alpha = globalAlpha * openProgress;

        int hudColor = ThemeColor.getHudColor(alpha);
        float panelRadius = 7.0f * scale;

        int panelBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * alpha);

        RenderUtil.Render2D.glow(bounds.x, bounds.y, bounds.z, bounds.w, ColorUtil.getColor(0, 0.18f * alpha), panelRadius, 12, 1);
        RenderUtil.Blur.blur(bounds.x, bounds.y, bounds.z, bounds.w, 1.0f * alpha, panelRadius, panelBg);
        RenderUtil.Render2D.rect(bounds.x, bounds.y, bounds.z, bounds.w, panelBg, panelRadius);

        int borderColor = ThemeColor.getHudOutline(alpha * 0.35f);
        RenderUtil.Render2D.outline(bounds.x, bounds.y, bounds.z, bounds.w, 0.5f * scale, borderColor, panelRadius);

        renderHeader(delta, alpha, scale, hudColor);

        renderModules(context, mouseX, mouseY, delta, alpha, scale, hudColor);
    }

    private void renderHeader(float delta, float globalAlpha, float scale, int hudColor) {

        float headerBoxX = bounds.x + 5.0f * scale;
        float headerBoxY = bounds.y + 5.0f * scale;
        float headerBoxW = bounds.z - 10.0f * scale;
        float headerBoxH = 18.0f * scale;

        float headerCenterY = headerBoxY + (headerBoxH / 2.0f);

        String icon = category.getIcon();
        Font iconFont = category.getIconFont();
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
                category.getName(),
                titleX,
                headerCenterY - Fonts.gt_regular.getHeight(6.2f * scale) / 2.0f + 0.3f * scale,
                6.2f * scale,
                titleColor
        );

        String countStr = String.valueOf(modules.size());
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
    }

    private void renderModules(GuiGraphicsExtractor context, double mouseX, double mouseY, float delta, float globalAlpha, float scale, int hudColor) {
        float listStartY = bounds.y + 26.0f * scale;
        float listHeight = bounds.w - 33.0f * scale;
        float listBottom = listStartY + listHeight;

        scrollCurrent += (scrollTarget - scrollCurrent) * 0.25f;

        float moduleY = listStartY - scrollCurrent;
        float moduleX = bounds.x + 5.0f * scale;
        float moduleW = bounds.z - 10.0f * scale;

        float contentHeight = 0;
        hoveredModule = null;

        Scissor.enable(bounds.x + 2.0f * scale, listStartY, bounds.z - 4.0f * scale, listHeight, 2);

        for (Module module : modules) {
            float headerH = getModuleHeaderHeight(module, moduleW, scale);

            Animation hoverAnim = getAnim(module.getName() + ":hover");
            Animation expandAnim = getAnim(module.getName() + ":expand");
            Animation enableAnim = getAnim(module.getName() + ":enable");

            boolean isHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, moduleX, moduleY, moduleW, headerH)
                    && moduleY >= listStartY && moduleY + headerH <= listBottom;

            hoverAnim.setDirection(isHovered ? Direction.FORWARDS : Direction.BACKWARDS);
            expandAnim.setDirection(module.isExpanded() ? Direction.FORWARDS : Direction.BACKWARDS);
            enableAnim.setDirection(module.isEnabled() ? Direction.FORWARDS : Direction.BACKWARDS);

            float hoverProgress = hoverAnim.getOutput();
            float expandProgress = expandAnim.getOutput();
            float enableProgress = enableAnim.getOutput();

            if (isHovered) {
                hoveredModule = module;
            }

            float settingsH = calculateSettingsHeight(module, scale);
            float totalCardH = headerH + (settingsH * expandProgress);

            // Всегда рисуем модуль, Scissor обрежет что нужно
            {

                int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * globalAlpha);
                float cardRadius = 7.0f * scale;

                RenderUtil.Render2D.glow(moduleX, moduleY, moduleW, totalCardH, ColorUtil.getColor(0, 0.18f * globalAlpha), cardRadius, 12, 1);

                RenderUtil.Blur.blur(moduleX, moduleY, moduleW, totalCardH, 1.0f * globalAlpha, cardRadius, cardBg);
                RenderUtil.Render2D.rect(moduleX, moduleY, moduleW, totalCardH, cardBg, cardRadius);

                RenderUtil.Render2D.outline(moduleX, moduleY, moduleW, totalCardH, 0.5f * scale, ThemeColor.getHudOutline(globalAlpha * 0.35f), cardRadius);

                Animation outlineAnim = moduleOutlineAnims.computeIfAbsent(module.getName() + ":outline", k -> new EaseInOutQuad(280, 1));
                outlineAnim.setDirection(isHovered ? Direction.FORWARDS : Direction.BACKWARDS);
                float outlineProgress = outlineAnim.getOutput();

                if (outlineProgress > 0.01f) {

                    RenderUtil.Render2D.glow(moduleX - 1.0f * scale, moduleY - 1.0f * scale, moduleW + 2.0f * scale, totalCardH + 2.0f * scale,
                            ColorUtil.multAlpha(hudColor, globalAlpha * outlineProgress * 0.25f), cardRadius, 14, 1);

                    RenderUtil.Render2D.outline(moduleX, moduleY, moduleW, totalCardH, 0.8f * scale,
                            ColorUtil.multAlpha(hudColor, globalAlpha * outlineProgress * 0.45f), cardRadius);
                }

                renderModuleHeader(module, moduleX, moduleY, moduleW, headerH, globalAlpha, enableProgress, hoverProgress, expandProgress, scale, hudColor);

                if (expandProgress > 0.01f) {
                    renderSettings(module, moduleX, moduleY + headerH, moduleW, globalAlpha, expandProgress, scale, listStartY, listBottom, hudColor);
                }
            }

            moduleY += totalCardH + 2.5f * scale;
            contentHeight += totalCardH + 2.5f * scale;
        }

        maxScroll = Math.max(0, contentHeight - listHeight);
        if (scrollTarget > maxScroll) {
            scrollTarget = maxScroll;
        }

        Scissor.disable();
    }

    private void renderModuleHeader(Module module, float x, float y, float w, float h,
                                    float globalAlpha, float enableProgress, float hoverProgress, float expandProgress, float scale, int hudColor) {
        float textX = x + 5.0f * scale;
        float toggleW = 10.5f * scale;
        float toggleH = 5.8f * scale;
        float toggleX = x + w - toggleW - 4.5f * scale;

        float nameFontSize = 5.4f * scale;
        float nameH = Fonts.gt_regular.getHeight(nameFontSize);
        float titleY = y + 3.6f * scale;
        float toggleY = titleY + (nameH - toggleH) / 2.0f;
        float toggleRadius = toggleH / 2.0f;

        float rightReservedW = toggleW + 6.0f * scale;
        float maxTitleW = w - (textX - x) - rightReservedW;

        int nameColor = ColorUtil.getColor(255, 255, 255, 255);

        boolean isBinding = (MenuScreen.activeModuleBind == module);
        String keybindStr = isBinding ? "..." : (module.getKey() > 0 ? Keyboard.keyName(module.getKey()) : "");
        float maxNameW = maxTitleW;
        if (!keybindStr.isEmpty()) {
            float kw = Fonts.gt_regular.getWidth(keybindStr, 3.8f * scale);
            maxNameW -= kw + 4.5f * scale;
        }

        Fonts.gt_regular.draw(module.getName(), textX, titleY + 0.2f * scale, nameFontSize, nameColor);

        if (!keybindStr.isEmpty()) {
            float nameW = Fonts.gt_regular.getWidth(module.getName(), nameFontSize);
            float bindX = textX + Math.min(nameW, maxNameW) + 3.0f * scale;
            float kw = Fonts.gt_regular.getWidth(keybindStr, 3.8f * scale);
            float kh = Fonts.gt_regular.getHeight(3.8f * scale);
            float badgeW = kw + 3.5f * scale;
            float badgeH = kh + 1.8f * scale;
            float badgeX = bindX - 1.8f * scale;
            float badgeY = titleY + (nameH - badgeH) / 2.0f + 0.2f * scale;

            if (isBinding) {
                int bg = ColorUtil.multAlpha(hudColor, globalAlpha * 0.25f);
                RenderUtil.Render2D.rect(badgeX, badgeY, badgeW, badgeH, bg, badgeH / 2.0f);
                RenderUtil.Render2D.outline(badgeX, badgeY, badgeW, badgeH, 0.4f * scale, ColorUtil.multAlpha(hudColor, globalAlpha * 0.8f), badgeH / 2.0f);
                Fonts.gt_regular.draw(keybindStr, bindX, titleY + (nameH - kh) / 2.0f + 0.2f * scale, 3.8f * scale, ColorUtil.multAlpha(hudColor, 1.0f));
            } else {
                int bg = ColorUtil.getColor(32, 31, 42, (int) (globalAlpha * 220));
                RenderUtil.Render2D.rect(badgeX, badgeY, badgeW, badgeH, bg, 2.0f * scale);
                Fonts.gt_regular.draw(keybindStr, bindX, titleY + (nameH - kh) / 2.0f + 0.2f * scale, 3.8f * scale, ColorUtil.getColor(220, 218, 235, 255));
            }
        }

        float descY = titleY + nameH + 2.0f * scale;
        float descFontSize = 4.0f * scale;
        float descW = w - (textX - x) - 5.0f * scale;
        String desc = (module.getDesc() != null && !module.getDesc().trim().isEmpty()) ? module.getDesc() : "У модуля нету описания";
        int descColor = ColorUtil.getColor(200, 198, 215, 255);
        Fonts.gt_regular.drawWrappedText(desc, textX, descY, descW, descColor, descFontSize);

        int offTrack = ColorUtil.getColor(30, 29, 38, (int) (globalAlpha * 255));
        int onTrack = ColorUtil.multAlpha(hudColor, globalAlpha);
        int trackColor = ColorUtil.overCol(offTrack, onTrack, enableProgress);

        if (enableProgress > 0.1f) {
            RenderUtil.Render2D.glow(toggleX, toggleY, toggleW, toggleH, ColorUtil.multAlpha(hudColor, globalAlpha * enableProgress * 0.25f), toggleRadius, 8, 1);
        }

        RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH, trackColor, toggleRadius);
        RenderUtil.Render2D.outline(toggleX, toggleY, toggleW, toggleH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * 0.3f), toggleRadius);

        float knobSize = 3.6f * scale;
        float knobMargin = 1.1f * scale;
        float knobMinX = toggleX + knobMargin;
        float knobMaxX = toggleX + toggleW - knobMargin - knobSize;
        float knobX = knobMinX + (knobMaxX - knobMinX) * enableProgress;
        float knobY = toggleY + (toggleH - knobSize) / 2.0f;

        int offKnob = ColorUtil.getColor(80, 79, 95, (int) (globalAlpha * 255));
        int onKnob = ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255));
        int knobColor = ColorUtil.overCol(offKnob, onKnob, enableProgress);

        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, knobColor, knobSize / 2.0f);
    }

    private float renderSettings(Module module, float x, float y, float width, float globalAlpha, float expandProgress, float scale, float clipTop, float clipBottom, int hudColor) {
        float totalHeight = 0;
        float settingPad = 5.5f * scale;
        float settingX = x + settingPad;
        float settingW = width - settingPad * 2.0f;

        int sepColor = ThemeColor.getHudOutline(globalAlpha * expandProgress * 0.3f);
        RenderUtil.Render2D.rect(settingX, y, settingW, 0.5f * scale, sepColor, 0.25f * scale);
        y += 3.0f * scale;
        totalHeight += 3.0f * scale;

        boolean hasVisibleSettings = false;
        for (Setting<?> setting : module.getSettings()) {
            if (setting.getVisible().get()) {
                hasVisibleSettings = true;
                break;
            }
        }

        if (!hasVisibleSettings) {
            float emptyH = 10.0f * scale;
            float alpha = globalAlpha * expandProgress;
            int textColor = ColorUtil.multAlpha(ThemeColor.getHudText(), 0.6f);
            float fontHeight = Fonts.gt_regular.getHeight(4.8f * scale);
            Fonts.gt_regular.drawCentered("Тут нет настроек!", x + width / 2.0f, y + (emptyH - fontHeight) / 2.0f + 0.2f * scale, 4.8f * scale, textColor);
            totalHeight += emptyH + 1.8f * scale;
            return totalHeight;
        }

        for (Setting<?> setting : module.getSettings()) {
            Animation visAnim = getSettingAnim(setting, "vis");
            visAnim.setDirection(setting.getVisible().get() ? Direction.FORWARDS : Direction.BACKWARDS);
            float visProgress = visAnim.getOutput();

            if (visProgress < 0.01f) continue;

            float settingH = 0;
            float alpha = globalAlpha * expandProgress * visProgress;

            if (setting instanceof BindSetting bindSetting) {
                settingH = 11.5f * scale * visProgress;

                boolean isListening = (MenuScreen.activeBind == bindSetting);
                String keyStr = isListening ? "..." : (bindSetting.get() == -1 ? "None" : Keyboard.keyName(bindSetting.get()));
                String badgeText = "✕ " + keyStr;
                float badgeTextW = Fonts.gt_regular.getWidth(badgeText, 4.4f * scale);
                float badgeTextH = Fonts.gt_regular.getHeight(4.4f * scale);
                float badgeW = badgeTextW + 5.5f * scale;
                float badgeH = 7.5f * scale;
                float badgeX = settingX + settingW - badgeW;
                float badgeY = y + 1.2f * scale;

                float maxTitleW = settingW - badgeW - 4.5f * scale;

                Fonts.gt_regular.draw(bindSetting.getName(), settingX, y + 0.8f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                Animation bindHoverAnim = getSettingAnim(setting, "bindHover");
                boolean isBadgeHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, badgeX, badgeY, badgeW, badgeH);
                bindHoverAnim.setDirection((isBadgeHover || isListening) ? Direction.FORWARDS : Direction.BACKWARDS);
                float bindHoverProgress = bindHoverAnim.getOutput();

                int normalBadgeBg = ColorUtil.multAlpha(hudColor, alpha * 0.85f);
                int activeBadgeBg = ColorUtil.multAlpha(ColorUtil.multBright(hudColor, 1.25f), alpha);
                int badgeBg = ColorUtil.overCol(normalBadgeBg, activeBadgeBg, bindHoverProgress);

                float badgeRadius = badgeH / 2.0f;

                if (bindHoverProgress > 0.1f || isListening) {
                    RenderUtil.Render2D.glow(badgeX - 1.0f * scale, badgeY - 1.0f * scale, badgeW + 2.0f * scale, badgeH + 2.0f * scale,
                            ColorUtil.multAlpha(hudColor, alpha * 0.3f), badgeRadius, 8, 1);
                }

                RenderUtil.Render2D.rect(badgeX, badgeY, badgeW, badgeH, badgeBg, badgeRadius);
                RenderUtil.Render2D.outline(badgeX, badgeY, badgeW, badgeH, 0.5f * scale, ThemeColor.getHudOutline(alpha * 0.4f), badgeRadius);
                Fonts.gt_regular.draw(badgeText, badgeX + (badgeW - badgeTextW) / 2.0f, badgeY + (badgeH - badgeTextH) / 2.0f + 0.2f * scale, 4.4f * scale, ColorUtil.getColor(255, 255, 255, 255));
            }
            else if (setting instanceof ModeSetting modeSetting) {

                float headerH = 10.5f * scale;

                String selectedVal = modeSetting.getValue();
                float selValW = Fonts.gt_regular.getWidth(selectedVal, 5.0f * scale);
                float maxTitleW = settingW - selValW - 5.0f * scale;

                Fonts.gt_regular.draw(modeSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                float selX = settingX + settingW - selValW;
                Fonts.gt_regular.draw(selectedVal, selX, y + 0.5f * scale, 5.0f * scale, ColorUtil.multAlpha(hudColor, 1.0f));

                float chipH = 8.5f * scale;
                float chipRadius = 3.0f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.8f * scale;
                float iconLeftPad = 2.0f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;

                float cx = settingX;
                float cy = y + headerH + 1.0f * scale;
                float chipsHeight = 0;

                for (String val : modeSetting.values) {
                    boolean isSelected = val.equals(modeSetting.getValue());

                    Animation selectAnim = getSettingAnim(setting, "mode:" + val);
                    selectAnim.setDirection(isSelected ? Direction.FORWARDS : Direction.BACKWARDS);
                    float selectProgress = selectAnim.getOutput();

                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float strH = Fonts.gt_regular.getHeight(4.4f * scale);
                    float unselectedW = strW + unselectedPad * 2.0f;
                    float selectedW = iconLeftPad + circleSize + circleGap + strW + rightPad;
                    float valW = unselectedW + (selectedW - unselectedW) * selectProgress;

                    if (cx + valW > settingX + settingW && cx > settingX) {
                        cx = settingX;
                        cy += chipH + chipSpacing;
                    }

                    boolean isHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, cx, cy, valW, chipH)
                            && cy >= clipTop && cy + chipH <= clipBottom;

                    Animation hoverAnim = getSettingAnim(setting, "hover:" + val);
                    hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
                    float hoverProgress = hoverAnim.getOutput();

                    int unselectedBg = ColorUtil.getColor(35 + (int)(10 * hoverProgress), 33 + (int)(10 * hoverProgress), 45 + (int)(12 * hoverProgress), (int)(alpha * 200));
                    int selectedBg = ColorUtil.multAlpha(hudColor, alpha * 0.85f);
                    int chipBg = ColorUtil.overCol(unselectedBg, selectedBg, selectProgress);

                    int unselectedOutline = ColorUtil.getColor(65, 63, 78, (int)(alpha * (130 + 40 * hoverProgress)));
                    int selectedOutline = ColorUtil.multAlpha(hudColor, alpha);
                    int chipOutline = ColorUtil.overCol(unselectedOutline, selectedOutline, selectProgress);

                    int unselectedText = ColorUtil.getColor(240, 238, 250, 255);
                    int selectedText = ColorUtil.getColor(255, 255, 255, 255);
                    int chipTextColor = ColorUtil.overCol(unselectedText, selectedText, selectProgress);

                    if (selectProgress > 0.1f) {
                        RenderUtil.Render2D.glow(cx - 0.5f * scale, cy - 0.5f * scale, valW + 1f * scale, chipH + 1f * scale,
                                ColorUtil.multAlpha(hudColor, alpha * selectProgress * 0.35f), chipRadius, 8, 1);
                    }

                    RenderUtil.Render2D.rect(cx, cy, valW, chipH, chipBg, chipRadius);
                    RenderUtil.Render2D.outline(cx, cy, valW, chipH, 0.45f * scale, chipOutline, chipRadius);

                    if (selectProgress > 0.01f) {
                        float circleX = cx + iconLeftPad;
                        float circleY = cy + (chipH - circleSize) / 2.0f;
                        drawCheckmarkCircle(circleX, circleY, circleSize, scale, alpha * selectProgress);
                    }

                    float textX = cx + (unselectedPad * (1.0f - selectProgress)) + ((iconLeftPad + circleSize + circleGap) * selectProgress);
                    float textY = cy + (chipH - strH) / 2.0f - 0.35f * scale;
                    Fonts.gt_regular.draw(val, textX, textY, 4.4f * scale, chipTextColor);

                    cx += valW + chipSpacing;
                }

                chipsHeight = (cy - (y + headerH + 1.0f * scale)) + chipH;
                settingH = (headerH + 1.0f * scale + chipsHeight + 1.8f * scale) * visProgress;
            }
            else if (setting instanceof BooleanSetting boolSetting) {
                settingH = 10.8f * scale * visProgress;

                float boxSize = 5.8f * scale;
                float boxX = settingX + settingW - boxSize;
                float boxY = y + 1.2f * scale;
                float boxRadius = 2.5f * scale;

                float maxTitleW = settingW - boxSize - 4.5f * scale;

                Fonts.gt_regular.draw(boolSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                Animation toggleAnim = getSettingAnim(setting, "toggle");
                toggleAnim.setDirection(boolSetting.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
                float toggleProgress = toggleAnim.getOutput();

                int offBox = ColorUtil.getColor(220, 50, 60, (int) (alpha * 240));
                int onBox = ColorUtil.getColor(45, 185, 80, (int) (alpha * 240));
                int boxBg = ColorUtil.overCol(offBox, onBox, toggleProgress);

                int offGlow = ColorUtil.getColor(220, 50, 60, (int) (alpha * (1.0f - toggleProgress) * 0.25f));
                int onGlow = ColorUtil.getColor(45, 185, 80, (int) (alpha * toggleProgress * 0.25f));
                int glowCol = ColorUtil.overCol(offGlow, onGlow, toggleProgress);
                RenderUtil.Render2D.glow(boxX - 1.0f * scale, boxY - 1.0f * scale, boxSize + 2.0f * scale, boxSize + 2.0f * scale,
                        glowCol, boxRadius, 8, 1);

                RenderUtil.Render2D.rect(boxX, boxY, boxSize, boxSize, boxBg, boxRadius);
                RenderUtil.Render2D.outline(boxX, boxY, boxSize, boxSize, 0.45f * scale, ColorUtil.getColor(255, 255, 255, (int)(alpha * 0.35f)), boxRadius);

                if (toggleProgress > 0.5f) {
                    float checkAlpha = (toggleProgress - 0.5f) * 2.0f;
                    drawCheckmark(boxX, boxY, boxSize, scale, ColorUtil.getColor(255, 255, 255, (int) (alpha * checkAlpha * 255)));
                } else {
                    float crossAlpha = (0.5f - toggleProgress) * 2.0f;
                    drawCross(boxX, boxY, boxSize, scale, ColorUtil.getColor(255, 255, 255, (int) (alpha * crossAlpha * 255)));
                }
            }
            else if (setting instanceof SliderSetting sliderSetting) {
                settingH = 11.8f * scale * visProgress;

                float val = sliderSetting.getValue();
                String valStr = (sliderSetting.increment == 1.0f || (val == (int) val)) ? String.valueOf((int) val) : String.format("%.2f", val);
                float valW = Fonts.gt_regular.getWidth(valStr, 5.0f * scale);
                float maxTitleW = settingW - valW - 5.0f * scale;

                Fonts.gt_regular.draw(sliderSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));
                Fonts.gt_regular.draw(valStr, settingX + settingW - valW, y + 0.5f * scale, 5.0f * scale, ColorUtil.multAlpha(hudColor, 1.0f));

                float trackY = y + 7.5f * scale;
                float trackW = settingW - 2.0f * scale;
                float trackX = settingX + 1.0f * scale;
                float trackH = 1.4f * scale;

                sliderSetting.getAnimation().update();
                float percent = (sliderSetting.getValue() - sliderSetting.min) / (sliderSetting.max - sliderSetting.min);
                sliderSetting.getAnimation().run(percent, 0.08f, Easings.LINEAR);
                float progress = (float) sliderSetting.getAnimation().get();

                boolean isSliderHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, trackX - 2.0f * scale, trackY - 3.0f * scale, trackW + 4.0f * scale, trackH + 6.0f * scale);
                Animation sliderAnim = getSettingAnim(setting, "sliderHover");
                sliderAnim.setDirection((isSliderHover || MenuScreen.draggingSlider == sliderSetting) ? Direction.FORWARDS : Direction.BACKWARDS);
                float sliderHoverProgress = sliderAnim.getOutput();

                RenderUtil.Render2D.rect(trackX, trackY, trackW, trackH, ColorUtil.getColor(40, 39, 50, (int) (alpha * 255)), trackH / 2.0f);

                if (progress > 0.01f) {
                    RenderUtil.Render2D.glow(trackX, trackY - 1.0f * scale, trackW * progress, trackH + 2.0f * scale,
                            ColorUtil.multAlpha(hudColor, alpha * 0.2f), trackH, 8, 1);
                }
                RenderUtil.Render2D.rect(trackX, trackY, trackW * progress, trackH, ColorUtil.multAlpha(hudColor, alpha), trackH / 2.0f);

                float thumbSize = (3.2f + 0.6f * sliderHoverProgress) * scale;
                float thumbX = trackX + trackW * progress - thumbSize / 2.0f;
                float thumbY = trackY + trackH / 2.0f - thumbSize / 2.0f;

                if (sliderHoverProgress > 0.1f || MenuScreen.draggingSlider == sliderSetting) {
                    RenderUtil.Render2D.glow(thumbX - 1.0f * scale, thumbY - 1.0f * scale, thumbSize + 2.0f * scale, thumbSize + 2.0f * scale,
                            ColorUtil.multAlpha(hudColor, alpha * 0.35f), thumbSize, 8, 1);
                }

                RenderUtil.Render2D.rect(thumbX, thumbY, thumbSize, thumbSize, ColorUtil.getColor(255, 255, 255, (int) (alpha * 255)), thumbSize / 2.0f);
            }
            else if (setting instanceof ButtonSetting buttonSetting) {
                settingH = 10.2f * scale * visProgress;

                boolean isHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, settingX, y, settingW, settingH)
                        && y >= clipTop && y + settingH <= clipBottom;

                Animation btnAnim = getSettingAnim(setting, "btnHover");
                btnAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
                float btnHoverProgress = btnAnim.getOutput();

                int btnBg = ColorUtil.getColor(32 + (int)(11 * btnHoverProgress), 31 + (int)(10 * btnHoverProgress), 43 + (int)(14 * btnHoverProgress), (int) (alpha * 245));
                float btnRadius = 5.0f * scale;

                if (btnHoverProgress > 0.1f) {
                    RenderUtil.Render2D.glow(settingX - 1.0f * scale, y - 1.0f * scale, settingW + 2.0f * scale, settingH + 2.0f * scale,
                            ColorUtil.multAlpha(hudColor, alpha * btnHoverProgress * 0.2f), btnRadius, 10, 1);
                }

                RenderUtil.Render2D.rect(settingX, y, settingW, settingH, btnBg, btnRadius);
                RenderUtil.Render2D.outline(settingX, y, settingW, settingH, 0.5f * scale, ColorUtil.multAlpha(hudColor, alpha * (0.35f + 0.55f * btnHoverProgress)), btnRadius);

                float btnTextH = Fonts.gt_regular.getHeight(4.8f * scale);
                Fonts.gt_regular.drawCentered(buttonSetting.getName(), settingX + settingW / 2.0f, y + (settingH - btnTextH) / 2.0f + 0.2f * scale, 4.8f * scale, ThemeColor.getHudText(1.0f));
            }
            else if (setting instanceof MultiBooleanSetting multiBoolSetting) {

                float headerH = 10.5f * scale;

                Fonts.gt_regular.draw(multiBoolSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                float chipH = 8.5f * scale;
                float chipRadius = 3.0f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.8f * scale;
                float iconLeftPad = 2.0f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;

                float cx = settingX;
                float cy = y + headerH + 1.0f * scale;
                float chipsHeight = 0;

                for (BooleanSetting subSetting : multiBoolSetting.getValues()) {
                    String val = subSetting.getName();
                    boolean isSelected = subSetting.getValue();

                    Animation selectAnim = getSettingAnim(setting, "multi:" + val);
                    selectAnim.setDirection(isSelected ? Direction.FORWARDS : Direction.BACKWARDS);
                    float selectProgress = selectAnim.getOutput();

                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float strH = Fonts.gt_regular.getHeight(4.4f * scale);
                    float unselectedW = strW + unselectedPad * 2.0f;
                    float selectedW = iconLeftPad + circleSize + circleGap + strW + rightPad;
                    float valW = unselectedW + (selectedW - unselectedW) * selectProgress;

                    if (cx + valW > settingX + settingW && cx > settingX) {
                        cx = settingX;
                        cy += chipH + chipSpacing;
                    }

                    boolean isHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, cx, cy, valW, chipH)
                            && cy >= clipTop && cy + chipH <= clipBottom;

                    Animation hoverAnim = getSettingAnim(setting, "multihover:" + val);
                    hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
                    float hoverProgress = hoverAnim.getOutput();

                    int unselectedBg = ColorUtil.getColor(35 + (int)(10 * hoverProgress), 33 + (int)(10 * hoverProgress), 45 + (int)(12 * hoverProgress), (int)(alpha * 200));
                    int selectedBg = ColorUtil.multAlpha(hudColor, alpha * 0.85f);
                    int chipBg = ColorUtil.overCol(unselectedBg, selectedBg, selectProgress);

                    int unselectedOutline = ColorUtil.getColor(65, 63, 78, (int)(alpha * (130 + 40 * hoverProgress)));
                    int selectedOutline = ColorUtil.multAlpha(hudColor, alpha);
                    int chipOutline = ColorUtil.overCol(unselectedOutline, selectedOutline, selectProgress);

                    int unselectedText = ColorUtil.multAlpha(ThemeColor.getHudText(), (0.65f + 0.35f * hoverProgress));
                    int selectedText = ColorUtil.getColor(255, 255, 255, 255);
                    int chipTextColor = ColorUtil.overCol(unselectedText, selectedText, selectProgress);

                    if (selectProgress > 0.1f) {
                        RenderUtil.Render2D.glow(cx - 0.5f * scale, cy - 0.5f * scale, valW + 1f * scale, chipH + 1f * scale,
                                ColorUtil.multAlpha(hudColor, alpha * selectProgress * 0.35f), chipRadius, 8, 1);
                    }

                    RenderUtil.Render2D.rect(cx, cy, valW, chipH, chipBg, chipRadius);
                    RenderUtil.Render2D.outline(cx, cy, valW, chipH, 0.45f * scale, chipOutline, chipRadius);

                    if (selectProgress > 0.01f) {
                        float circleX = cx + iconLeftPad;
                        float circleY = cy + (chipH - circleSize) / 2.0f;
                        drawCheckmarkCircle(circleX, circleY, circleSize, scale, alpha * selectProgress);
                    }

                    float textX = cx + (unselectedPad * (1.0f - selectProgress)) + ((iconLeftPad + circleSize + circleGap) * selectProgress);
                    float textY = cy + (chipH - strH) / 2.0f - 0.35f * scale;
                    Fonts.gt_regular.draw(val, textX, textY, 4.4f * scale, chipTextColor);

                    cx += valW + chipSpacing;
                }

                chipsHeight = (cy - (y + headerH + 1.0f * scale)) + chipH;
                settingH = (headerH + 1.0f * scale + chipsHeight + 1.8f * scale) * visProgress;
            }
            else if (setting instanceof ColorSetting colorSetting) {

                colorSetting.pickerAnim.setDirection(colorSetting.pickerOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float pickerProgress = colorSetting.pickerAnim.getOutput();

                colorSetting.paletteAnim.setDirection(colorSetting.paletteOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float paletteProgress = colorSetting.paletteAnim.getOutput();

                float headerH = 10.5f * scale;
                float pickerH = 35.0f * scale;
                float paletteH = 42.0f * scale;
                settingH = (headerH + pickerH * pickerProgress + paletteH * paletteProgress) * visProgress;

                float colorBoxSize = 6.8f * scale;
                float plusButtonSize = 6.8f * scale;
                float spacing = 2.0f * scale;
                float colorBoxX = settingX + settingW - colorBoxSize - plusButtonSize - spacing;
                float plusButtonX = settingX + settingW - plusButtonSize;
                float colorBoxY = y + 1.0f * scale;
                float maxTitleW = settingW - colorBoxSize - plusButtonSize - spacing - 4.5f * scale;

                Fonts.gt_regular.draw(colorSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                RenderUtil.Render2D.rect(colorBoxX, colorBoxY, colorBoxSize, colorBoxSize, ColorUtil.multAlpha(colorSetting.getValue(), alpha), 3.0f * scale);
                RenderUtil.Render2D.outline(colorBoxX, colorBoxY, colorBoxSize, colorBoxSize, 0.4f * scale, ThemeColor.getHudOutline(alpha * (colorSetting.pickerOpen ? 0.8f : 0.4f)), 3.0f * scale);

                int plusBgColor = ColorUtil.getColor(40, 39, 48, (int) (alpha * 255));
                if (colorSetting.paletteOpen) {
                    plusBgColor = ColorUtil.multAlpha(hudColor, alpha * 0.3f);
                }
                RenderUtil.Render2D.rect(plusButtonX, colorBoxY, plusButtonSize, plusButtonSize, plusBgColor, 3.0f * scale);
                RenderUtil.Render2D.outline(plusButtonX, colorBoxY, plusButtonSize, plusButtonSize, 0.4f * scale, ThemeColor.getHudOutline(alpha * (colorSetting.paletteOpen ? 0.8f : 0.4f)), 3.0f * scale);

                float plusCenterX = plusButtonX + plusButtonSize / 2.0f;
                float plusCenterY = colorBoxY + plusButtonSize / 2.0f;
                float plusLineSize = 3.0f * scale;
                float plusThickness = 0.6f * scale;
                RenderUtil.Render2D.rect(plusCenterX - plusLineSize / 2.0f, plusCenterY - plusThickness / 2.0f, plusLineSize, plusThickness, ThemeColor.getHudText(alpha), 0);
                RenderUtil.Render2D.rect(plusCenterX - plusThickness / 2.0f, plusCenterY - plusLineSize / 2.0f, plusThickness, plusLineSize, ThemeColor.getHudText(alpha), 0);

                if (pickerProgress > 0.01f) {
                    float pickerStartY = y + headerH;
                    float pickerAlpha = alpha * pickerProgress;

                    float barX = settingX + 2.0f * scale;
                    float barW = settingW - 4.0f * scale;
                    float barH = 4.0f * scale;
                    float barSpacing = 3.0f * scale;

                    float hueBarY = pickerStartY + 2.0f * scale;
                    for (int i = 0; i < barW; i++) {
                        float hue = i / barW;
                        int col = java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f);
                        RenderUtil.Render2D.rect(barX + i, hueBarY, 1, barH, ColorUtil.multAlpha(col, pickerAlpha), 0);
                    }
                    RenderUtil.Render2D.outline(barX, hueBarY, barW, barH, 0.4f * scale, ThemeColor.getHudOutline(pickerAlpha * 0.3f), 1.5f * scale);

                    float hueX = barX + barW * colorSetting.getHue();
                    RenderUtil.Render2D.rect(hueX - 1.0f * scale, hueBarY - 1.0f * scale, 2.0f * scale, barH + 2.0f * scale, ColorUtil.getColor(255, 255, 255, (int)(pickerAlpha * 255)), 1.0f * scale);

                    float satBarY = hueBarY + barH + barSpacing;
                    for (int i = 0; i < barW; i++) {
                        float sat = i / barW;
                        int col = java.awt.Color.HSBtoRGB(colorSetting.getHue(), sat, colorSetting.getBrightness());
                        RenderUtil.Render2D.rect(barX + i, satBarY, 1, barH, ColorUtil.multAlpha(col, pickerAlpha), 0);
                    }
                    RenderUtil.Render2D.outline(barX, satBarY, barW, barH, 0.4f * scale, ThemeColor.getHudOutline(pickerAlpha * 0.3f), 1.5f * scale);

                    float satX = barX + barW * colorSetting.getSaturation();
                    RenderUtil.Render2D.rect(satX - 1.0f * scale, satBarY - 1.0f * scale, 2.0f * scale, barH + 2.0f * scale, ColorUtil.getColor(255, 255, 255, (int)(pickerAlpha * 255)), 1.0f * scale);

                    float briBarY = satBarY + barH + barSpacing;
                    for (int i = 0; i < barW; i++) {
                        float bri = i / barW;
                        int col = java.awt.Color.HSBtoRGB(colorSetting.getHue(), colorSetting.getSaturation(), bri);
                        RenderUtil.Render2D.rect(barX + i, briBarY, 1, barH, ColorUtil.multAlpha(col, pickerAlpha), 0);
                    }
                    RenderUtil.Render2D.outline(barX, briBarY, barW, barH, 0.4f * scale, ThemeColor.getHudOutline(pickerAlpha * 0.3f), 1.5f * scale);

                    float briX = barX + barW * colorSetting.getBrightness();
                    RenderUtil.Render2D.rect(briX - 1.0f * scale, briBarY - 1.0f * scale, 2.0f * scale, barH + 2.0f * scale, ColorUtil.getColor(255, 255, 255, (int)(pickerAlpha * 255)), 1.0f * scale);
                }

                if (paletteProgress > 0.01f) {
                    float paletteStartY = y + headerH + pickerH * pickerProgress;
                    float paletteAlpha = alpha * paletteProgress;

                    float paletteX = settingX + 2.0f * scale;
                    float paletteW = settingW - 4.0f * scale;
                    int colorsPerRow = 6;
                    int totalRows = (int) Math.ceil(ColorSetting.PALETTE_COLORS.length / (float) colorsPerRow);
                    float swatchSize = 6.0f * scale;
                    float swatchSpacing = 1.5f * scale;
                    float totalSwatchWidth = (swatchSize + swatchSpacing) * colorsPerRow - swatchSpacing;
                    float startX = paletteX + (paletteW - totalSwatchWidth) / 2.0f;

                    for (int i = 0; i < ColorSetting.PALETTE_COLORS.length; i++) {
                        int row = i / colorsPerRow;
                        int col = i % colorsPerRow;
                        float swatchX = startX + col * (swatchSize + swatchSpacing);
                        float swatchY = paletteStartY + 2.0f * scale + row * (swatchSize + swatchSpacing);

                        int color = ColorSetting.PALETTE_COLORS[i];
                        RenderUtil.Render2D.rect(swatchX, swatchY, swatchSize, swatchSize, ColorUtil.multAlpha(color, paletteAlpha), 2.0f * scale);
                        RenderUtil.Render2D.outline(swatchX, swatchY, swatchSize, swatchSize, 0.4f * scale, ThemeColor.getHudOutline(paletteAlpha * 0.3f), 2.0f * scale);
                    }
                }
            }
            else if (setting instanceof StringSetting stringSetting) {
                settingH = 10.5f * scale * visProgress;
                boolean isEditing = (MenuScreen.activeStringSetting == stringSetting);

                String valText = isEditing ? MenuScreen.stringEditBuffer + "_" : stringSetting.getValue();
                float valTextW = Fonts.gt_regular.getWidth(valText, 4.6f * scale) + 5.0f * scale;
                float valBoxX = settingX + settingW - valTextW;
                float valBoxY = y + 0.5f * scale;
                float maxTitleW = settingW - valTextW - 4.5f * scale;

                Fonts.gt_regular.draw(stringSetting.getName(), settingX, y + 0.5f * scale, 5.2f * scale, ThemeColor.getHudText(1.0f));

                float valBoxRadius = 3.6f * scale;
                RenderUtil.Render2D.rect(valBoxX, valBoxY, valTextW, 7.5f * scale, ColorUtil.getColor(30, 29, 38, (int) (alpha * 255)), valBoxRadius);
                if (isEditing) {
                    RenderUtil.Render2D.outline(valBoxX, valBoxY, valTextW, 7.5f * scale, 0.4f * scale, ColorUtil.multAlpha(hudColor, alpha), valBoxRadius);
                } else {
                    RenderUtil.Render2D.outline(valBoxX, valBoxY, valTextW, 7.5f * scale, 0.4f * scale, ThemeColor.getHudOutline(alpha * 0.25f), valBoxRadius);
                }
                Fonts.gt_regular.draw(valText, valBoxX + 2.5f * scale, valBoxY + 1.0f * scale, 4.6f * scale, ThemeColor.getHudText(1.0f));
            }

            y += settingH;
            totalHeight += settingH;
        }

        totalHeight += 1.8f * scale;
        return totalHeight;
    }

    private float calculateSettingsHeight(Module module, float scale) {
        boolean hasVisibleSettings = false;
        for (Setting<?> setting : module.getSettings()) {
            if (setting.getVisible().get()) {
                hasVisibleSettings = true;
                break;
            }
        }

        if (!hasVisibleSettings) {
            return 14.8f * scale;
        }

        float h = 4.0f * scale;
        for (Setting<?> setting : module.getSettings()) {
            if (!setting.getVisible().get()) continue;

            if (setting instanceof BindSetting) {
                h += 11.5f * scale;
            } else if (setting instanceof ModeSetting modeSetting) {
                float headerH = 10.5f * scale;
                float chipH = 8.5f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.4f * scale;
                float iconLeftPad = 2.2f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;
                float cx = 0;
                float cy = 0;
                float maxW = (bounds.z - 10.0f * scale) - 11.0f * scale;

                for (String val : modeSetting.values) {
                    boolean isSelected = val.equals(modeSetting.getValue());
                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float valW = isSelected ? (iconLeftPad + circleSize + circleGap + strW + rightPad) : (strW + unselectedPad * 2.0f);
                    if (cx + valW > maxW && cx > 0) {
                        cx = 0;
                        cy += chipH + chipSpacing;
                    }
                    cx += valW + chipSpacing;
                }
                float chipsH = cy + chipH;
                h += headerH + 1.0f * scale + chipsH + 1.8f * scale;
            } else if (setting instanceof BooleanSetting) {
                h += 10.8f * scale;
            } else if (setting instanceof SliderSetting) {
                h += 11.8f * scale;
            } else if (setting instanceof ButtonSetting) {
                h += 10.2f * scale;
            } else if (setting instanceof MultiBooleanSetting multiBool) {

                float headerH = 10.5f * scale;
                float chipH = 8.5f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.4f * scale;
                float iconLeftPad = 2.2f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;
                float cx = 0;
                float cy = 0;
                float maxW = (bounds.z - 10.0f * scale) - 11.0f * scale;

                for (BooleanSetting subSetting : multiBool.getValues()) {
                    boolean isSelected = subSetting.getValue();
                    String val = subSetting.getName();
                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float valW = isSelected ? (iconLeftPad + circleSize + circleGap + strW + rightPad) : (strW + unselectedPad * 2.0f);
                    if (cx + valW > maxW && cx > 0) {
                        cx = 0;
                        cy += chipH + chipSpacing;
                    }
                    cx += valW + chipSpacing;
                }
                float chipsH = cy + chipH;
                h += headerH + 1.0f * scale + chipsH + 1.8f * scale;
            } else if (setting instanceof ColorSetting colorSetting) {
                float headerH = 10.5f * scale;
                float pickerH = 35.0f * scale;
                float paletteH = 42.0f * scale;
                colorSetting.pickerAnim.setDirection(colorSetting.pickerOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float pickerProgress = colorSetting.pickerAnim.getOutput();
                colorSetting.paletteAnim.setDirection(colorSetting.paletteOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float paletteProgress = colorSetting.paletteAnim.getOutput();
                h += headerH + pickerH * pickerProgress + paletteH * paletteProgress;
            } else if (setting instanceof StringSetting) {
                h += 10.5f * scale;
            }
        }
        return h;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (MenuScreen.activeBind != null || MenuScreen.activeModuleBind != null) {
            return false;
        }

        float scale = MenuScreen.S;
        float listStartY = bounds.y + 26.0f * scale;
        float listHeight = bounds.w - 33.0f * scale;
        float listBottom = listStartY + listHeight;

        float moduleY = listStartY - scrollCurrent;
        float moduleX = bounds.x + 5.0f * scale;
        float moduleW = bounds.z - 10.0f * scale;

        for (Module module : modules) {
            float headerH = getModuleHeaderHeight(module, moduleW, scale);
            Animation expandAnim = getAnim(module.getName() + ":expand");
            float expandProgress = expandAnim.getOutput();
            float settingsH = calculateSettingsHeight(module, scale);
            float totalCardH = headerH + (settingsH * expandProgress);

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, moduleX, moduleY, moduleW, headerH)
                    && moduleY >= listStartY && moduleY + headerH <= listBottom) {
                if (button == 0) {
                    module.toggle();
                    return true;
                } else if (button == 1) {
                    module.setExpanded(!module.isExpanded());
                    return true;
                } else if (button == 2) {
                    MenuScreen.activeModuleBind = (MenuScreen.activeModuleBind == module ? null : module);
                    if (MenuScreen.activeModuleBind != null) {
                        daunleak.base.utils.other.GuiSounds.bindStart();
                    } else {
                        daunleak.base.utils.other.GuiSounds.bindReset();
                    }
                    return true;
                }
            }

            if (expandProgress > 0.01f && MathUtil.isHovered((float) mouseX, (float) mouseY, moduleX, moduleY + headerH, moduleW, settingsH * expandProgress)) {
                if (checkSettingClicks(module, moduleX, moduleY + headerH, moduleW, mouseX, mouseY, button, expandProgress, scale, listStartY, listBottom)) {
                    return true;
                }
            }

            moduleY += totalCardH + 2.5f * scale;
        }

        return false;
    }

    private boolean checkSettingClicks(Module module, float x, float y, float width, double mouseX, double mouseY, int button, float expandProgress, float scale, float clipTop, float clipBottom) {
        float settingPad = 5.5f * scale;
        float settingX = x + settingPad;
        float settingW = width - settingPad * 2.0f;

        y += 3.0f * scale;

        for (Setting<?> setting : module.getSettings()) {
            Animation visAnim = getSettingAnim(setting, "vis");
            float visProgress = visAnim.getOutput();
            if (visProgress < 0.01f) continue;

            if (setting instanceof BindSetting bindSetting) {
                float settingH = 11.5f * scale * visProgress;
                float actualH = settingH * expandProgress;
                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, settingX, y, settingW, actualH)
                        && y >= clipTop && y + actualH <= clipBottom) {
                    float badgeW = 30.0f * scale;
                    float badgeX = settingX + settingW - badgeW;
                    if (mouseX >= badgeX) {
                        MenuScreen.activeBind = bindSetting;
                    } else {
                        bindSetting.set(-1);
                    }
                    return true;
                }
                y += actualH;
            }
            else if (setting instanceof ModeSetting modeSetting) {
                float headerH = 10.5f * scale;
                float chipH = 8.5f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.4f * scale;
                float iconLeftPad = 2.2f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;

                float cx = settingX;
                float cy = y + headerH + 1.0f * scale;

                for (String val : modeSetting.values) {
                    boolean isSelected = val.equals(modeSetting.getValue());
                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float valW = isSelected ? (iconLeftPad + circleSize + circleGap + strW + rightPad) : (strW + unselectedPad * 2.0f);
                    if (cx + valW > settingX + settingW && cx > settingX) {
                        cx = settingX;
                        cy += chipH + chipSpacing;
                    }

                    if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, cx, cy, valW, chipH)
                            && cy >= clipTop && cy + chipH <= clipBottom) {
                        modeSetting.set(val);
                        return true;
                    }

                    cx += valW + chipSpacing;
                }

                float chipsH = (cy - (y + headerH + 1.0f * scale)) + chipH;
                float totalH = (headerH + 1.0f * scale + chipsH + 1.8f * scale) * visProgress;
                y += totalH * expandProgress;
            }
            else if (setting instanceof BooleanSetting boolSetting) {
                float settingH = 10.8f * scale * visProgress;
                float actualH = settingH * expandProgress;
                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, settingX, y, settingW, actualH)
                        && y >= clipTop && y + actualH <= clipBottom) {
                    boolSetting.set(!boolSetting.getValue());
                    return true;
                }
                y += actualH;
            }
            else if (setting instanceof SliderSetting sliderSetting) {
                float settingH = 11.8f * scale * visProgress;
                float actualH = settingH * expandProgress;
                float trackY = y + 4.0f * scale;
                float trackH = 8.0f * scale;

                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, settingX, trackY, settingW, trackH)
                        && y >= clipTop && y + actualH <= clipBottom) {
                    MenuScreen.draggingSlider = sliderSetting;
                    MenuScreen.sliderTrackX = settingX + 1.0f * scale;
                    MenuScreen.sliderTrackW = settingW - 2.0f * scale;
                    return true;
                }
                y += actualH;
            }
            else if (setting instanceof ButtonSetting buttonSetting) {
                float settingH = 10.2f * scale * visProgress;
                float actualH = settingH * expandProgress;
                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, settingX, y, settingW, actualH)
                        && y >= clipTop && y + actualH <= clipBottom) {
                    buttonSetting.press();
                    return true;
                }
                y += actualH;
            }
            else if (setting instanceof MultiBooleanSetting multiBool) {

                float headerH = 10.5f * scale;
                float chipH = 8.5f * scale;
                float chipSpacing = 2.5f * scale;
                float circleSize = 4.4f * scale;
                float iconLeftPad = 2.2f * scale;
                float circleGap = 1.6f * scale;
                float rightPad = 3.6f * scale;
                float unselectedPad = 4.0f * scale;

                float cx = settingX;
                float cy = y + headerH + 1.0f * scale;

                for (BooleanSetting subSetting : multiBool.getValues()) {
                    boolean isSelected = subSetting.getValue();
                    String val = subSetting.getName();
                    float strW = Fonts.gt_regular.getWidth(val, 4.4f * scale);
                    float valW = isSelected ? (iconLeftPad + circleSize + circleGap + strW + rightPad) : (strW + unselectedPad * 2.0f);

                    if (cx + valW > settingX + settingW && cx > settingX) {
                        cx = settingX;
                        cy += chipH + chipSpacing;
                    }

                    if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, cx, cy, valW, chipH)
                            && cy >= clipTop && cy + chipH <= clipBottom) {
                        subSetting.set(!subSetting.getValue());
                        return true;
                    }

                    cx += valW + chipSpacing;
                }

                float chipsH = (cy - (y + headerH + 1.0f * scale)) + chipH;
                float totalH = (headerH + 1.0f * scale + chipsH + 1.8f * scale) * visProgress;
                y += totalH * expandProgress;
            }
            else if (setting instanceof StringSetting stringSetting) {
                float settingH = 10.5f * scale * visProgress;
                float actualH = settingH * expandProgress;
                if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, settingX, y, settingW, actualH)
                        && y >= clipTop && y + actualH <= clipBottom) {
                    MenuScreen.activeStringSetting = stringSetting;
                    MenuScreen.stringEditBuffer = stringSetting.getValue();
                    return true;
                }
                y += actualH;
            }
            else if (setting instanceof ColorSetting colorSetting) {
                float headerH = 10.5f * scale;
                float pickerH = 35.0f * scale;
                float paletteH = 42.0f * scale;
                colorSetting.pickerAnim.setDirection(colorSetting.pickerOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float pickerProgress = colorSetting.pickerAnim.getOutput();
                colorSetting.paletteAnim.setDirection(colorSetting.paletteOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float paletteProgress = colorSetting.paletteAnim.getOutput();
                float settingH = (headerH + pickerH * pickerProgress + paletteH * paletteProgress) * visProgress;
                float actualH = settingH * expandProgress;

                float colorBoxSize = 6.8f * scale;
                float plusButtonSize = 6.8f * scale;
                float spacing = 2.0f * scale;
                float colorBoxX = settingX + settingW - colorBoxSize - plusButtonSize - spacing;
                float plusButtonX = settingX + settingW - plusButtonSize;
                float colorBoxY = y + 1.0f * scale;

                if (button == 1 && y >= clipTop && y + actualH <= clipBottom) {

                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, colorBoxX, colorBoxY, colorBoxSize, colorBoxSize)) {
                        colorSetting.pickerOpen = !colorSetting.pickerOpen;
                        return true;
                    }
                }

                if (button == 0 && y >= clipTop && y + actualH <= clipBottom) {
                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, plusButtonX, colorBoxY, plusButtonSize, plusButtonSize)) {
                        colorSetting.paletteOpen = !colorSetting.paletteOpen;
                        return true;
                    }
                }

                if (button == 0 && colorSetting.paletteOpen && paletteProgress > 0.01f) {
                    float paletteStartY = y + headerH + pickerH * pickerProgress;
                    float paletteX = settingX + 2.0f * scale;
                    float paletteW = settingW - 4.0f * scale;
                    int colorsPerRow = 6;
                    float swatchSize = 6.0f * scale;
                    float swatchSpacing = 1.5f * scale;
                    float totalSwatchWidth = (swatchSize + swatchSpacing) * colorsPerRow - swatchSpacing;
                    float startX = paletteX + (paletteW - totalSwatchWidth) / 2.0f;

                    for (int i = 0; i < ColorSetting.PALETTE_COLORS.length; i++) {
                        int row = i / colorsPerRow;
                        int col = i % colorsPerRow;
                        float swatchX = startX + col * (swatchSize + swatchSpacing);
                        float swatchY = paletteStartY + 2.0f * scale + row * (swatchSize + swatchSpacing);

                        if (MathUtil.isHovered((float) mouseX, (float) mouseY, swatchX, swatchY, swatchSize, swatchSize)
                                && swatchY >= clipTop && swatchY + swatchSize <= clipBottom) {
                            colorSetting.setColor(ColorSetting.PALETTE_COLORS[i]);
                            return true;
                        }
                    }
                }

                if (button == 0 && colorSetting.pickerOpen && pickerProgress > 0.01f) {
                    float pickerStartY = y + headerH;
                    float barX = settingX + 2.0f * scale;
                    float barW = settingW - 4.0f * scale;
                    float barH = 4.0f * scale;
                    float barSpacing = 3.0f * scale;

                    float hueBarY = pickerStartY + 2.0f * scale;
                    float satBarY = hueBarY + barH + barSpacing;
                    float briBarY = satBarY + barH + barSpacing;

                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, barX, hueBarY, barW, barH)
                            && hueBarY >= clipTop && hueBarY + barH <= clipBottom) {
                        MenuScreen.draggingColor = colorSetting;
                        MenuScreen.draggingColorBar = 0;
                        MenuScreen.colorBarX = barX;
                        MenuScreen.colorBarW = barW;
                        return true;
                    }

                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, barX, satBarY, barW, barH)
                            && satBarY >= clipTop && satBarY + barH <= clipBottom) {
                        MenuScreen.draggingColor = colorSetting;
                        MenuScreen.draggingColorBar = 1;
                        MenuScreen.colorBarX = barX;
                        MenuScreen.colorBarW = barW;
                        return true;
                    }

                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, barX, briBarY, barW, barH)
                            && briBarY >= clipTop && briBarY + barH <= clipBottom) {
                        MenuScreen.draggingColor = colorSetting;
                        MenuScreen.draggingColorBar = 2;
                        MenuScreen.colorBarX = barX;
                        MenuScreen.colorBarW = barW;
                        return true;
                    }
                }

                y += actualH;
            }
        }

        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!MathUtil.isHovered((float) mouseX, (float) mouseY, bounds.x, bounds.y, bounds.z, bounds.w)) {
            return false;
        }

        float scrollSpeed = 22.0f * MenuScreen.S;
        scrollTarget -= (float) (amount * scrollSpeed);
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        return true;
    }
}
