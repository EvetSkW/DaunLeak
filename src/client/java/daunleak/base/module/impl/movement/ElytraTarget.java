package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.other.Instance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@ModuleInfo(
        name = "ElytraTarget",
        desc = "Автонаведение полёта на элитрах на цель",
        category = Category.MOVEMENT
)
public class ElytraTarget extends Module {

    public static ElytraTarget get() {
        return Instance.get(ElytraTarget.class);
    }

    public final BooleanSetting pitchAssist = new BooleanSetting(this, "Тангаж к цели", true);
    public final BooleanSetting usePredict = new BooleanSetting(this, "Учитывать ElytraPredict", true);
    public final SliderSetting maxDistance = new SliderSetting(this, "Макс дистанция", 50.0f, 5.0f, 100.0f, 1.0f);
    public final SliderSetting speedMultiplier = new SliderSetting(this, "Множитель скорости", 1.0f, 0.8f, 2.0f, 0.05f);

    public ElytraTarget() {
    }

    public boolean isActive() {
        if (!isEnabled()) return false;
        if (mc.player == null || mc.world == null) return false;
        if (!hasElytraEquipped() || !mc.player.isGliding()) return false;

        LivingEntity target = AttackAura.target;
        if (target == null || !target.isAlive()) return false;

        return mc.player.distanceTo(target) <= maxDistance.getValue();
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (!isActive()) return;

        LivingEntity target = AttackAura.target;
        if (target == null) return;

        Vec3d targetPos;
        if (usePredict.getValue() && ElytraPredict.get().isEnabled() && ElytraPredict.get().canPredict(target)) {
            targetPos = ElytraPredict.get().getPredictedPosition(target);
        } else {
            targetPos = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ());
        }

        Vec3d diff = targetPos.subtract(new Vec3d(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()));
        double dx = diff.x;
        double dy = diff.y;
        double dz = diff.z;
        double distXZ = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float targetPitch = (float) (-(MathHelper.atan2(dy, distXZ) * (180.0 / Math.PI)));

        if (!pitchAssist.getValue()) {
            targetPitch = mc.player.getPitch();
        }

        Vec3d lookVector = getVectorForRotation(targetPitch, targetYaw);
        float pitchRadians = targetPitch * ((float) Math.PI / 180.0f);

        Vec3d motion = mc.player.getVelocity();

        double d0 = 0.08;
        double d1 = Math.sqrt(lookVector.x * lookVector.x + lookVector.z * lookVector.z);
        double d3 = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        double d4 = lookVector.length();

        float f1 = MathHelper.cos(pitchRadians);
        f1 = (float) ((double) f1 * f1 * Math.min(1.0, d4 / 0.4));

        motion = motion.add(0.0, d0 * (-1.0 + (double) f1 * 0.75), 0.0);

        if (motion.y < 0.0 && d1 > 0.0) {
            double d5 = motion.y * -0.1 * (double) f1;
            motion = motion.add(lookVector.x * d5 / d1, d5, lookVector.z * d5 / d1);
        }

        if (pitchRadians < 0.0f && d1 > 0.0) {
            double d9 = d3 * (double) (-MathHelper.sin(pitchRadians)) * 0.04;
            motion = motion.add(-lookVector.x * d9 / d1, d9 * 3.2, -lookVector.z * d9 / d1);
        }

        if (d1 > 0.0) {
            motion = motion.add((lookVector.x / d1 * d3 - motion.x) * 0.1, 0.0, (lookVector.z / d1 * d3 - motion.z) * 0.1);
        }

        float mult = speedMultiplier.getValue().floatValue();
        motion = new Vec3d(motion.x * 0.99f * mult, motion.y * 0.98f, motion.z * 0.99f * mult);

        event.setMovement(motion);
        mc.player.setVelocity(motion);
    }

    public static Vec3d getVectorForRotation(float pitch, float yaw) {
        float f = pitch * ((float) Math.PI / 180.0f);
        float f1 = -yaw * ((float) Math.PI / 180.0f);
        float f2 = MathHelper.cos(f1);
        float f3 = MathHelper.sin(f1);
        float f4 = MathHelper.cos(f);
        float f5 = MathHelper.sin(f);
        return new Vec3d(f3 * f4, -f5, f2 * f4);
    }

    private boolean hasElytraEquipped() {
        return mc.player != null && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }
}
