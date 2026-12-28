package daunleak.base.screen;

import daunleak.base.module.impl.render.SwingAnimation;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

public class CustomSwingAnimationScreen extends Screen {
    private final Screen parent;
    private final SwingAnimation module;

    private final Vector4f windowBounds = new Vector4f(0, 0, 280, 320);

    private final daunleak.base.utils.animation.Animation openAnimation = new daunleak.base.utils.animation.Animation();
    private final daunleak.base.utils.animation.Animation closeAnimation = new daunleak.base.utils.animation.Animation();

    private float hue = 0.0f;
    private float saturation = 1.0f;
    private float brightness = 1.0f;
    private float alpha = 1.0f;

    private boolean draggingHue = false;
    private boolean draggingSaturation = false;
    private boolean draggingBrightness = false;
    private boolean draggingAlpha = false;

    private float xOffset = 0.56f;
    private float yOffset = -0.52f;
    private float zOffset = -0.72f;
    private float xRotation = -180.0f;
    private float yRotation = 0.0f;
    private float zRotation = 0.0f;
    private float animationSpeed = 1.0f;
    private float animationSize = 6.0f;

    private boolean draggingXOffset = false;
    private boolean draggingYOffset = false;
    private boolean draggingZOffset = false;
    private boolean draggingXRotation = false;
    private boolean draggingYRotation = false;
    private boolean draggingZRotation = false;
    private boolean draggingSpeed = false;
    private boolean draggingSize = false;

    private float scrollTarget = 0;
    private float scrollCurrent = 0;
    private float maxScroll = 0;

    private boolean closing = false;

    public CustomSwingAnimationScreen(Screen parent) {
        super(Component.literal("Кастомная анимация взмаха"));
        this.parent = parent;
        this.module = SwingAnimation.get();

        if (module.customSettings != null) {
            this.xOffset = module.customSettings.xOffset;
            this.yOffset = module.customSettings.yOffset;
            this.zOffset = module.customSettings.zOffset;
            this.xRotation = module.customSettings.xRotation;
            this.yRotation = module.customSettings.yRotation;
            this.zRotation = module.customSettings.zRotation;
            this.animationSpeed = module.customSettings.animationSpeed;
            this.animationSize = module.customSettings.animationSize;
            this.hue = module.customSettings.hue;
            this.saturation = module.customSettings.saturation;
            this.brightness = module.customSettings.brightness;
            this.alpha = module.customSettings.alpha;
        }
    }

    @Override
    protected void init() {
        super.init();

        float scale = MenuScreen.S;
        windowBounds.x = (width - windowBounds.z * scale) / 2.0f;
        windowBounds.y = (height - windowBounds.w * scale) / 2.0f;
        windowBounds.z *= scale;
        windowBounds.w *= scale;

        openAnimation.run(1, 0.3f, Easings.SINE_OUT);
        GuiSounds.open();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {

        RenderUtil.Render2D.rect(0, 0, width, height, ColorUtil.getColor(0, 0, 0, 120), 0);

        openAnimation.update();
        float progress = closing ? (float) closeAnimation.get() : (float) openAnimation.get();

        if (closing && progress <= 0.01f) {
            if (minecraft != null) {
                minecraft.gui.setScreen(parent);
            }
            return;
        }

        float scale = MenuScreen.S;
        float windowRadius = 14.0f * scale;

        int windowBg = ThemeColor.getHudBg(progress * 0.95f);
        RenderUtil.Render2D.glow(windowBounds.x, windowBounds.y, windowBounds.z, windowBounds.w,
            ColorUtil.getColor(0, (int)(progress * 0.25f * 255)), windowRadius, 16, 1);
        RenderUtil.Blur.blur(windowBounds.x, windowBounds.y, windowBounds.z, windowBounds.w, progress, windowRadius, windowBg);
        RenderUtil.Render2D.rect(windowBounds.x, windowBounds.y, windowBounds.z, windowBounds.w, windowBg, windowRadius);

        int borderColor = ThemeColor.getHudOutline(progress * 0.4f);
        RenderUtil.Render2D.outline(windowBounds.x, windowBounds.y, windowBounds.z, windowBounds.w,
            0.6f * scale, borderColor, windowRadius);

        renderHeader(scale, progress);

        renderContent(context, mouseX, mouseY, scale, progress);

        super.extractRenderState(context, mouseX, mouseY, delta);
    }

    private void renderHeader(float scale, float alpha) {
        float headerX = windowBounds.x + 8.0f * scale;
        float headerY = windowBounds.y + 8.0f * scale;
        float headerW = windowBounds.z - 16.0f * scale;
        float headerH = 20.0f * scale;
        float headerRadius = headerH / 2.0f;

        int headerBg = ColorUtil.replAlpha(ColorUtil.background(), alpha * 0.75f);
        RenderUtil.Render2D.rect(headerX, headerY, headerW, headerH, headerBg, headerRadius);
        RenderUtil.Render2D.outline(headerX, headerY, headerW, headerH, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.3f), headerRadius);

        float titleY = headerY + (headerH - Fonts.gt_regular.getHeight(7.0f * scale)) / 2.0f + 0.5f * scale;
        Fonts.gt_regular.draw("Кастомная анимация", headerX + 10.0f * scale, titleY,
            7.0f * scale, ThemeColor.getHudText(alpha));

        float closeBtnSize = 14.0f * scale;
        float closeBtnX = headerX + headerW - closeBtnSize - 3.0f * scale;
        float closeBtnY = headerY + (headerH - closeBtnSize) / 2.0f;

        boolean closeHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY,
            closeBtnX, closeBtnY, closeBtnSize, closeBtnSize);

