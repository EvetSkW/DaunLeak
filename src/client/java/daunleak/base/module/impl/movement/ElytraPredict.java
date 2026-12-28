package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.TimerUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@ModuleInfo(
        name = "ElytraPredict",
        desc = "Предикт траектории полёта на элитрах",
        category = Category.MOVEMENT
)
public class ElytraPredict extends Module {

    public static ElytraPredict get() {
        return Instance.get(ElytraPredict.class);
    }

    public final SliderSetting elytradistance = new SliderSetting(this, "Дистанция обгона", 3.0F, 0.0F, 4.25F, 0.05F);
    public final TimerUtil timer = new TimerUtil();
    public boolean disabled = false;

    public ElytraPredict() {
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (timer.hasTimeElapsed(500)) {
            disabled = false;
        }
    }

    public double getElytraDistance(LivingEntity target) {
        return elytradistance.getValue().floatValue();
    }

    public boolean canPredict(LivingEntity target) {
        if (mc.player == null || target == null) return false;

        if (mc.player.hurtTime > 0 && target.handSwinging) {
            disabled = true;
            timer.reset();
        }

        if (timer.hasTimeElapsed(500)) {
            disabled = false;
        }

        return !disabled;
    }

    public Vec3d getPredictedPosition(LivingEntity target) {
        if (target == null) return Vec3d.ZERO;
        double dist = getElytraDistance(target);
        Vec3d add = new Vec3d(0, MathHelper.clamp(target.getY() - target.getHeight(), 0, target.getHeight() / 2.0f), 0);
        Vec3d targetPos = new Vec3d(target.getX(), target.getY(), target.getZ()).add(add);
        Vec3d motionOffset = target.getVelocity().multiply(dist);
        if (canPredict(target)) {
            targetPos = targetPos.add(motionOffset);
        }
        return targetPos;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        disabled = false;
        timer.reset();
    }
}
