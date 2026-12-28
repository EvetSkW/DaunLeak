package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventDisplay;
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
import daunleak.base.utils.render.Draw;
import lombok.Getter;

@Getter
@ModuleInfo(
        name = "Crosshair",
        desc = "Кастомный прицел",
        category = Category.RENDER
)
public class Crosshair extends Module {

    private static Crosshair instance;

    public final ModeSetting mode = new ModeSetting(this, "Стиль", "Динамический", "Прицел", "Круг", "Точка", "Кольцо");
    public final SliderSetting size = new SliderSetting(this, "Размер", 5.0f, 1.0f, 15.0f, 0.5f);
    public final SliderSetting gap = new SliderSetting(this, "Зазор", 3.0f, 0.0f, 12.0f, 0.5f);
    public final SliderSetting thickness = new SliderSetting(this, "Толщина", 1.5f, 0.5f, 4.0f, 0.25f);
    public final BooleanSetting dot = new BooleanSetting(this, "Точка в центре", true);
    public final BooleanSetting attackIndicator = new BooleanSetting(this, "Индикатор атаки", true);
    public final BooleanSetting dynamicMove = new BooleanSetting(this, "Динамика при движении", true);
    public final BooleanSetting hitAnimation = new BooleanSetting(this, "Анимация попадания", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Цвет", "Тема", "Свой");
    public final ColorSetting color = new ColorSetting(this, "Цвет прицела", 0xFFFFFFFF)
            .setVisible(() -> colorMode.is("Свой"));

    private final Animation dynamicAnim = new Animation();
    private final Animation hitAnim = new Animation();
    private long lastHitTime = 0;

    public Crosshair() {
        instance = this;
    }

    public static Crosshair getInstance() {
        return instance;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!isEnabled()) return;
        lastHitTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onRenderDisplay(EventDisplay event) {
        if (mc.player == null || mc.level == null) return;
        if (mc.gui.hud.isHidden()) return;

        float cx = mc.getWindow().getGuiScaledWidth() / 2f;
        float cy = mc.getWindow().getGuiScaledHeight() / 2f;

        boolean moving = mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.001 || !mc.player.onGround();
        dynamicAnim.run(moving && dynamicMove.getValue() ? 1.0 : 0.0, 0.3);
        dynamicAnim.update();
        float dynGapOffset = (float) (dynamicAnim.getValue() * 3.5f);

        boolean isHit = (System.currentTimeMillis() - lastHitTime) < 150;
        hitAnim.run(isHit && hitAnimation.getValue() ? 1.0 : 0.0, 0.15);
        hitAnim.update();
        float hitFactor = (float) hitAnim.getValue();

        int mainColor = getColor();
        if (hitFactor > 0.01f) {
            mainColor = ColorUtil.interpolateColor(mainColor, 0xFFFF3333, hitFactor);
        }

        float s = size.getValue();
        float g = gap.getValue() + dynGapOffset;
        float t = thickness.getValue();

        String currentMode = mode.getValue();

        switch (currentMode) {
            case "Динамический", "Прицел" -> {

                Draw.rect(cx - t / 2f, cy - g - s, t, s, mainColor, t / 2f);

                Draw.rect(cx - t / 2f, cy + g, t, s, mainColor, t / 2f);

                Draw.rect(cx - g - s, cy - t / 2f, s, t, mainColor, t / 2f);

                Draw.rect(cx + g, cy - t / 2f, s, t, mainColor, t / 2f);

                if (dot.getValue()) {
                    Draw.rect(cx - t / 2f, cy - t / 2f, t, t, mainColor, t / 2f);
                }
            }
            case "Круг" -> {
                float radius = s + g;
                Draw.outline(cx - radius, cy - radius, radius * 2f, radius * 2f, t, mainColor, radius);
                if (dot.getValue()) {
                    Draw.rect(cx - t, cy - t, t * 2f, t * 2f, mainColor, t);
                }
            }
            case "Точка" -> {
                float dotSize = Math.max(t * 1.5f, 2.5f);
                Draw.glow(cx - dotSize, cy - dotSize, dotSize * 2f, dotSize * 2f, mainColor, dotSize, 4f, 0.8f);
                Draw.rect(cx - dotSize / 2f, cy - dotSize / 2f, dotSize, dotSize, mainColor, dotSize / 2f);
            }
            case "Кольцо" -> {
                float radius = s + g;
                Draw.outline(cx - radius, cy - radius, radius * 2f, radius * 2f, t, mainColor, radius);

                Draw.rect(cx - t / 2f, cy - radius - 2f, t, 3f, mainColor);
                Draw.rect(cx - t / 2f, cy + radius - 1f, t, 3f, mainColor);
                Draw.rect(cx - radius - 2f, cy - t / 2f, 3f, t, mainColor);
                Draw.rect(cx + radius - 1f, cy - t / 2f, 3f, t, mainColor);
                if (dot.getValue()) {
                    Draw.rect(cx - t / 2f, cy - t / 2f, t, t, mainColor, t / 2f);
                }
            }
        }

        if (attackIndicator.getValue()) {
            float cooldown = mc.player.getAttackStrengthScale(0.0f);
            if (cooldown < 0.99f) {
                float cdRadius = s + g + 4.0f;
                Draw.circleProgress(cx, cy, cdRadius, t, cooldown, ColorUtil.multAlpha(mainColor, 0.75f));
            }
        }

        if (hitFactor > 0.05f) {
            float hmSize = 4.0f + hitFactor * 2.0f;
            float hmGap = 3.0f;
            int hmColor = ColorUtil.replAlpha(0xFFFF4444, hitFactor);
            Draw.rect(cx - hmGap - hmSize, cy - hmGap - hmSize, hmSize, t, hmColor, t / 2f);
            Draw.rect(cx + hmGap, cy + hmGap, hmSize, t, hmColor, t / 2f);
            Draw.rect(cx - hmGap - hmSize, cy + hmGap, hmSize, t, hmColor, t / 2f);
            Draw.rect(cx + hmGap, cy - hmGap - hmSize, hmSize, t, hmColor, t / 2f);
        }
    }

    private int getColor() {
        if (colorMode.is("Тема")) {
            return ColorUtil.getClientColor1(1);
        }
        return color.getValue();
    }
}
