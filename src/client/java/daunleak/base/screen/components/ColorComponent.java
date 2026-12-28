package daunleak.base.screen.components;

import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import java.awt.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

public class ColorComponent {

    final ColorSetting colorSetting;
    float colorRectX, colorRectY, colorRectWidth, colorRectHeight;

    float pickerX, pickerY, pickerWidth, pickerHeight;
    float sliderX, sliderY, sliderWidth, sliderHeight;

    final float padding = 5;
    float textX, textY;

    boolean panelOpened;
    boolean draggingHue, draggingPicker;

    private final Animation heightAnimation = new EaseInOutQuad(350, 1, Direction.BACKWARDS);
    private final Animation alphaAnimation = new EaseInOutQuad(350, 1, Direction.BACKWARDS);

    private static final float CLOSED_HEIGHT = 18f;
    private static final float OPENED_HEIGHT = 138f;

    private static int clipboardColor = -1;

    private float x, y, width, height;

    private float pickerCircleX, pickerCircleY;
    private float sliderIndicatorY;

    public ColorComponent(ColorSetting colorSetting) {
        this.colorSetting = colorSetting;
        this.height = CLOSED_HEIGHT;
    }

    public void render(GuiGraphicsExtractor context, float mouseX, float mouseY, float globalAlpha) {
        renderTextAndColorRect(context, globalAlpha);

        float currentHeight = CLOSED_HEIGHT + (OPENED_HEIGHT - CLOSED_HEIGHT) * heightAnimation.getOutput();
        this.height = currentHeight;

        float alpha = alphaAnimation.getOutput();

        if (alpha > 0.01f) {
            float normalizedAlpha = alpha * globalAlpha;
            renderSlider(context, mouseX, mouseY, normalizedAlpha);
            renderPickerPanel(context, mouseX, mouseY, normalizedAlpha);
            renderCopyPasteButtons(context, mouseX, mouseY, normalizedAlpha);
            renderColorInfo(context, normalizedAlpha);
        }
    }

    private void renderColorInfo(GuiGraphicsExtractor context, float alpha) {
        int color = colorSetting.getValue();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        String hexText = String.format("HEX: #%08X", color);
        String rgbText = String.format("RGB: %d, %d, %d", r, g, b);

        float startY = pickerY + pickerHeight * alphaAnimation.getOutput() + 11 + 40;
        float centerX = x + width / 2f + 2.5f;

        int textColor = ColorUtil.getColor(200, 200, 200, (int)(255 * alpha));

        float hexWidth = Fonts.font.getWidth(hexText, 8);
        float rgbWidth = Fonts.font.getWidth(rgbText, 8);

        Fonts.font.draw(hexText, centerX - hexWidth / 2f, startY, 8, textColor);
        Fonts.font.draw(rgbText, centerX - rgbWidth / 2f, startY + 10, 8, textColor);
    }

    private void renderTextAndColorRect(GuiGraphicsExtractor context, float globalAlpha) {
        String settingName = colorSetting.getName();
        int colorValue = colorSetting.getValue();

        this.textX = this.x + padding;
        this.textY = this.y + 6.5f / 2f;

        this.colorRectWidth = padding * 3;
        this.colorRectHeight = padding * 2;
        this.colorRectX = this.x + width - colorRectWidth - padding + 4;
        this.colorRectY = this.y + padding - 4;

        this.pickerX = this.x + padding + 7.5f;
        this.pickerY = this.y + padding + 16 - 4 + 7.5f;
        this.pickerWidth = width - padding * 4 - 15;
        this.pickerHeight = 45;

        this.sliderX = x + width - 8;
        this.sliderY = y + 24;
        this.sliderWidth = 3;
        this.sliderHeight = 45;

        Fonts.font.draw(settingName, textX + 4, textY - 1f, 6.5f,
            ColorUtil.getColor(255, 255, 255, globalAlpha));

        RenderUtil.Render2D.rect(colorRectX, colorRectY, colorRectWidth, colorRectHeight,
            ColorUtil.replAlpha(colorValue, globalAlpha), 2f);
    }

