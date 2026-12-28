package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.TimerUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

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

        if (mc.player.hurtTime > 0 && target.isSwinging()) {
            disabled = true;
            timer.reset();
        }

        if (timer.hasTimeElapsed(500)) {
            disabled = false;
        }

        return !disabled;
    }

    public Vec3 getPredictedPosition(LivingEntity target) {
        if (target == null) return Vec3.ZERO;
        double dist = getElytraDistance(target);
        Vec3 add = new Vec3(0, Mth.clamp(target.getY() - target.getBbHeight(), 0, target.getBbHeight() / 2.0f), 0);
        Vec3 targetPos = new Vec3(target.getX(), target.getY(), target.getZ()).add(add);
        Vec3 motionOffset = target.getDeltaMovement().scale(dist);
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
