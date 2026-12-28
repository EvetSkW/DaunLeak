package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.FogEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.util.math.MathHelper;

@ModuleInfo(
        name = "World Tweaks",
        desc = "Кастомизация погоды, времени и освещения",
        category = Category.RENDER
)
public class WorldTweaks extends Module {

    public static final String SKY_DEEP_SPACE = "Deep Space";
    public static final String SKY_NEBULA = "Nebula";
    public static final String SKY_PLASMA = "Plasma";

    private static final long DAY_LENGTH = 24_000L;

    public static WorldTweaks get() {
        return Instance.get(WorldTweaks.class);
    }

    public final BooleanSetting changeTime = new BooleanSetting(this, "Менять время", false);
    public final ModeSetting timeOfDay = new ModeSetting(
            this,
            "Время суток",
            "Day",
            "Night",
            "Sunset",
            "Midnight",
            "Sunrise"
    ).setVisible(() -> this.changeTime.getValue());

    public final BooleanSetting changeFog = new BooleanSetting(this, "Менять туман", false);
    public final SliderSetting fogDistance = new SliderSetting(
            this,
            "Дистанция тумана",
            90.0F,
            10.0F,
            200.0F,
            1.0F
    ).setVisible(() -> this.changeFog.getValue());
    public final ModeSetting fogColorMode = new ModeSetting(
            this,
            "Режим цвета тумана",
            "Тема",
            "Свой"
    ).setVisible(() -> this.changeFog.getValue());
    public final ColorSetting fogColor = new ColorSetting(
            this,
            "Цвет тумана",
            0xFF6E74E3
    ).setVisible(() -> this.changeFog.getValue() && this.fogColorMode.is("Свой"));

    public final BooleanSetting changeSky = new BooleanSetting(this, "Менять небо", false);
    public final ModeSetting skyEffect = new ModeSetting(
            this,
            "Эффект неба",
            SKY_DEEP_SPACE,
            SKY_DEEP_SPACE,
            SKY_NEBULA,
            SKY_PLASMA
    ).setVisible(() -> this.changeSky.getValue());
    public final ColorSetting skyColor1 = new ColorSetting(
            this,
            "Основной цвет",
            0xFF7986CB
    ).setVisible(() -> this.changeSky.getValue());
    public final ColorSetting skyColor2 = new ColorSetting(
            this,
            "Вторичный цвет",
            0xFF7986CB
    ).setVisible(() -> this.changeSky.getValue());
    public final SliderSetting skySpeed = new SliderSetting(
            this,
            "Скорость неба",
            4.0F,
            0.1F,
            8.0F,
            0.1F
    ).setVisible(() -> this.changeSky.getValue());
    public final SliderSetting skyIntensity = new SliderSetting(
            this,
            "Интенсивность неба",
            3.0F,
            0.1F,
            5.0F,
            0.1F
    ).setVisible(() -> this.changeSky.getValue());

    public final BooleanSetting changeSaturation = new BooleanSetting(this, "Насыщенность", false);
    public final SliderSetting saturationAmount = new SliderSetting(
            this,
            "Сила насыщенности",
            0.5F,
            -1.0F,
            2.0F,
            0.05F
    ).setVisible(() -> this.changeSaturation.getValue());

    public final BooleanSetting changeWorldColor = new BooleanSetting(this, "Цвет мира", false);
    public final ModeSetting worldColorMode = new ModeSetting(
            this,
            "Режим цвета мира",
            "Тема",
            "Свой"
    ).setVisible(() -> this.changeWorldColor.getValue());
    public final ColorSetting worldColor = new ColorSetting(
            this,
            "Цвет мира",
            0xFFFFFFFF
    ).setVisible(() -> this.changeWorldColor.getValue() && this.worldColorMode.is("Свой"));

    private final Animation timeAnimation = new Animation();
    private String lastSelectedTime;

    public WorldTweaks() {
        resetTimeAnimation();
    }

    @Override
    protected void onEnable() {
        resetTimeAnimation();
    }

    public long getCustomTime() {
        this.timeAnimation.update();
        String selected = this.timeOfDay.getValue();
        if (this.lastSelectedTime == null || !selected.equals(this.lastSelectedTime)) {
            float current = (float) this.timeAnimation.getValue();
            float target = targetTime(selected);
            this.timeAnimation.run(
                    current + shortestDifference(current, target),
                    3.0,
                    Easings.CUBIC_OUT
            );
            this.lastSelectedTime = selected;
        }
        return normalizeTime((float) this.timeAnimation.getValue());
    }

    public void applyFog(FogData fog) {
        float end = this.fogDistance.getValue();
        float span = MathHelper.clamp(end / 10.0F, 4.0F, 64.0F);
        float start = Math.max(0.0F, end - span);
        fog.environmentalStart = start;
        fog.environmentalEnd = end;
        fog.skyEnd = end;
        fog.cloudEnd = end;
    }

    public int resolvedFogColor() {
        if (this.fogColorMode.is("Тема")) {
            return ColorUtil.getClientColor1(1);
        }
        return this.fogColor.getValue();
    }

    public boolean usesSky() {
        return isEnabled() && this.changeSky.getValue();
    }

    public boolean usesSaturation() {
        return isEnabled() && this.changeSaturation.getValue()
                && Math.abs(this.saturationAmount.getValue()) > 1.0E-4F;
    }

    public float getSaturationFactor() {
        if (!usesSaturation()) return 1.0F;
        float sat = 1.0F + this.saturationAmount.getValue();
        return Math.max(0.0F, sat);
    }

    public boolean usesWorldColor() {
        return isEnabled() && this.changeWorldColor.getValue();
    }

    public int resolvedWorldColor() {
        if (this.worldColorMode.is("Тема")) {
            return ColorUtil.getClientColor1(1);
        }
        return this.worldColor.getValue();
    }

    @EventHandler
    public void onFog(FogEvent e) {
        CustomFog customFog = CustomFog.get();
        if (customFog != null && customFog.isEnabled()) {
            return;
        }
        if (this.changeFog.getValue()) {
            e.setDistance(this.fogDistance.getValue());
            e.setColor(resolvedFogColor());
            e.cancel();
        }
    }

    private void resetTimeAnimation() {
        String mode = this.timeOfDay != null ? this.timeOfDay.getValue() : "Day";
        float target = targetTime(mode);
        this.timeAnimation.set(target);
        this.lastSelectedTime = mode;
    }

    private static float targetTime(String time) {
        if (time == null) return 1_000.0F;
        return switch (time) {
            case "Night", "Ночь" -> 13_000.0F;
            case "Sunset", "Закат" -> 12_000.0F;
            case "Midnight", "Полночь" -> 18_000.0F;
            case "Sunrise", "Рассвет" -> 23_000.0F;
            default -> 1_000.0F;
        };
    }

    private static float shortestDifference(float current, float target) {
        double difference = (target - current % DAY_LENGTH + DAY_LENGTH * 1.5D) % DAY_LENGTH
                - DAY_LENGTH / 2.0D;
        return (float) difference;
    }

    private static long normalizeTime(float time) {
        long normalized = (long) time % DAY_LENGTH;
        return normalized < 0L ? normalized + DAY_LENGTH : normalized;
    }
}
