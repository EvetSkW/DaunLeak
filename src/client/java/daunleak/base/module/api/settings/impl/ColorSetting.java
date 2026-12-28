package daunleak.base.module.api.settings.impl;

import lombok.Getter;
import lombok.Setter;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.animation.satoshi.Animation;

import java.awt.*;
import java.util.function.Supplier;

@Getter
@Setter
public class ColorSetting extends Setting<Integer> {

    public boolean pickerOpen = false;

    public Animation pickerAnim = new EaseInOutQuad(220, 1);

    public boolean paletteOpen = false;

    public Animation paletteAnim = new EaseInOutQuad(220, 1);

    private float hue = 0;
    private float saturation = 1;
    private float brightness = 1;
    private float alpha = 1;
    private int[] presets;

    private float defaultHue = 0;
    private float defaultSaturation = 1;
    private float defaultBrightness = 1;
    private float defaultAlpha = 1;
    private boolean defaultSet = false;

    public static final int[] PALETTE_COLORS = {
        0xFFFF0000,
        0xFFFF7F00,
        0xFFFFFF00,
        0xFF00FF00,
        0xFF00FFFF,
        0xFF0000FF,
        0xFF8B00FF,
        0xFFFF00FF,
        0xFFFFFFFF,
        0xFFC0C0C0,
        0xFF808080,
        0xFF000000,
        0xFF800000,
        0xFF808000,
        0xFF008000,
        0xFF800080,
        0xFF008080,
        0xFF000080,
        0xFFFF1493,
        0xFF00CED1,
        0xFF9400D3,
        0xFFFFD700,
        0xFFFF69B4,
        0xFF7FFF00
    };

    public ColorSetting(Module parent, String name) {
        super(parent, name, 0);
    }

    public ColorSetting(Module parent, String name, int color) {
        super(parent, name, color);
        setColor(color);
    }

    public ColorSetting setColor(int color) {
        float[] hsb = Color.RGBtoHSB(
                (color >> 16) & 0xFF,
                (color >> 8) & 0xFF,
                color & 0xFF,
                null
        );

        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
        alpha = ((color >> 24) & 0xFF) / 255f;

        if (!defaultSet) {
            defaultHue = hue;
            defaultSaturation = saturation;
            defaultBrightness = brightness;
            defaultAlpha = alpha;
            defaultSet = true;
        }

        super.set(getColor());
        return this;
    }

    public void reset() {
        if (defaultSet) {
            hue = defaultHue;
            saturation = defaultSaturation;
            brightness = defaultBrightness;
            alpha = defaultAlpha;
        } else {
            hue = 0;
            saturation = 1;
            brightness = 1;
            alpha = 1;
        }
        super.set(getColor());
    }

    public ColorSetting presets(int... presets) {
        this.presets = presets;
        return this;
    }

    @Override
    public ColorSetting setVisible(Supplier<Boolean> value) {
        return (ColorSetting) super.setVisible(value);
    }

    @Override
    public ColorSetting onAction(Runnable action) {
        return (ColorSetting) super.onAction(action);
    }

    @Override
    public ColorSetting onSetVisible(Runnable action) {
        return (ColorSetting) super.onSetVisible(action);
    }

    @Override
    public ColorSetting set(Integer value) {
        super.set(value);

        if (value != null) {
            float[] hsb = Color.RGBtoHSB(
                    (value >> 16) & 0xFF,
                    (value >> 8) & 0xFF,
                    value & 0xFF,
                    null
            );
            hue = hsb[0];
            saturation = hsb[1];
            brightness = hsb[2];
            alpha = ((value >> 24) & 0xFF) / 255f;
        }
        return this;
    }

    public int getColor() {
        return (getColorWithAlpha() & 0x00FFFFFF) | (Math.round(alpha * 255) << 24);
    }

    public int getColorWithAlpha() {
        return Color.HSBtoRGB(hue, saturation, brightness);
    }

    @Override
    public Integer getValue() {
        return getColor();
    }
}