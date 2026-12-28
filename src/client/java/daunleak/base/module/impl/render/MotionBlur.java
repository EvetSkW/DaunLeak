package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.render.MotionBlurPipeline;

@ModuleInfo(
        name = "MotionBlur",
        desc = "Сглаживает движение и делает игру плавной",
        category = Category.RENDER
)
public class MotionBlur extends Module {

    public static MotionBlur get() {
        return Instance.get(MotionBlur.class);
    }

    public final SliderSetting blurAmount = new SliderSetting(
            this,
            "Сила размытия",
            5.0F,
            1.0F,
            10.0F,
            0.5F
    );

    public final ModeSetting mode = new ModeSetting(
            this,
            "Режим",
            "Обычный",
            "Динамический",
            "Фосфор"
    );

    public final BooleanSetting movementOnly = new BooleanSetting(
            this,
            "Только в движении",
            false
    );

    private double lastPlayerX;
    private double lastPlayerY;
    private double lastPlayerZ;
    private float lastPlayerYaw;
    private float lastPlayerPitch;

    @Override
    public void onEnable() {
        super.onEnable();
        MotionBlurPipeline.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        MotionBlurPipeline.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null) {
            MotionBlurPipeline.reset();
            return;
        }

        double dx = mc.player.getX() - lastPlayerX;
        double dy = mc.player.getY() - lastPlayerY;
        double dz = mc.player.getZ() - lastPlayerZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Reset history if player teleports / changes dimension (distance jump > 16 blocks)
        if (distSq > 256.0) {
            MotionBlurPipeline.reset();
        }

        lastPlayerX = mc.player.getX();
        lastPlayerY = mc.player.getY();
        lastPlayerZ = mc.player.getZ();
        lastPlayerYaw = mc.player.getYaw();
        lastPlayerPitch = mc.player.getPitch();
    }

    public void render() {
        if (mc.world == null || mc.player == null) {
            MotionBlurPipeline.reset();
            return;
        }

        // Map 1.0..10.0 slider to 0.1..0.85 blend factor
        float baseFactor = (blurAmount.getValue() / 10.0F) * 0.85F;

        double moveSpeed = Math.hypot(mc.player.getX() - lastPlayerX, mc.player.getZ() - lastPlayerZ);
        double rotSpeed = Math.hypot(mc.player.getYaw() - lastPlayerYaw, mc.player.getPitch() - lastPlayerPitch);

        boolean isMoving = moveSpeed > 0.005 || rotSpeed > 0.1 || (mc.player.handSwinging);

        if (movementOnly.getValue() && !isMoving) {
            MotionBlurPipeline.reset();
            return;
        }

        float factor = baseFactor;
        int modeIndex = 0;

        if (mode.is("Динамический")) {
            modeIndex = 1;
            float motionIntensity = (float) Math.min(1.0, (moveSpeed * 3.5) + (rotSpeed * 0.06) + 0.15);
            factor = baseFactor * (0.3F + 0.7F * motionIntensity);
        } else if (mode.is("Фосфор")) {
            modeIndex = 2;
        }

        MotionBlurPipeline.draw(factor, modeIndex);
    }
}
