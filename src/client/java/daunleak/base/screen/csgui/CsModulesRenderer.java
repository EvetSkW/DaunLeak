package daunleak.base.screen.csgui;

import daunleak.base.Client;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.api.settings.impl.*;
import daunleak.base.screen.MenuScreen;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.Keyboard;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.*;

public class CsModulesRenderer {

    private final Map<String, Animation> anims = new HashMap<>();
    private final IdentityHashMap<Setting<?>, Map<String, Animation>> settingAnims = new IdentityHashMap<>();

    // Active dropdown combobox with animation
    public static ModeSetting openDropdown = null;
    public static ModeSetting closingDropdown = null;
    public static float dropdownX, dropdownY, dropdownW, dropdownH;
    public static List<String> dropdownOptions = new ArrayList<>();
    private final Animation dropdownAnim = new EaseInOutQuad(180, 1, Direction.BACKWARDS);

    // Multi-select dropdown with animation
    public static MultiBooleanSetting openMultiDropdown = null;
    public static MultiBooleanSetting closingMultiDropdown = null;
    public static float multiDropdownX, multiDropdownY, multiDropdownW, multiDropdownH;
    private final Animation multiDropdownAnim = new EaseInOutQuad(180, 1, Direction.BACKWARDS);

    private Animation getAnim(String key) {
        return anims.computeIfAbsent(key, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    private Animation getSettingAnim(Setting<?> setting, String key) {
        return settingAnims.computeIfAbsent(setting, k -> new HashMap<>())
                .computeIfAbsent(key, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    public static String formatSliderValue(SliderSetting setting) {
        float val = setting.getValue();
        String name = setting.getName().toLowerCase();
        String numStr = (setting.increment == 1.0f || (val == (int) val)) ? String.valueOf((int) val) : String.format(Locale.US, "%.2f", val);

        if (name.contains("дистанц") || name.contains("расстоян") || name.contains("reach") || name.contains("range")) {
            return numStr + " блоков";
        } else if (name.contains("здоров") || name.contains("хп") || name.contains("hp") || name.contains("health")) {
            return numStr.replace('.', ',') + " хп";
        } else if (name.contains("кд") || name.contains("задержк") || name.contains("delay") || name.contains("тайм") || name.contains("time") || name.contains("время") || name.contains("мс") || name.contains("ms")) {
            return numStr + " мс";
        } else if (name.contains("шанс") || name.contains("процент") || name.contains("chance") || name.contains("percent") || name.contains("%")) {
            return numStr + " %";
        }
        return numStr;
    }

    public void render(DrawContext context, float startX, float startY, float width, float height,
                       float scrollOffset, Category category, String searchQuery,
                       double mouseX, double mouseY, float delta, float globalAlpha, float scale) {

        int hudColor = ThemeColor.getHudColor(globalAlpha);

        boolean searching = searchQuery != null && !searchQuery.trim().isEmpty();
        String q = searching ? searchQuery.trim().toLowerCase(Locale.ROOT) : "";

        List<Module> moduleList = new ArrayList<>();
        for (Module m : Client.get().moduleManager().values()) {
            if (!searching) {
                if (category != null && m.getCategory() != category) continue;
            } else {
                boolean matches = m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (m.getDesc() != null && m.getDesc().toLowerCase(Locale.ROOT).contains(q))
                        || m.getCategory().getName().toLowerCase(Locale.ROOT).contains(q);
                if (!matches) continue;
            }
            moduleList.add(m);
        }
        moduleList.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));

        if (searching && moduleList.isEmpty()) {
            float emptyY = startY + height / 2.0f - 5.0f * scale;
            Fonts.gt_regular.drawCentered("Ничего не найдено", startX + width / 2.0f, emptyY, 5.5f * scale, ColorUtil.getColor(160, 158, 175, (int) (globalAlpha * 255)));
        }

        int columns = 3;
        float spacing = 5.5f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;

        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = startY - scrollOffset;
        }

        Scissor.enable(startX - 2.0f * scale, startY, width + 4.0f * scale, height, 2);

        for (Module module : moduleList) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) {
                    targetCol = i;
                }
            }

            float cardX = startX + targetCol * (colWidth + spacing);
            float cardY = colY[targetCol];
            float cardW = colWidth;
            float cardH = calculateCardHeight(module, cardW, scale);

            if (cardY + cardH >= startY - 20.0f * scale && cardY <= startY + height + 20.0f * scale) {
                renderCard(context, module, cardX, cardY, cardW, cardH, (float) mouseX, (float) mouseY, globalAlpha, scale, hudColor);
            }