        int closeBg = ColorUtil.getColor(closeHover ? 80 : 50, closeHover ? 40 : 39,
            closeHover ? 45 : 42, (int)(alpha * 255));
        RenderUtil.Render2D.rect(closeBtnX, closeBtnY, closeBtnSize, closeBtnSize, closeBg, closeBtnSize / 2.0f);

        float closeIconSize = 6.0f * scale;
        Fonts.icon.draw("✕", closeBtnX + (closeBtnSize - Fonts.icon.getWidth("✕", closeIconSize)) / 2.0f,
            closeBtnY + (closeBtnSize - Fonts.icon.getHeight(closeIconSize)) / 2.0f + 0.3f * scale,
            closeIconSize, ColorUtil.getColor(255, 255, 255, (int)(alpha * 200)));
    }

    private void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float scale, float alpha) {
        float contentX = windowBounds.x + 8.0f * scale;
        float contentY = windowBounds.y + 32.0f * scale;
        float contentW = windowBounds.z - 16.0f * scale;
        float contentH = windowBounds.w - 40.0f * scale;

        scrollCurrent += (scrollTarget - scrollCurrent) * 0.25f;

        Scissor.enable(contentX, contentY, contentW, contentH, 2);

        float y = contentY - scrollCurrent;
        float startY = y;

        y = renderSection("Позиция", contentX, y, contentW, scale, alpha);
        y = renderSlider("X смещение", xOffset, -1.0f, 1.0f, contentX, y, contentW, scale, alpha,
            draggingXOffset, () -> draggingXOffset, (v) -> { xOffset = v; draggingXOffset = true; }, () -> draggingXOffset = false);
        y = renderSlider("Y смещение", yOffset, -1.0f, 1.0f, contentX, y, contentW, scale, alpha,
            draggingYOffset, () -> draggingYOffset, (v) -> { yOffset = v; draggingYOffset = true; }, () -> draggingYOffset = false);
        y = renderSlider("Z смещение", zOffset, -2.0f, 2.0f, contentX, y, contentW, scale, alpha,
            draggingZOffset, () -> draggingZOffset, (v) -> { zOffset = v; draggingZOffset = true; }, () -> draggingZOffset = false);

        y += 5.0f * scale;

        y = renderSection("Вращение", contentX, y, contentW, scale, alpha);
        y = renderSlider("X вращение", xRotation, -180.0f, 180.0f, contentX, y, contentW, scale, alpha,
            draggingXRotation, () -> draggingXRotation, (v) -> { xRotation = v; draggingXRotation = true; }, () -> draggingXRotation = false);
        y = renderSlider("Y вращение", yRotation, -180.0f, 180.0f, contentX, y, contentW, scale, alpha,
            draggingYRotation, () -> draggingYRotation, (v) -> { yRotation = v; draggingYRotation = true; }, () -> draggingYRotation = false);
        y = renderSlider("Z вращение", zRotation, -180.0f, 180.0f, contentX, y, contentW, scale, alpha,
            draggingZRotation, () -> draggingZRotation, (v) -> { zRotation = v; draggingZRotation = true; }, () -> draggingZRotation = false);

        y += 5.0f * scale;

        y = renderSection("Анимация", contentX, y, contentW, scale, alpha);
        y = renderSlider("Скорость", animationSpeed, 0.1f, 4.0f, contentX, y, contentW, scale, alpha,
            draggingSpeed, () -> draggingSpeed, (v) -> { animationSpeed = v; draggingSpeed = true; }, () -> draggingSpeed = false);
        y = renderSlider("Сила", animationSize, 0.1f, 10.0f, contentX, y, contentW, scale, alpha,
            draggingSize, () -> draggingSize, (v) -> { animationSize = v; draggingSize = true; }, () -> draggingSize = false);

        y += 5.0f * scale;

        y = renderSection("Цвет подсветки", contentX, y, contentW, scale, alpha);
        y = renderColorPicker(contentX, y, contentW, scale, alpha);

        y += 5.0f * scale;

        y = renderButtons(contentX, y, contentW, scale, alpha);

        float totalHeight = y - startY;
        maxScroll = Math.max(0, totalHeight - contentH);
        if (scrollTarget > maxScroll) {
            scrollTarget = maxScroll;
        }

        Scissor.disable();
    }

    private float renderSection(String title, float x, float y, float width, float scale, float alpha) {
        Fonts.gt_regular.draw(title, x + 5.0f * scale, y, 6.0f * scale, ThemeColor.getHudText(alpha));
        return y + 12.0f * scale;
    }

    private float renderSlider(String name, float value, float min, float max,
                               float x, float y, float width, float scale, float alpha,
                               boolean isDragging, java.util.function.Supplier<Boolean> getDragging,
                               java.util.function.Consumer<Float> startDrag, Runnable stopDrag) {
        float sliderH = 14.0f * scale;

        String valStr = String.format("%.2f", value);
        float valW = Fonts.gt_regular.getWidth(valStr, 5.0f * scale);
        float maxNameW = width - valW - 10.0f * scale;

        Fonts.gt_regular.drawFadingText(name, x + 5.0f * scale, y + 1.0f * scale,
            maxNameW, ThemeColor.getHudText(alpha * 0.85f), 5.0f * scale);
        Fonts.gt_regular.draw(valStr, x + width - valW - 5.0f * scale, y + 1.0f * scale,
            5.0f * scale, ThemeColor.getHudText(alpha * 0.7f));

        float trackY = y + 8.5f * scale;
        float trackX = x + 5.0f * scale;
        float trackW = width - 10.0f * scale;
        float trackH = 1.5f * scale;

        float percent = (value - min) / (max - min);

        boolean isHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY,
            trackX - 2.0f * scale, trackY - 3.0f * scale, trackW + 4.0f * scale, trackH + 6.0f * scale);

        RenderUtil.Render2D.rect(trackX, trackY, trackW, trackH,
            ColorUtil.getColor(40, 39, 50, (int)(alpha * 255)), trackH / 2.0f);

        int fillColor = ThemeColor.getHudColor(alpha);
        RenderUtil.Render2D.rect(trackX, trackY, trackW * percent, trackH, fillColor, trackH / 2.0f);

        float thumbSize = (isHover || isDragging ? 3.8f : 3.2f) * scale;
        float thumbX = trackX + trackW * percent - thumbSize / 2.0f;
        float thumbY = trackY + trackH / 2.0f - thumbSize / 2.0f;
        RenderUtil.Render2D.rect(thumbX, thumbY, thumbSize, thumbSize,
            ColorUtil.getColor(255, 255, 255, (int)(alpha * 255)), thumbSize / 2.0f);

        return y + sliderH + 2.0f * scale;
    }

    private float renderColorPicker(float x, float y, float width, float scale, float alpha) {
        float pickerH = 80.0f * scale;
        float pickerW = width - 10.0f * scale;
        float pickerX = x + 5.0f * scale;

        float squareSize = 60.0f * scale;
        float squareX = pickerX;
        float squareY = y;

        int baseColor = java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f);

        RenderUtil.Render2D.rect(squareX, squareY, squareSize, squareSize, baseColor, 4.0f * scale);

        int white = ColorUtil.getColor(255, 255, 255, (int)(alpha * 255));
        int whiteTransparent = ColorUtil.getColor(255, 255, 255, 0);
        RenderUtil.Render2D.gradientRect(squareX, squareY, squareSize, squareSize,
            new int[]{white, whiteTransparent, whiteTransparent, white}, 4.0f * scale);

        int blackTransparent = ColorUtil.getColor(0, 0, 0, 0);
        int black = ColorUtil.getColor(0, 0, 0, (int)(alpha * 255));
        RenderUtil.Render2D.gradientRect(squareX, squareY, squareSize, squareSize,
            new int[]{blackTransparent, blackTransparent, black, black}, 4.0f * scale);

        float cursorX = squareX + saturation * squareSize;
        float cursorY = squareY + (1.0f - brightness) * squareSize;
        float cursorSize = 4.0f * scale;
        RenderUtil.Render2D.rect(cursorX - cursorSize / 2.0f, cursorY - cursorSize / 2.0f,
            cursorSize, cursorSize, ColorUtil.getColor(255, 255, 255, (int)(alpha * 255)), cursorSize / 2.0f);
        RenderUtil.Render2D.outline(cursorX - cursorSize / 2.0f, cursorY - cursorSize / 2.0f,
            cursorSize, cursorSize, 0.5f * scale, ColorUtil.getColor(0, 0, 0, (int)(alpha * 180)), cursorSize / 2.0f);

        float hueBarX = squareX + squareSize + 5.0f * scale;
        float hueBarY = squareY;
        float hueBarW = 8.0f * scale;
        float hueBarH = squareSize;

        int segments = 20;
        for (int i = 0; i < segments; i++) {
            float h = (float) i / segments;
            int color = java.awt.Color.HSBtoRGB(h, 1.0f, 1.0f);
            float segH = hueBarH / segments;
            RenderUtil.Render2D.rect(hueBarX, hueBarY + i * segH, hueBarW, segH + 1,
                ColorUtil.replAlpha(color, alpha), 0);
        }

        RenderUtil.Render2D.outline(hueBarX, hueBarY, hueBarW, hueBarH, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.4f), 4.0f * scale);

        float hueCursorY = hueBarY + hue * hueBarH;
        float hueCursorH = 2.0f * scale;
        RenderUtil.Render2D.rect(hueBarX - 1.0f * scale, hueCursorY - hueCursorH / 2.0f,
            hueBarW + 2.0f * scale, hueCursorH, ColorUtil.getColor(255, 255, 255, (int)(alpha * 255)), 0);

        float alphaBarX = hueBarX + hueBarW + 5.0f * scale;
        float alphaBarY = squareY;
        float alphaBarW = 8.0f * scale;
        float alphaBarH = squareSize;

        drawCheckerboard(alphaBarX, alphaBarY, alphaBarW, alphaBarH, 4.0f * scale, alpha);

        int currentColor = java.awt.Color.HSBtoRGB(hue, saturation, brightness);
        int colorFull = ColorUtil.replAlpha(currentColor, 1.0f * alpha);
        int colorTransparent = ColorUtil.replAlpha(currentColor, 0.0f);
        RenderUtil.Render2D.gradientRect(alphaBarX, alphaBarY, alphaBarW, alphaBarH,
            new int[]{colorFull, colorFull, colorTransparent, colorTransparent}, 4.0f * scale);

        RenderUtil.Render2D.outline(alphaBarX, alphaBarY, alphaBarW, alphaBarH, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.4f), 4.0f * scale);

        float alphaCursorY = alphaBarY + (1.0f - this.alpha) * alphaBarH;
        float alphaCursorH = 2.0f * scale;
        RenderUtil.Render2D.rect(alphaBarX - 1.0f * scale, alphaCursorY - alphaCursorH / 2.0f,
            alphaBarW + 2.0f * scale, alphaCursorH, ColorUtil.getColor(255, 255, 255, (int)(alpha * 255)), 0);

        float previewSize = squareSize / 3.0f;
        float previewX = pickerX;
        float previewY = squareY + squareSize + 5.0f * scale;

        drawCheckerboard(previewX, previewY, previewSize, previewSize, 4.0f * scale, alpha);

        int finalColor = ColorUtil.replAlpha(currentColor, this.alpha);
        RenderUtil.Render2D.rect(previewX, previewY, previewSize, previewSize, finalColor, 4.0f * scale);
        RenderUtil.Render2D.outline(previewX, previewY, previewSize, previewSize, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.4f), 4.0f * scale);

        return y + squareSize + previewSize + 10.0f * scale;
    }

    private void drawCheckerboard(float x, float y, float w, float h, float radius, float alpha) {
        float tileSize = 4.0f * MenuScreen.S;
        int tilesX = (int) Math.ceil(w / tileSize);
        int tilesY = (int) Math.ceil(h / tileSize);

        for (int ty = 0; ty < tilesY; ty++) {
            for (int tx = 0; tx < tilesX; tx++) {
                boolean isLight = (tx + ty) % 2 == 0;
                int color = isLight ?
                    ColorUtil.getColor(220, 220, 220, (int)(alpha * 255)) :
                    ColorUtil.getColor(180, 180, 180, (int)(alpha * 255));

                float tileX = x + tx * tileSize;
                float tileY = y + ty * tileSize;
                float tileW = Math.min(tileSize, x + w - tileX);
                float tileH = Math.min(tileSize, y + h - tileY);

                RenderUtil.Render2D.rect(tileX, tileY, tileW, tileH, color, 0);
            }
        }
    }

    private float renderButtons(float x, float y, float width, float scale, float alpha) {
        float btnH = 14.0f * scale;
        float btnW = (width - 15.0f * scale) / 2.0f;

        float saveX = x + 5.0f * scale;
        boolean saveHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, saveX, y, btnW, btnH);

        int saveBg = ColorUtil.multAlpha(ThemeColor.getHudColor(), alpha * (saveHover ? 1.0f : 0.85f));
        RenderUtil.Render2D.rect(saveX, y, btnW, btnH, saveBg, btnH / 2.0f);
        RenderUtil.Render2D.outline(saveX, y, btnW, btnH, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.5f), btnH / 2.0f);

        float saveTextW = Fonts.gt_regular.getWidth("Сохранить", 5.5f * scale);
        Fonts.gt_regular.draw("Сохранить", saveX + (btnW - saveTextW) / 2.0f,
            y + (btnH - Fonts.gt_regular.getHeight(5.5f * scale)) / 2.0f + 0.3f * scale,
            5.5f * scale, ColorUtil.getColor(255, 255, 255, (int)(alpha * 255)));

        float resetX = saveX + btnW + 5.0f * scale;
        boolean resetHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, resetX, y, btnW, btnH);

        int resetBg = ColorUtil.getColor(50 + (resetHover ? 15 : 0), 49 + (resetHover ? 14 : 0),
            54 + (resetHover ? 18 : 0), (int)(alpha * 255));
        RenderUtil.Render2D.rect(resetX, y, btnW, btnH, resetBg, btnH / 2.0f);
        RenderUtil.Render2D.outline(resetX, y, btnW, btnH, 0.5f * scale,
            ThemeColor.getHudOutline(alpha * 0.3f), btnH / 2.0f);

        float resetTextW = Fonts.gt_regular.getWidth("Сбросить", 5.5f * scale);
        Fonts.gt_regular.draw("Сбросить", resetX + (btnW - resetTextW) / 2.0f,
            y + (btnH - Fonts.gt_regular.getHeight(5.5f * scale)) / 2.0f + 0.3f * scale,
            5.5f * scale, ThemeColor.getHudText(alpha * 0.9f));

        return y + btnH + 5.0f * scale;
    }

    private double lastMouseX;
    private double lastMouseY;

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();

        lastMouseX = mouseX;
        lastMouseY = mouseY;

        if (button == 0) {
            float scale = MenuScreen.S;

            float headerX = windowBounds.x + 8.0f * scale;
            float headerY = windowBounds.y + 8.0f * scale;
            float headerW = windowBounds.z - 16.0f * scale;
            float headerH = 20.0f * scale;

            float closeBtnSize = 14.0f * scale;
            float closeBtnX = headerX + headerW - closeBtnSize - 3.0f * scale;
            float closeBtnY = headerY + (headerH - closeBtnSize) / 2.0f;

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, closeBtnX, closeBtnY, closeBtnSize, closeBtnSize)) {
                onClose();
                return true;
            }

            float contentX = windowBounds.x + 8.0f * scale;
            float contentY = windowBounds.y + 32.0f * scale;
            float contentW = windowBounds.z - 16.0f * scale;

            float y = contentY - scrollCurrent;

            y += 12.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingXOffset = true)) return true;
            y += 16.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingYOffset = true)) return true;
            y += 16.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingZOffset = true)) return true;
            y += 16.0f * scale;

            y += 5.0f * scale;
            y += 12.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingXRotation = true)) return true;
            y += 16.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingYRotation = true)) return true;
            y += 16.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingZRotation = true)) return true;
            y += 16.0f * scale;

            y += 5.0f * scale;
            y += 12.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingSpeed = true)) return true;
            y += 16.0f * scale;
            if (checkSliderClick(mouseX, mouseY, contentX, y, contentW, scale,
                () -> draggingSize = true)) return true;
            y += 16.0f * scale;

            y += 5.0f * scale;
            y += 12.0f * scale;

            float pickerX = contentX + 5.0f * scale;
            float squareSize = 60.0f * scale;
            float squareX = pickerX;
            float squareY = y;

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, squareX, squareY, squareSize, squareSize)) {
                draggingSaturation = true;
                updateSaturationBrightness(mouseX, mouseY, squareX, squareY, squareSize);
                return true;
            }

            float hueBarX = squareX + squareSize + 5.0f * scale;
            float hueBarY = squareY;
            float hueBarW = 8.0f * scale;
            float hueBarH = squareSize;

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, hueBarX, hueBarY, hueBarW, hueBarH)) {
                draggingHue = true;
                updateHue(mouseY, hueBarY, hueBarH);
                return true;
            }

            float alphaBarX = hueBarX + hueBarW + 5.0f * scale;
            float alphaBarY = squareY;
            float alphaBarW = 8.0f * scale;
            float alphaBarH = squareSize;

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, alphaBarX, alphaBarY, alphaBarW, alphaBarH)) {
                draggingAlpha = true;
                updateAlpha(mouseY, alphaBarY, alphaBarH);
                return true;
            }

            y += squareSize + 10.0f * scale + squareSize / 3.0f + 10.0f * scale;

            float btnH = 14.0f * scale;
            float btnW = (contentW - 15.0f * scale) / 2.0f;
            float saveX = contentX + 5.0f * scale;
            float resetX = saveX + btnW + 5.0f * scale;

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, saveX, y, btnW, btnH)) {
                saveSettings();
                return true;
            }

            if (MathUtil.isHovered((float) mouseX, (float) mouseY, resetX, y, btnW, btnH)) {
                resetSettings();
                return true;
            }
        }

        return false;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    private boolean checkSliderClick(double mouseX, double mouseY, float x, float y,
                                    float width, float scale, Runnable startDrag) {
        float trackY = y + 8.5f * scale;
        float trackX = x + 5.0f * scale;
        float trackW = width - 10.0f * scale;
        float trackH = 1.5f * scale;

        if (MathUtil.isHovered((float) mouseX, (float) mouseY,
            trackX - 2.0f * scale, trackY - 3.0f * scale, trackW + 4.0f * scale, trackH + 6.0f * scale)) {
            startDrag.run();
            return true;
        }
        return false;
    }

    public boolean drag(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        float scale = MenuScreen.S;
        float contentX = windowBounds.x + 8.0f * scale;
        float contentW = windowBounds.z - 16.0f * scale;

        float trackX = contentX + 5.0f * scale;
        float trackW = contentW - 10.0f * scale;

        if (draggingXOffset) {
            xOffset = updateSliderValue(mouseX, trackX, trackW, -1.0f, 1.0f);
            return true;
        }
        if (draggingYOffset) {
            yOffset = updateSliderValue(mouseX, trackX, trackW, -1.0f, 1.0f);
            return true;
        }
        if (draggingZOffset) {
            zOffset = updateSliderValue(mouseX, trackX, trackW, -2.0f, 2.0f);
            return true;
        }
        if (draggingXRotation) {
            xRotation = updateSliderValue(mouseX, trackX, trackW, -180.0f, 180.0f);
            return true;
        }
        if (draggingYRotation) {
            yRotation = updateSliderValue(mouseX, trackX, trackW, -180.0f, 180.0f);
            return true;
        }
        if (draggingZRotation) {
            zRotation = updateSliderValue(mouseX, trackX, trackW, -180.0f, 180.0f);
            return true;
        }
        if (draggingSpeed) {
            animationSpeed = updateSliderValue(mouseX, trackX, trackW, 0.1f, 4.0f);
            return true;
        }
        if (draggingSize) {
            animationSize = updateSliderValue(mouseX, trackX, trackW, 0.1f, 10.0f);
            return true;
        }

        if (draggingSaturation) {
            float contentY = windowBounds.y + 32.0f * scale;
            float y = contentY - scrollCurrent + 12.0f * scale + 16.0f * scale * 3 + 5.0f * scale +
                     12.0f * scale + 16.0f * scale * 3 + 5.0f * scale + 12.0f * scale + 16.0f * scale * 2 +
                     5.0f * scale + 12.0f * scale;
            float pickerX = contentX + 5.0f * scale;
            float squareSize = 60.0f * scale;
            updateSaturationBrightness(mouseX, mouseY, pickerX, y, squareSize);
            return true;
        }

        if (draggingHue) {
            float contentY = windowBounds.y + 32.0f * scale;
            float y = contentY - scrollCurrent + 12.0f * scale + 16.0f * scale * 3 + 5.0f * scale +
                     12.0f * scale + 16.0f * scale * 3 + 5.0f * scale + 12.0f * scale + 16.0f * scale * 2 +
                     5.0f * scale + 12.0f * scale;
            float squareSize = 60.0f * scale;
            updateHue(mouseY, y, squareSize);
            return true;
        }

        if (draggingAlpha) {
            float contentY = windowBounds.y + 32.0f * scale;
            float y = contentY - scrollCurrent + 12.0f * scale + 16.0f * scale * 3 + 5.0f * scale +
                     12.0f * scale + 16.0f * scale * 3 + 5.0f * scale + 12.0f * scale + 16.0f * scale * 2 +
                     5.0f * scale + 12.0f * scale;
            float squareSize = 60.0f * scale;
            updateAlpha(mouseY, y, squareSize);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        draggingXOffset = false;
        draggingYOffset = false;
        draggingZOffset = false;
        draggingXRotation = false;
        draggingYRotation = false;
        draggingZRotation = false;
        draggingSpeed = false;
        draggingSize = false;
        draggingHue = false;
        draggingSaturation = false;
        draggingBrightness = false;
        draggingAlpha = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollTarget -= (float) verticalAmount * 15.0f;
        scrollTarget = Mth.clamp(scrollTarget, 0, maxScroll);
        return true;
    }

    private float updateSliderValue(double mouseX, float trackX, float trackW, float min, float max) {
        float percent = Mth.clamp((float) ((mouseX - trackX) / trackW), 0.0f, 1.0f);
        return min + (max - min) * percent;
    }

    private void updateSaturationBrightness(double mouseX, double mouseY, float x, float y, float size) {
        saturation = Mth.clamp((float) ((mouseX - x) / size), 0.0f, 1.0f);
        brightness = Mth.clamp(1.0f - (float) ((mouseY - y) / size), 0.0f, 1.0f);
    }

    private void updateHue(double mouseY, float y, float h) {
        hue = Mth.clamp((float) ((mouseY - y) / h), 0.0f, 1.0f);
    }

    private void updateAlpha(double mouseY, float y, float h) {
        alpha = Mth.clamp(1.0f - (float) ((mouseY - y) / h), 0.0f, 1.0f);
    }

    private void saveSettings() {
        if (module.customSettings == null) {
            module.customSettings = new SwingAnimation.CustomSwingSettings();
        }

        module.customSettings.xOffset = xOffset;
        module.customSettings.yOffset = yOffset;
        module.customSettings.zOffset = zOffset;
        module.customSettings.xRotation = xRotation;
        module.customSettings.yRotation = yRotation;
        module.customSettings.zRotation = zRotation;
        module.customSettings.animationSpeed = animationSpeed;
        module.customSettings.animationSize = animationSize;
        module.customSettings.hue = hue;
        module.customSettings.saturation = saturation;
        module.customSettings.brightness = brightness;
        module.customSettings.alpha = alpha;

        onClose();
    }

    private void resetSettings() {
        xOffset = 0.56f;
        yOffset = -0.52f;
        zOffset = -0.72f;
        xRotation = -180.0f;
        yRotation = 0.0f;
        zRotation = 0.0f;
        animationSpeed = 1.0f;
        animationSize = 6.0f;
        hue = 0.0f;
        saturation = 1.0f;
        brightness = 1.0f;
        alpha = 1.0f;
    }

    @Override
    public void onClose() {
        closing = true;
        closeAnimation.run(0, 0.2f, Easings.SINE_IN);
        GuiSounds.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