    private void renderPickerPanel(GuiGraphicsExtractor context, float mouseX, float mouseY, float alpha) {
        float hue = colorSetting.getHue();
        float saturation = colorSetting.getSaturation();
        float brightness = colorSetting.getBrightness();

        int white = ColorUtil.replAlpha(Color.WHITE.getRGB(), alpha);
        int black = ColorUtil.replAlpha(Color.BLACK.getRGB(), alpha);
        int fullHue = ColorUtil.replAlpha(Color.getHSBColor(hue, 1f, 1f).getRGB(), alpha);

        float offset = 4;
        float xRange = pickerWidth - 8;
        float yRange = pickerHeight - 8;

        if (draggingPicker) {
            float newSat = Mth.clamp((mouseX - pickerX - offset), 0, xRange) / xRange;
            float newBright = Mth.clamp((mouseY - pickerY - offset), 0, yRange) / yRange;

            colorSetting.setSaturation(newSat);
            colorSetting.setBrightness(1f - newBright);
        }

        RenderUtil.Render2D.glow(pickerX - 5, pickerY - 5.5f, pickerWidth + 10,
            pickerHeight * alphaAnimation.getOutput() + 10,
            ColorUtil.getColor(255, 255, 255, (int)(7 * alpha)), 6, 4, 1);

        RenderUtil.Render2D.outline(pickerX - 5, pickerY - 5.5f, pickerWidth + 10,
            pickerHeight * alphaAnimation.getOutput() + 10,
            ColorUtil.getColor(255, 255, 255, (int)(15 * alpha)), 1, 4);

        float pickerRealHeight = pickerHeight * alphaAnimation.getOutput();

        for (int i = 0; i < pickerWidth; i++) {
            float ratio = i / pickerWidth;
            int gradColor = ColorUtil.interpolateColor(white, fullHue, ratio);
            RenderUtil.Render2D.rect(pickerX + i, pickerY, 1, pickerRealHeight, gradColor, 0);
        }

        for (int i = 0; i < pickerRealHeight; i++) {
            float ratio = i / pickerRealHeight;
            int overlayAlpha = (int)(ratio * 255 * alpha);
            int blackOverlay = ColorUtil.getColor(0, 0, 0, overlayAlpha);
            RenderUtil.Render2D.rect(pickerX, pickerY + i, pickerWidth, 1, blackOverlay, 0);
        }

        float targetCircleX = pickerX + offset + saturation * xRange;
        float targetCircleY = pickerY + offset + (1f - brightness) * yRange;

        float speed = 0.3f;
        pickerCircleX += (targetCircleX - pickerCircleX) * speed;
        pickerCircleY += (targetCircleY - pickerCircleY) * speed;

        Scissor.enable(pickerX, pickerY, pickerWidth, pickerRealHeight);

        RenderUtil.Render2D.rect(pickerCircleX - 6.5f, pickerCircleY - 6.5f, 13, 13,
            ColorUtil.replAlpha(Color.BLACK.getRGB(), alpha), 6.5f);

        RenderUtil.Render2D.rect(pickerCircleX - 6, pickerCircleY - 6, 12, 12,
            ColorUtil.replAlpha(Color.WHITE.getRGB(), alpha), 6f);

        Scissor.disable();
    }

    private void renderSlider(GuiGraphicsExtractor context, float mouseX, float mouseY, float alpha) {
        float hue = colorSetting.getHue();

        for (int i = 0; i < sliderHeight; i++) {
            float hueValue = i / sliderHeight;
            int hueColor = ColorUtil.replAlpha(Color.HSBtoRGB(hueValue, 1f, 1f), alpha);
            float yPos = sliderY + i * alphaAnimation.getOutput();
            RenderUtil.Render2D.rect(sliderX - 2f, yPos, 6, 1, hueColor, 0);
        }

        RenderUtil.Render2D.glow(x + width - 13, y + 19, 12,
            55 * alphaAnimation.getOutput(),
            ColorUtil.getColor(255, 255, 255, (int)(7 * alpha)), 6, 3.5f, 1);

        RenderUtil.Render2D.outline(x + width - 13, y + 19, 12,
            55 * alphaAnimation.getOutput(),
            ColorUtil.getColor(255, 255, 255, (int)(15 * alpha)), 1, 3.5f);

        float targetIndicatorY = sliderY + hue * sliderHeight - 2f - 0.5f;
        float speed = 0.3f;
        sliderIndicatorY += (targetIndicatorY - sliderIndicatorY) * speed;

        RenderUtil.Render2D.rect(sliderX + sliderWidth - 6.5f,
            sliderIndicatorY + alphaAnimation.getOutput(),
            9, 3 * alphaAnimation.getOutput(),
            ColorUtil.replAlpha(Color.BLACK.getRGB(), alpha), 2);

        RenderUtil.Render2D.rect(sliderX + sliderWidth - 6f,
            sliderIndicatorY + 0.5f + alphaAnimation.getOutput(),
            8, 2 * alphaAnimation.getOutput(),
            ColorUtil.replAlpha(-1, alpha), 2);

        if (draggingHue) {
            float newHue = (mouseY - sliderY) / sliderHeight;
            colorSetting.setHue(Mth.clamp(newHue, 0f, 1f));
        }
    }