            colY[targetCol] += cardH + spacing;
        }

        Scissor.disable();

        // Render Animated Dropdown popup overlay
        renderOpenDropdown(globalAlpha, scale, (float) mouseX, (float) mouseY, hudColor);
        renderOpenMultiDropdown(globalAlpha, scale, (float) mouseX, (float) mouseY, hudColor);
    }

    public float getTotalContentHeight(Category category, String searchQuery, float width, float scale) {
        int columns = 3;
        float spacing = 5.5f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float[] colHeights = new float[columns];

        boolean searching = searchQuery != null && !searchQuery.trim().isEmpty();
        String q = searching ? searchQuery.trim().toLowerCase(Locale.ROOT) : "";

        for (Module m : Client.get().moduleManager().values()) {
            if (!searching) {
                if (category != null && m.getCategory() != category) continue;
            } else {
                boolean matches = m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (m.getDesc() != null && m.getDesc().toLowerCase(Locale.ROOT).contains(q))
                        || m.getCategory().getName().toLowerCase(Locale.ROOT).contains(q);
                if (!matches) continue;
            }

            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colHeights[i] < colHeights[targetCol]) {
                    targetCol = i;
                }
            }
            float h = calculateCardHeight(m, colWidth, scale);
            colHeights[targetCol] += h + spacing;
        }

        float maxH = 0;
        for (float ch : colHeights) {
            if (ch > maxH) maxH = ch;
        }
        return maxH;
    }

    private float calculateCardHeight(Module module, float cardW, float scale) {
        float headerH = 19.0f * scale;
        float settingsH = 4.0f * scale;

        for (Setting<?> setting : module.getSettings()) {
            if (!setting.getVisible().get()) continue;

            if (setting instanceof ModeSetting) {
                settingsH += 21.0f * scale;
            } else if (setting instanceof SliderSetting sliderSetting) {
                settingsH += (sliderSetting.getName().length() > 0 ? 17.5f : 14.0f) * scale;
            } else if (setting instanceof BooleanSetting) {
                settingsH += 13.5f * scale;
            } else if (setting instanceof MultiBooleanSetting) {
                settingsH += 21.0f * scale;
            } else if (setting instanceof ColorSetting cs) {
                settingsH += (cs.pickerOpen ? 42.0f : 13.0f) * scale;
            } else if (setting instanceof BindSetting) {
                settingsH += 13.0f * scale;
            } else if (setting instanceof StringSetting) {
                settingsH += 19.0f * scale;
            } else if (setting instanceof ButtonSetting) {
                settingsH += 14.0f * scale;
            }
        }

        return headerH + settingsH;
    }

    private void renderCard(DrawContext context, Module module, float x, float y, float w, float h,
                            float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {

        float cardRadius = 6.0f * scale;
        int cardBg = ColorUtil.getColor(20, 19, 26, (int) (globalAlpha * 240));

        boolean isCardHover = MathUtil.isHovered(mouseX, mouseY, x, y, w, h);
        Animation cardHoverAnim = getAnim(module.getName() + ":cardHover");
        cardHoverAnim.setDirection(isCardHover ? Direction.FORWARDS : Direction.BACKWARDS);
        float hoverP = cardHoverAnim.getOutput();

        // Card Background and Outline
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, cardRadius);

        int outlineColor = ColorUtil.getColor(40 + (int) (20 * hoverP), 38 + (int) (18 * hoverP), 52 + (int) (24 * hoverP), (int) (globalAlpha * 255));
        RenderUtil.Render2D.outline(x, y, w, h, 0.5f * scale, outlineColor, cardRadius);

        // Header
        renderCardHeader(module, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);

        // Settings
        float currentY = y + 19.0f * scale;
        for (Setting<?> setting : module.getSettings()) {
            if (!setting.getVisible().get()) continue;
            currentY += renderSetting(setting, x + 6.0f * scale, currentY, w - 12.0f * scale, mouseX, mouseY, globalAlpha, scale, hudColor);
        }
    }

    private void renderCardHeader(Module module, float x, float y, float w,
                                  float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float headerH = 18.0f * scale;
        float iconX = x + 5.5f * scale;
        float centerY = y + headerH / 2.0f;

        // Category icon from font on the left (vector, smooth)
        daunleak.base.utils.render.font.Font iconFont = module.getCategory().getIconFont();
        String iconStr = module.getCategory().getIcon();
        float iconFontSize = 8.5f * scale;
        float iconY = centerY - iconFont.getHeight(iconFontSize) / 2.0f + 0.3f * scale;
        iconFont.draw(iconStr, iconX, iconY, iconFontSize, ColorUtil.getColor(235, 230, 255, (int) (globalAlpha * 255)));

        // Module Name (always bright crisp white)
        float nameX = iconX + iconFont.getWidth(iconStr, iconFontSize) + 4.5f * scale;
        float nameFontSize = 5.2f * scale;
        int nameColor = ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255));

        Fonts.sf_bold.draw(module.getName(), nameX, centerY - Fonts.sf_bold.getHeight(nameFontSize) / 2.0f + 0.2f * scale, nameFontSize, nameColor);

        // Right side: Toggle Switch & Keybind
        float toggleW = 12.0f * scale;
        float toggleH = 6.8f * scale;
        float toggleX = x + w - toggleW - 5.5f * scale;
        float toggleY = centerY - toggleH / 2.0f;
        float toggleRadius = toggleH / 2.0f;

        Animation enableAnim = getAnim(module.getName() + ":enable");
        enableAnim.setDirection(module.isEnabled() ? Direction.FORWARDS : Direction.BACKWARDS);
        float enableP = enableAnim.getOutput();

        // Keybind badge (without keyboard icon)
        boolean isBinding = (MenuScreen.activeModuleBind == module);
        String keyStr = isBinding ? "..." : (module.getKey() > 0 ? Keyboard.keyName(module.getKey()) : "None");
        float kw = Fonts.gt_regular.getWidth(keyStr, 3.8f * scale);
        float badgeW = kw + 6.5f * scale;
        float badgeH = 7.5f * scale;
        float badgeX = toggleX - badgeW - 3.5f * scale;
        float badgeY = centerY - badgeH / 2.0f;

        // Keybind badge background
        int badgeBg = isBinding
                ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.25f)
                : ColorUtil.getColor(28, 27, 36, (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(badgeX, badgeY, badgeW, badgeH, badgeBg, 2.5f * scale);
        int badgeOutline = isBinding
                ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.8f)
                : ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200));
        RenderUtil.Render2D.outline(badgeX, badgeY, badgeW, badgeH, 0.4f * scale, badgeOutline, 2.5f * scale);

        Fonts.gt_regular.drawCentered(keyStr, badgeX + badgeW / 2.0f, badgeY + (badgeH - Fonts.gt_regular.getHeight(3.8f * scale)) / 2.0f + 0.1f * scale, 3.8f * scale,
                isBinding ? ColorUtil.multAlpha(hudColor, globalAlpha) : ColorUtil.getColor(230, 228, 245, (int) (globalAlpha * 255)));

        // Toggle Switch Track
        int offTrack = ColorUtil.getColor(35, 33, 44, (int) (globalAlpha * 255));
        int onTrack = ColorUtil.multAlpha(hudColor, globalAlpha);
        int trackCol = ColorUtil.overCol(offTrack, onTrack, enableP);

        if (enableP > 0.05f) {
            RenderUtil.Render2D.glow(toggleX, toggleY, toggleW, toggleH, ColorUtil.multAlpha(hudColor, globalAlpha * enableP * 0.35f), toggleRadius, 6, 1);
        }
        RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH, trackCol, toggleRadius);
        RenderUtil.Render2D.outline(toggleX, toggleY, toggleW, toggleH, 0.4f * scale, ColorUtil.getColor(52, 50, 68, (int) (globalAlpha * 180)), toggleRadius);

        // Toggle Switch Knob
        float knobSize = 4.8f * scale;
        float knobMargin = 1.0f * scale;
        float minKnobX = toggleX + knobMargin;
        float maxKnobX = toggleX + toggleW - knobMargin - knobSize;
        float knobX = minKnobX + (maxKnobX - minKnobX) * enableP;
        float knobY = toggleY + (toggleH - knobSize) / 2.0f;

        int offKnob = ColorUtil.getColor(95, 93, 112, (int) (globalAlpha * 255));
        int onKnob = ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255));
        int knobCol = ColorUtil.overCol(offKnob, onKnob, enableP);

        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, knobCol, knobSize / 2.0f);
    }

    private float renderSetting(Setting<?> setting, float x, float y, float w,
                                float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {

        if (setting instanceof ModeSetting modeSetting) {
            return renderModeSetting(modeSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof SliderSetting sliderSetting) {
            return renderSliderSetting(sliderSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof BooleanSetting boolSetting) {
            return renderBooleanSetting(boolSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof MultiBooleanSetting multiSetting) {
            return renderMultiBooleanSetting(multiSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof ColorSetting colorSetting) {
            return renderColorSetting(colorSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof BindSetting bindSetting) {
            return renderBindSetting(bindSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof StringSetting stringSetting) {
            return renderStringSetting(stringSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        } else if (setting instanceof ButtonSetting buttonSetting) {
            return renderButtonSetting(buttonSetting, x, y, w, mouseX, mouseY, globalAlpha, scale, hudColor);
        }

        return 0;
    }

    private float renderModeSetting(ModeSetting setting, float x, float y, float w,
                                    float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        Fonts.gt_regular.draw(setting.getName(), x, y + 0.5f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        float boxY = y + 7.0f * scale;
        float boxH = 12.0f * scale;
        float boxRadius = 3.5f * scale;

        if (openDropdown == setting) {
            dropdownX = x;
            dropdownY = boxY + boxH + 1.5f * scale;
            dropdownW = w;
        }

        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x, boxY, w, boxH);
        Animation hoverAnim = getSettingAnim(setting, "hover");
        hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
        float hoverP = hoverAnim.getOutput();

        int boxBg = ColorUtil.getColor(28 + (int) (5 * hoverP), 27 + (int) (5 * hoverP), 36 + (int) (6 * hoverP), (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(x, boxY, w, boxH, boxBg, boxRadius);
        RenderUtil.Render2D.outline(x, boxY, w, boxH, 0.4f * scale,
                ColorUtil.getColor(48 + (int) (20 * hoverP), 46 + (int) (18 * hoverP), 62 + (int) (22 * hoverP), (int) (globalAlpha * 255)), boxRadius);

        // Filter lines icon on left
        drawFilterIcon(x + 4.0f * scale, boxY + boxH / 2.0f - 2.5f * scale, 5.0f * scale, scale, ColorUtil.getColor(200, 198, 220, (int) (globalAlpha * 255)));

        // Mode value text
        float valFontSize = 4.4f * scale;
        Fonts.gt_regular.draw(setting.getValue(), x + 12.0f * scale, boxY + (boxH - Fonts.gt_regular.getHeight(valFontSize)) / 2.0f + 0.1f * scale,
                valFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        // Chevron down on right
        drawChevronDown(x + w - 7.5f * scale, boxY + boxH / 2.0f - 1.5f * scale, 3.5f * scale, scale, ColorUtil.getColor(200, 198, 220, (int) (globalAlpha * 255)));

        return 21.0f * scale;
    }

    private float renderSliderSetting(SliderSetting setting, float x, float y, float w,
                                      float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        Fonts.gt_regular.draw(setting.getName(), x, y + 0.5f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        // Formatted Value on right in accent color
        String valStr = formatSliderValue(setting);
        float valW = Fonts.gt_regular.getWidth(valStr, 4.4f * scale);
        Fonts.gt_regular.draw(valStr, x + w - valW, y + 0.5f * scale, 4.4f * scale, ColorUtil.multAlpha(hudColor, globalAlpha));

        // Slider track below
        float trackY = y + 8.5f * scale;
        float trackH = 2.2f * scale;
        float trackRadius = trackH / 2.0f;

        setting.getAnimation().update();
        float percent = MathHelper.clamp((setting.getValue() - setting.min) / (setting.max - setting.min), 0.0f, 1.0f);
        setting.getAnimation().run(percent, 0.08f, Easings.LINEAR);
        float prog = (float) setting.getAnimation().get();

        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x - 2.0f * scale, trackY - 3.0f * scale, w + 4.0f * scale, trackH + 6.0f * scale);
        Animation sliderAnim = getSettingAnim(setting, "hover");
        sliderAnim.setDirection((isHover || MenuScreen.draggingSlider == setting) ? Direction.FORWARDS : Direction.BACKWARDS);
        float hoverP = sliderAnim.getOutput();

        // Track background
        RenderUtil.Render2D.rect(x, trackY, w, trackH, ColorUtil.getColor(35, 33, 44, (int) (globalAlpha * 255)), trackRadius);

        // Filled progress
        if (prog > 0.01f) {
            RenderUtil.Render2D.glow(x, trackY - 0.5f * scale, w * prog, trackH + 1.0f * scale,
                    ColorUtil.multAlpha(hudColor, globalAlpha * 0.3f), trackRadius, 6, 1);
            RenderUtil.Render2D.rect(x, trackY, w * prog, trackH, ColorUtil.multAlpha(hudColor, globalAlpha), trackRadius);
        }

        // Thumb circle dot
        float thumbSize = (3.6f + 0.6f * hoverP) * scale;
        float thumbX = x + w * prog - thumbSize / 2.0f;
        float thumbY = trackY + trackH / 2.0f - thumbSize / 2.0f;

        if (hoverP > 0.05f || MenuScreen.draggingSlider == setting) {
            RenderUtil.Render2D.glow(thumbX - 1.0f * scale, thumbY - 1.0f * scale, thumbSize + 2.0f * scale, thumbSize + 2.0f * scale,
                    ColorUtil.multAlpha(hudColor, globalAlpha * 0.4f), thumbSize / 2.0f, 6, 1);
        }
        RenderUtil.Render2D.rect(thumbX, thumbY, thumbSize, thumbSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), thumbSize / 2.0f);

        return 16.5f * scale;
    }

    private float renderBooleanSetting(BooleanSetting setting, float x, float y, float w,
                                       float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        float toggleW = 10.5f * scale;
        float toggleH = 6.0f * scale;
        float toggleX = x + w - toggleW;
        float toggleY = y + 1.2f * scale;
        float toggleRadius = toggleH / 2.0f;

        Fonts.gt_regular.draw(setting.getName(), x, y + 1.2f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        Animation checkAnim = getSettingAnim(setting, "check");
        checkAnim.setDirection(setting.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
        float checkP = checkAnim.getOutput();

        int offTrack = ColorUtil.getColor(35, 33, 44, (int) (globalAlpha * 255));
        int onTrack = ColorUtil.multAlpha(hudColor, globalAlpha);
        int trackCol = ColorUtil.overCol(offTrack, onTrack, checkP);

        if (checkP > 0.05f) {
            RenderUtil.Render2D.glow(toggleX, toggleY, toggleW, toggleH,
                    ColorUtil.multAlpha(hudColor, globalAlpha * checkP * 0.35f), toggleRadius, 6, 1);
        }
        RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH, trackCol, toggleRadius);
        RenderUtil.Render2D.outline(toggleX, toggleY, toggleW, toggleH, 0.4f * scale,
                ColorUtil.getColor(52, 50, 68, (int) (globalAlpha * 180)), toggleRadius);

        float knobSize = 4.2f * scale;
        float knobMargin = 0.9f * scale;
        float minKnobX = toggleX + knobMargin;
        float maxKnobX = toggleX + toggleW - knobMargin - knobSize;
        float knobX = minKnobX + (maxKnobX - minKnobX) * checkP;
        float knobY = toggleY + (toggleH - knobSize) / 2.0f;

        int offKnob = ColorUtil.getColor(95, 93, 112, (int) (globalAlpha * 255));
        int onKnob = ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255));
        int knobCol = ColorUtil.overCol(offKnob, onKnob, checkP);

        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, knobCol, knobSize / 2.0f);

        return 13.5f * scale;
    }

    private float renderMultiBooleanSetting(MultiBooleanSetting setting, float x, float y, float w,
                                            float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        Fonts.gt_regular.draw(setting.getName(), x, y + 0.5f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        float boxY = y + 7.0f * scale;
        float boxH = 12.0f * scale;
        float boxRadius = 3.5f * scale;

        if (openMultiDropdown == setting) {
            multiDropdownX = x;
            multiDropdownY = boxY + boxH + 1.5f * scale;
            multiDropdownW = w;
        }

        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x, boxY, w, boxH);
        Animation hoverAnim = getSettingAnim(setting, "hover");
        hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
        float hoverP = hoverAnim.getOutput();

        int boxBg = ColorUtil.getColor(28 + (int) (5 * hoverP), 27 + (int) (5 * hoverP), 36 + (int) (6 * hoverP), (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(x, boxY, w, boxH, boxBg, boxRadius);
        RenderUtil.Render2D.outline(x, boxY, w, boxH, 0.4f * scale,
                ColorUtil.getColor(48 + (int) (20 * hoverP), 46 + (int) (18 * hoverP), 62 + (int) (22 * hoverP), (int) (globalAlpha * 255)), boxRadius);

        drawFilterIcon(x + 4.0f * scale, boxY + boxH / 2.0f - 2.5f * scale, 5.0f * scale, scale, ColorUtil.getColor(200, 198, 220, (int) (globalAlpha * 255)));

        List<String> enabledNames = new ArrayList<>();
        for (BooleanSetting s : setting.getValues()) {
            if (s.getValue()) enabledNames.add(s.getName());
        }
        String summaryStr = enabledNames.isEmpty() ? "Ничего" : String.join(", ", enabledNames);

        float valFontSize = 4.4f * scale;
        float textX = x + 12.0f * scale;
        float maxTextW = w - 22.0f * scale;
        Fonts.gt_regular.drawFadingText(summaryStr, textX, boxY + (boxH - Fonts.gt_regular.getHeight(valFontSize)) / 2.0f + 0.1f * scale,
                maxTextW, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), valFontSize);

        drawChevronDown(x + w - 7.5f * scale, boxY + boxH / 2.0f - 1.5f * scale, 3.5f * scale, scale, ColorUtil.getColor(200, 198, 220, (int) (globalAlpha * 255)));

        return 21.0f * scale;
    }

    private float renderColorSetting(ColorSetting setting, float x, float y, float w,
                                     float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        float boxSize = 7.5f * scale;
        float boxX = x + w - boxSize;
        float boxY = y + 1.0f * scale;

        Fonts.gt_regular.draw(setting.getName(), x, y + 1.0f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        RenderUtil.Render2D.rect(boxX, boxY, boxSize, boxSize, ColorUtil.multAlpha(setting.getValue(), globalAlpha), 2.5f * scale);
        RenderUtil.Render2D.outline(boxX, boxY, boxSize, boxSize, 0.4f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 100)), 2.5f * scale);

        if (setting.pickerOpen) {
            float barY = y + 12.0f * scale;
            float barW = w;
            float barH = 4.0f * scale;

            for (int i = 0; i < (int) barW; i++) {
                float hue = i / barW;
                int col = java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f);
                RenderUtil.Render2D.rect(x + i, barY, 1, barH, ColorUtil.multAlpha(col, globalAlpha), 0);
            }
            float thumbX = x + barW * setting.getHue() - 1.5f * scale;
            RenderUtil.Render2D.rect(thumbX, barY - 1.0f * scale, 3.0f * scale, barH + 2.0f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), 1.5f * scale);

            return 42.0f * scale;
        }

        return 13.0f * scale;
    }

    private float renderBindSetting(BindSetting setting, float x, float y, float w,
                                    float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        Fonts.gt_regular.draw(setting.getName(), x, y + 1.0f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        boolean isListening = (MenuScreen.activeBind == setting);
        String keyStr = isListening ? "..." : (setting.get() == -1 ? "None" : Keyboard.keyName(setting.get()));
        float kw = Fonts.gt_regular.getWidth(keyStr, 4.0f * scale);
        float badgeW = kw + 6.0f * scale;
        float badgeH = 7.5f * scale;
        float badgeX = x + w - badgeW;
        float badgeY = y + 0.5f * scale;

        int bg = isListening ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.35f) : ColorUtil.getColor(28, 27, 36, (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(badgeX, badgeY, badgeW, badgeH, bg, 2.5f * scale);
        RenderUtil.Render2D.outline(badgeX, badgeY, badgeW, badgeH, 0.4f * scale,
                isListening ? ColorUtil.multAlpha(hudColor, globalAlpha) : ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 2.5f * scale);
        Fonts.gt_regular.draw(keyStr, badgeX + 3.0f * scale, badgeY + 1.2f * scale, 4.0f * scale,
                isListening ? ColorUtil.multAlpha(hudColor, globalAlpha) : ColorUtil.getColor(230, 228, 245, (int) (globalAlpha * 255)));

        return 13.0f * scale;
    }

    private float renderStringSetting(StringSetting setting, float x, float y, float w,
                                      float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float titleFontSize = 4.8f * scale;
        Fonts.gt_regular.draw(setting.getName(), x, y + 0.5f * scale, titleFontSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        float boxY = y + 7.0f * scale;
        float boxH = 11.0f * scale;
        boolean isEditing = (MenuScreen.activeStringSetting == setting);
        String text = isEditing ? MenuScreen.stringEditBuffer + "_" : setting.getValue();

        RenderUtil.Render2D.rect(x, boxY, w, boxH, ColorUtil.getColor(28, 27, 36, (int) (globalAlpha * 255)), 2.5f * scale);
        RenderUtil.Render2D.outline(x, boxY, w, boxH, 0.4f * scale,
                isEditing ? ColorUtil.multAlpha(hudColor, globalAlpha) : ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 2.5f * scale);
        Fonts.gt_regular.draw(text, x + 4.0f * scale, boxY + 2.0f * scale, 4.2f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        return 19.0f * scale;
    }

    private float renderButtonSetting(ButtonSetting setting, float x, float y, float w,
                                      float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float btnH = 10.5f * scale;
        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x, y + 1.0f * scale, w, btnH);
        int bg = ColorUtil.getColor(32 + (int) (8 * (isHover ? 1 : 0)), 31, 42, (int) (globalAlpha * 255));

        RenderUtil.Render2D.rect(x, y + 1.0f * scale, w, btnH, bg, 3.0f * scale);
        RenderUtil.Render2D.outline(x, y + 1.0f * scale, w, btnH, 0.4f * scale,
                isHover ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.8f) : ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 3.0f * scale);
        Fonts.gt_regular.drawCentered(setting.getName(), x + w / 2.0f, y + 3.0f * scale, 4.4f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));

        return 14.0f * scale;
    }

    // Dropdown popups with smooth open/close animation and neutral selection background
    private void renderOpenDropdown(float globalAlpha, float scale, float mouseX, float mouseY, int hudColor) {
        dropdownAnim.setDirection(openDropdown != null ? Direction.FORWARDS : Direction.BACKWARDS);
        float p = dropdownAnim.getOutput();

        if (p <= 0.01f) {
            closingDropdown = null;
            return;
        }

        ModeSetting target = openDropdown != null ? openDropdown : closingDropdown;
        if (target == null || dropdownOptions.isEmpty()) return;

        float itemH = 11.5f * scale;
        float maxH = dropdownOptions.size() * itemH + 3.0f * scale;
        float currentH = maxH * p;
        float radius = 4.0f * scale;

        RenderUtil.Render2D.glow(dropdownX, dropdownY, dropdownW, currentH, ColorUtil.getColor(0, 0.25f * globalAlpha * p), radius, 10, 1);
        RenderUtil.Render2D.rect(dropdownX, dropdownY, dropdownW, currentH, ColorUtil.getColor(22, 21, 29, (int) (globalAlpha * p * 255)), radius);
        RenderUtil.Render2D.outline(dropdownX, dropdownY, dropdownW, currentH, 0.5f * scale, ColorUtil.getColor(52, 50, 68, (int) (globalAlpha * p * 255)), radius);

        Scissor.enable(dropdownX - 2.0f * scale, dropdownY, dropdownW + 4.0f * scale, currentH, 2);

        float itemY = dropdownY + 1.5f * scale;
        for (String opt : dropdownOptions) {
            boolean isHover = MathUtil.isHovered(mouseX, mouseY, dropdownX, itemY, dropdownW, itemH);
            boolean isSelected = opt.equals(target.getValue());

            if (isSelected) {
                // Background slightly brighter than panel background (not theme color)
                int bg = ColorUtil.getColor(36, 35, 48, (int) (globalAlpha * p * 255));
                RenderUtil.Render2D.rect(dropdownX + 2.0f * scale, itemY, dropdownW - 4.0f * scale, itemH, bg, 2.5f * scale);
                RenderUtil.Render2D.outline(dropdownX + 2.0f * scale, itemY, dropdownW - 4.0f * scale, itemH, 0.4f * scale,
                        ColorUtil.getColor(58, 56, 75, (int) (globalAlpha * p * 255)), 2.5f * scale);
            } else if (isHover) {
                int bg = ColorUtil.getColor(28, 27, 38, (int) (globalAlpha * p * 255));
                RenderUtil.Render2D.rect(dropdownX + 2.0f * scale, itemY, dropdownW - 4.0f * scale, itemH, bg, 2.5f * scale);
            }

            int textColor = isSelected
                    ? ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * p * 255))
                    : ColorUtil.getColor(235, 233, 245, (int) (globalAlpha * p * 255));
            Fonts.gt_regular.draw(opt, dropdownX + 6.0f * scale, itemY + (itemH - Fonts.gt_regular.getHeight(4.4f * scale)) / 2.0f + 0.1f * scale,
                    4.4f * scale, textColor);

            itemY += itemH;
        }

        Scissor.disable();
    }

    private void renderOpenMultiDropdown(float globalAlpha, float scale, float mouseX, float mouseY, int hudColor) {
        multiDropdownAnim.setDirection(openMultiDropdown != null ? Direction.FORWARDS : Direction.BACKWARDS);
        float p = multiDropdownAnim.getOutput();

        if (p <= 0.01f) {
            closingMultiDropdown = null;
            return;
        }

        MultiBooleanSetting target = openMultiDropdown != null ? openMultiDropdown : closingMultiDropdown;
        if (target == null) return;

        Collection<BooleanSetting> options = target.getValues();
        if (options.isEmpty()) return;

        float itemH = 11.5f * scale;
        float maxH = options.size() * itemH + 3.0f * scale;
        float currentH = maxH * p;
        float radius = 4.0f * scale;

        RenderUtil.Render2D.glow(multiDropdownX, multiDropdownY, multiDropdownW, currentH, ColorUtil.getColor(0, 0.25f * globalAlpha * p), radius, 10, 1);
        RenderUtil.Render2D.rect(multiDropdownX, multiDropdownY, multiDropdownW, currentH, ColorUtil.getColor(22, 21, 29, (int) (globalAlpha * p * 255)), radius);
        RenderUtil.Render2D.outline(multiDropdownX, multiDropdownY, multiDropdownW, currentH, 0.5f * scale, ColorUtil.getColor(52, 50, 68, (int) (globalAlpha * p * 255)), radius);

        Scissor.enable(multiDropdownX - 2.0f * scale, multiDropdownY, multiDropdownW + 4.0f * scale, currentH, 2);

        float itemY = multiDropdownY + 1.5f * scale;
        for (BooleanSetting opt : options) {
            boolean isHover = MathUtil.isHovered(mouseX, mouseY, multiDropdownX, itemY, multiDropdownW, itemH);
            boolean isSelected = opt.getValue();

            if (isSelected) {
                int bg = ColorUtil.getColor(36, 35, 48, (int) (globalAlpha * p * 255));
                RenderUtil.Render2D.rect(multiDropdownX + 2.0f * scale, itemY, multiDropdownW - 4.0f * scale, itemH, bg, 2.5f * scale);
                RenderUtil.Render2D.outline(multiDropdownX + 2.0f * scale, itemY, multiDropdownW - 4.0f * scale, itemH, 0.4f * scale,
                        ColorUtil.getColor(58, 56, 75, (int) (globalAlpha * p * 255)), 2.5f * scale);
            } else if (isHover) {
                int bg = ColorUtil.getColor(28, 27, 38, (int) (globalAlpha * p * 255));
                RenderUtil.Render2D.rect(multiDropdownX + 2.0f * scale, itemY, multiDropdownW - 4.0f * scale, itemH, bg, 2.5f * scale);
            }

            int textColor = isSelected
                    ? ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * p * 255))
                    : ColorUtil.getColor(235, 233, 245, (int) (globalAlpha * p * 255));
            Fonts.gt_regular.draw(opt.getName(), multiDropdownX + 6.0f * scale, itemY + (itemH - Fonts.gt_regular.getHeight(4.4f * scale)) / 2.0f + 0.1f * scale,
                    4.4f * scale, textColor);

            itemY += itemH;
        }

        Scissor.disable();
    }

    // Input handlers
    public boolean mouseClicked(float mouseX, float mouseY, int button, float startX, float startY, float width, float height,
                                float scrollOffset, Category category, String searchQuery, float scale) {

        // Check Open dropdowns first!
        if (openDropdown != null) {
            float itemH = 11.5f * scale;
            float totalH = dropdownOptions.size() * itemH + 3.0f * scale;
            if (MathUtil.isHovered(mouseX, mouseY, dropdownX, dropdownY, dropdownW, totalH)) {
                float itemY = dropdownY + 1.5f * scale;
                for (String opt : dropdownOptions) {
                    if (MathUtil.isHovered(mouseX, mouseY, dropdownX, itemY, dropdownW, itemH)) {
                        openDropdown.set(opt);
                        GuiSounds.button();
                        closingDropdown = openDropdown;
                        openDropdown = null;
                        return true;
                    }
                    itemY += itemH;
                }
            }
            closingDropdown = openDropdown;
            openDropdown = null;
            return true;
        }

        if (openMultiDropdown != null) {
            Collection<BooleanSetting> options = openMultiDropdown.getValues();
            float itemH = 11.5f * scale;
            float totalH = options.size() * itemH + 3.0f * scale;
            if (MathUtil.isHovered(mouseX, mouseY, multiDropdownX, multiDropdownY, multiDropdownW, totalH)) {
                float itemY = multiDropdownY + 1.5f * scale;
                for (BooleanSetting opt : options) {
                    if (MathUtil.isHovered(mouseX, mouseY, multiDropdownX, itemY, multiDropdownW, itemH)) {
                        opt.set(!opt.getValue());
                        GuiSounds.toggle(opt.getValue());
                        return true;
                    }
                    itemY += itemH;
                }
            }
            closingMultiDropdown = openMultiDropdown;
            openMultiDropdown = null;
            return true;
        }

        if (!MathUtil.isHovered(mouseX, mouseY, startX, startY, width, height)) {
            return false;
        }

        int columns = 3;
        float spacing = 5.5f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = startY - scrollOffset;
        }

        boolean searching = searchQuery != null && !searchQuery.trim().isEmpty();
        String q = searching ? searchQuery.trim().toLowerCase(Locale.ROOT) : "";

        List<Module> moduleList = new ArrayList<>();
        for (Module m : Client.get().moduleManager().values()) {
            if (!searching) {
                if (category != null && m.getCategory() != category) continue;
            } else {
                boolean matches = m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (m.getDesc() != null && m.getDesc().toLowerCase(Locale.ROOT).contains(q))
                        || m.getCategory().getName().toLowerCase(Locale.ROOT).contains(q);
                if (!matches) continue;
            }
            moduleList.add(m);
        }
        moduleList.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));

        for (Module module : moduleList) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) targetCol = i;
            }

            float cardX = startX + targetCol * (colWidth + spacing);
            float cardY = colY[targetCol];
            float cardW = colWidth;
            float cardH = calculateCardHeight(module, cardW, scale);

            if (MathUtil.isHovered(mouseX, mouseY, cardX, cardY, cardW, cardH)) {
                // Header click: Toggle Switch or Keybind
                float headerH = 18.0f * scale;
                if (MathUtil.isHovered(mouseX, mouseY, cardX, cardY, cardW, headerH)) {
                    float toggleW = 12.0f * scale;
                    float toggleH = 6.8f * scale;
                    float toggleX = cardX + cardW - toggleW - 5.5f * scale;
                    float centerY = cardY + headerH / 2.0f;

                    // Toggle button
                    if (MathUtil.isHovered(mouseX, mouseY, toggleX - 2.0f * scale, centerY - toggleH / 2.0f - 2.0f * scale, toggleW + 4.0f * scale, toggleH + 4.0f * scale)) {
                        module.toggle();
                        GuiSounds.toggle(module.isEnabled());
                        return true;
                    }

                    // Keybind badge
                    String keyStr = module.getKey() > 0 ? Keyboard.keyName(module.getKey()) : "None";
                    float kw = Fonts.gt_regular.getWidth(keyStr, 3.8f * scale);
                    float badgeW = kw + 9.0f * scale;
                    float badgeH = 7.5f * scale;
                    float badgeX = toggleX - badgeW - 3.5f * scale;
                    float badgeY = centerY - badgeH / 2.0f;

                    if (MathUtil.isHovered(mouseX, mouseY, badgeX, badgeY, badgeW, badgeH)) {
                        MenuScreen.activeModuleBind = module;
                        GuiSounds.button();
                        return true;
                    }

                    // Clicking header toggles module
                    module.toggle();
                    GuiSounds.toggle(module.isEnabled());
                    return true;
                }

                // Settings click
                float currentY = cardY + 19.0f * scale;
                for (Setting<?> setting : module.getSettings()) {
                    if (!setting.getVisible().get()) continue;

                    if (setting instanceof ModeSetting modeSetting) {
                        float boxY = currentY + 7.0f * scale;
                        float boxH = 12.0f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, boxY, cardW - 12.0f * scale, boxH)) {
                            openDropdown = modeSetting;
                            dropdownX = cardX + 6.0f * scale;
                            dropdownY = boxY + boxH + 1.0f * scale;
                            dropdownW = cardW - 12.0f * scale;
                            dropdownOptions = modeSetting.values;
                            GuiSounds.expand(true);
                            return true;
                        }
                        currentY += 21.0f * scale;
                    } else if (setting instanceof SliderSetting sliderSetting) {
                        float trackY = currentY + 8.5f * scale;
                        float trackH = 4.0f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 4.0f * scale, trackY - 3.0f * scale, cardW - 8.0f * scale, trackH + 6.0f * scale)) {
                            MenuScreen.draggingSlider = sliderSetting;
                            MenuScreen.sliderTrackX = cardX + 6.0f * scale;
                            MenuScreen.sliderTrackW = cardW - 12.0f * scale;
                            float percent = MathHelper.clamp((mouseX - MenuScreen.sliderTrackX) / MenuScreen.sliderTrackW, 0, 1);
                            float val = sliderSetting.min + (sliderSetting.max - sliderSetting.min) * percent;
                            if (sliderSetting.increment > 0) {
                                val = Math.round(val / sliderSetting.increment) * sliderSetting.increment;
                            }
                            sliderSetting.set(MathHelper.clamp(val, sliderSetting.min, sliderSetting.max));
                            GuiSounds.sliderGrab();
                            return true;
                        }
                        currentY += 16.5f * scale;
                    } else if (setting instanceof BooleanSetting boolSetting) {
                        float boxSize = 7.5f * scale;
                        float boxX = cardX + cardW - 6.0f * scale - boxSize;
                        float boxY = currentY + 1.5f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, currentY, cardW - 12.0f * scale, 13.5f * scale)) {
                            boolSetting.set(!boolSetting.getValue());
                            GuiSounds.toggle(boolSetting.getValue());
                            return true;
                        }
                        currentY += 13.5f * scale;
                    } else if (setting instanceof MultiBooleanSetting multiSetting) {
                        float boxY = currentY + 7.0f * scale;
                        float boxH = 12.0f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, boxY, cardW - 12.0f * scale, boxH)) {
                            openMultiDropdown = multiSetting;
                            multiDropdownX = cardX + 6.0f * scale;
                            multiDropdownY = boxY + boxH + 1.0f * scale;
                            multiDropdownW = cardW - 12.0f * scale;
                            GuiSounds.expand(true);
                            return true;
                        }
                        currentY += 21.0f * scale;
                    } else if (setting instanceof ColorSetting colorSetting) {
                        float boxSize = 7.5f * scale;
                        float boxX = cardX + cardW - 6.0f * scale - boxSize;
                        float boxY = currentY + 1.0f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, boxX, boxY, boxSize, boxSize)) {
                            colorSetting.pickerOpen = !colorSetting.pickerOpen;
                            GuiSounds.expand(colorSetting.pickerOpen);
                            return true;
                        }
                        if (colorSetting.pickerOpen) {
                            float barY = currentY + 12.0f * scale;
                            float barW = cardW - 12.0f * scale;
                            float barH = 4.0f * scale;
                            if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, barY, barW, barH)) {
                                float hue = MathHelper.clamp((mouseX - (cardX + 6.0f * scale)) / barW, 0, 1);
                                colorSetting.setHue(hue);
                                colorSetting.set(colorSetting.getColor());
                                return true;
                            }
                            currentY += 42.0f * scale;
                        } else {
                            currentY += 13.0f * scale;
                        }
                    } else if (setting instanceof BindSetting bindSetting) {
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, currentY, cardW - 12.0f * scale, 13.0f * scale)) {
                            MenuScreen.activeBind = bindSetting;
                            GuiSounds.button();
                            return true;
                        }
                        currentY += 13.0f * scale;
                    } else if (setting instanceof StringSetting stringSetting) {
                        float boxY = currentY + 7.0f * scale;
                        float boxH = 11.0f * scale;
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, boxY, cardW - 12.0f * scale, boxH)) {
                            MenuScreen.activeStringSetting = stringSetting;
                            MenuScreen.stringEditBuffer = stringSetting.getValue();
                            GuiSounds.editStart();
                            return true;
                        }
                        currentY += 19.0f * scale;
                    } else if (setting instanceof ButtonSetting buttonSetting) {
                        if (MathUtil.isHovered(mouseX, mouseY, cardX + 6.0f * scale, currentY + 1.0f * scale, cardW - 12.0f * scale, 10.5f * scale)) {
                            buttonSetting.press();
                            GuiSounds.button();
                            return true;
                        }
                        currentY += 14.0f * scale;
                    }
                }
                return true;
            }

            colY[targetCol] += cardH + spacing;
        }

        return false;
    }

    // Vector drawing helpers for icons
    private static void drawSpeakerIcon(float x, float y, float size, float scale, int color) {
        float h = size * 0.7f;
        // Speaker cone
        RenderUtil.Render2D.rect(x, y + h * 0.25f, size * 0.25f, h * 0.5f, color, 0.5f * scale);
        // Triangle cone & waves
        RenderUtil.Render2D.rect(x + size * 0.25f, y + h * 0.15f, size * 0.25f, h * 0.7f, color, 0.5f * scale);
        // Sound waves
        RenderUtil.Render2D.rect(x + size * 0.65f, y + h * 0.2f, 0.8f * scale, h * 0.6f, color, 0.4f * scale);
        RenderUtil.Render2D.rect(x + size * 0.85f, y + h * 0.05f, 0.8f * scale, h * 0.9f, color, 0.4f * scale);
    }

    private static void drawKeyboardIcon(float x, float y, float size, float scale, int color) {
        RenderUtil.Render2D.outline(x, y, size * 1.3f, size, 0.4f * scale, color, 0.8f * scale);
        RenderUtil.Render2D.rect(x + 0.8f * scale, y + 0.8f * scale, 0.6f * scale, 0.6f * scale, color, 0);
        RenderUtil.Render2D.rect(x + 1.8f * scale, y + 0.8f * scale, 0.6f * scale, 0.6f * scale, color, 0);
        RenderUtil.Render2D.rect(x + 2.8f * scale, y + 0.8f * scale, 0.6f * scale, 0.6f * scale, color, 0);
        RenderUtil.Render2D.rect(x + 1.0f * scale, y + 2.0f * scale, 2.2f * scale, 0.6f * scale, color, 0);
    }

    private static void drawFilterIcon(float x, float y, float size, float scale, int color) {
        RenderUtil.Render2D.rect(x, y, size, 0.8f * scale, color, 0.4f * scale);
        RenderUtil.Render2D.rect(x + size * 0.15f, y + 1.8f * scale, size * 0.7f, 0.8f * scale, color, 0.4f * scale);
        RenderUtil.Render2D.rect(x + size * 0.3f, y + 3.6f * scale, size * 0.4f * scale, 0.8f * scale, color, 0.4f * scale);
    }

    private static void drawChevronDown(float x, float y, float size, float scale, int color) {
        float t = 0.65f * scale;
        drawLine(x, y, x + size / 2.0f, y + size / 2.0f, t, color);
        drawLine(x + size / 2.0f, y + size / 2.0f, x + size, y, t, color);
    }

    private static void drawCheckmark(float boxX, float boxY, float boxSize, float scale, int color) {
        float t = 0.75f * scale;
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
