package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.BestPoint;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class LegitRotation implements RotationAura {
    private float smoothedSpeed = 0.0f;

    public void reset() {
        this.smoothedSpeed = 0.0f;
    }

    private boolean isYawOnTarget(LivingEntity target, float currentYaw) {
        if (mc.player == null || target == null) return false;
        Vec3 eyePos = mc.player.getEyePosition();
        AABB box = target.getBoundingBox();
        double minDiff = Double.MAX_VALUE;
        double maxDiff = -Double.MAX_VALUE;
        double[] xs = new double[]{box.minX, box.maxX};
        double[] zs = new double[]{box.minZ, box.maxZ};
        for (double x : xs) {
            for (double z : zs) {
                double dx = x - eyePos.x;
                double dz = z - eyePos.z;
                float cornerYaw = (float) ((Mth.atan2(dz, dx) * 57.29577951308232) - 90.0);
                float diff = Mth.wrapDegrees(cornerYaw - currentYaw);
                if (diff < minDiff) {
                    minDiff = diff;
                }
                if (diff > maxDiff) {
                    maxDiff = diff;
                }
            }
        }
        return minDiff <= 0.0 && maxDiff >= 0.0;
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null) {
            reset();
            return;
        }

        float currentYaw = mc.player.getYRot();
        boolean isOnTarget = isYawOnTarget(target, currentYaw);
        Vec3 targetPoint = BestPoint.getMultipoint(target, 128.0);
        if (targetPoint == null || targetPoint.equals(Vec3.ZERO)) {
            targetPoint = target.getBoundingBox().getCenter();
        }

        Vec3 eyePos = mc.player.getEyePosition();
        double deltaX = targetPoint.x - eyePos.x;
        double deltaY = targetPoint.y - eyePos.y;
        double deltaZ = targetPoint.z - eyePos.z;
        double distance = Math.hypot(deltaX, deltaZ);
        float targetYaw = (float) ((Mth.atan2(deltaZ, deltaX) * 57.29577951308232) - 90.0);
        float targetPitch = (float) ((-Mth.atan2(deltaY, distance)) * 57.29577951308232);

        float yawDelta = Mth.wrapDegrees(targetYaw - currentYaw);
        float absDelta = Math.abs(yawDelta);
        float targetSpeed = 0.0f;
        if (!isOnTarget) {
            float randomFactor = ThreadLocalRandom.current().nextFloat(0.07f, 0.12f);
            float randomMaxSpeed = ThreadLocalRandom.current().nextFloat(0.9f, 1.5f);
            targetSpeed = Mth.clamp(absDelta * randomFactor, 0.01f, randomMaxSpeed);
        }
        this.smoothedSpeed = Mth.lerp(0.12f, this.smoothedSpeed, targetSpeed);
        if (this.smoothedSpeed < 0.0005f) {
            this.smoothedSpeed = 0.0f;
        }

        AttackAura.lastYaw = targetYaw;
        AttackAura.lastPitch = targetPitch;

        RotationProcess.update(
                new Rotation(targetYaw, targetPitch),
                this.smoothedSpeed,
                0.0f,
                this.smoothedSpeed,
                0.0f,
                1,
                1,
                true
        );
    }
}