    private void renderCopyPasteButtons(GuiGraphicsExtractor context, float mouseX, float mouseY, float alpha) {
        float buttonWidth = 64;
        float buttonHeight = 16;
        float startY = pickerY + pickerHeight * alphaAnimation.getOutput() + 11;
        float copyX = pickerX - 4.5f;
        float pasteX = pickerX + buttonWidth;

        RenderUtil.Render2D.glow(copyX, startY, buttonWidth, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(7 * alpha)), 6, 3.5f, 1);
        RenderUtil.Render2D.outline(copyX, startY, buttonWidth, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(15 * alpha)), 1, 3.5f);

        RenderUtil.Render2D.glow(pasteX, startY, buttonWidth, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(7 * alpha)), 6, 3.5f, 1);
        RenderUtil.Render2D.outline(pasteX, startY, buttonWidth, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(15 * alpha)), 1, 3.5f);

        RenderUtil.Render2D.glow(copyX, startY + 20, buttonWidth * 2 + 4, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(7 * alpha)), 6, 3.5f, 1);
        RenderUtil.Render2D.outline(copyX, startY + 20, buttonWidth * 2 + 4, buttonHeight,
            ColorUtil.replAlpha(-1, (int)(15 * alpha)), 1, 3.5f);

        int textColor = ColorUtil.getColor(255, 255, 255, (int)(255 * alpha));

        float copyTextWidth = Fonts.font.getWidth("Скопировать", 7);
        Fonts.font.draw("Скопировать", copyX + buttonWidth / 2f - copyTextWidth / 2f, startY + 5, 7, textColor);

        float pasteTextWidth = Fonts.font.getWidth("Вставить", 7);
        Fonts.font.draw("Вставить", pasteX + buttonWidth / 2f - pasteTextWidth / 2f, startY + 5, 7, textColor);

        float resetTextWidth = Fonts.font.getWidth("Сбросить цвет", 7);
        Fonts.font.draw("Сбросить цвет", copyX + (buttonWidth * 2 + 4) / 2f - resetTextWidth / 2f,
            startY + 25, 7, textColor);
    }

    public boolean mouseClick(float mouseX, float mouseY, int button) {
        if (MathUtil.isHovered(mouseX, mouseY, colorRectX, colorRectY, colorRectWidth, colorRectHeight)
            && (button == 0 || button == 1)) {
            panelOpened = !panelOpened;

            heightAnimation.setDirection(panelOpened ? Direction.FORWARDS : Direction.BACKWARDS);
            alphaAnimation.setDirection(panelOpened ? Direction.FORWARDS : Direction.BACKWARDS);

            return true;
        }

        if (panelOpened && alphaAnimation.getOutput() > 0.5f) {
            float sliderHitX = x + width - 13;
            float sliderHitY = y + 19;
            float sliderHitWidth = 12;
            float sliderHitHeight = 55;

            if (MathUtil.isHovered(mouseX, mouseY, sliderHitX, sliderHitY, sliderHitWidth, sliderHitHeight)) {
                draggingHue = true;
                return true;
            } else if (MathUtil.isHovered(mouseX, mouseY, pickerX, pickerY, pickerWidth, pickerHeight)) {
                draggingPicker = true;
                return true;
            }

            float buttonWidth = 64;
            float buttonHeight = 16;
            float startY = pickerY + pickerHeight * alphaAnimation.getOutput() + 11;
            float copyX = pickerX - 4.5f;
            float pasteX = pickerX + buttonWidth;

            if (MathUtil.isHovered(mouseX, mouseY, copyX, startY, buttonWidth, buttonHeight)) {
                clipboardColor = colorSetting.getValue();
                return true;
            } else if (MathUtil.isHovered(mouseX, mouseY, pasteX, startY, buttonWidth, buttonHeight)
                && clipboardColor != -1) {
                colorSetting.set(clipboardColor);
                return true;
            } else if (MathUtil.isHovered(mouseX, mouseY, copyX, startY + 20, buttonWidth * 2 + 4, buttonHeight)) {
                colorSetting.reset();
                return true;
            }
        }

        return false;
    }

    public void mouseRelease(float mouseX, float mouseY, int button) {
        draggingHue = false;
        draggingPicker = false;
    }

    public boolean isVisible() {
        return colorSetting.getVisible().get();
    }

    public void setPosition(float x, float y, float width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    public float getHeight() {
        return height;
    }
}
