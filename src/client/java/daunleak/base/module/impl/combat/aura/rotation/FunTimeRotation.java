package daunleak.base.module.impl.combat.aura.rotation;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.utils.aura.UpdateAttack;
import daunleak.base.utils.math.MathUtil;

public class FunTimeRotation implements RotationAura {

    private float smoothedYaw = 0;
    private float smoothedPitch = 0;
    private boolean initialized = false;

    private float microNoiseYaw = 0;
    private float microNoisePitch = 0;
    private long lastNoiseUpdate = 0;

    private float recoilYaw = 0;
    private float recoilPitch = 0;

    @Override
    public void onAttack() {
        if (mc.player != null) {
            // Subtle natural micro-recoil on hit (humanized, 0.2-0.4 deg)
            recoilYaw = MathUtil.randomLerp(-0.35f, 0.35f);
            recoilPitch = MathUtil.randomLerp(-0.25f, 0.15f);
        }
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.world == null) {
            initialized = false;
            return;
        }

        FreeLookUtil.active = true;

        Vec3d eyePos = mc.player.getEyePos();
        Vec3d aimPoint = AuraUtility.getSmartPoint(target);
        if (aimPoint == null) {
            Box box = target.getBoundingBox();
            double heightPct = (mc.player.isTouchingWater() || target.isTouchingWater()) ? 0.55 : 0.68;
            aimPoint = new Vec3d(
                    (box.minX + box.maxX) / 2.0,
                    box.minY + (box.maxY - box.minY) * heightPct,
                    (box.minZ + box.maxZ) / 2.0
            );
        }

        Vec3d diff = aimPoint.subtract(eyePos);
        double distHoriz = Math.max(Math.hypot(diff.x, diff.z), 0.01);

        float targetYaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
        float targetPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(diff.y, distHoriz)), -89.5F, 89.5F);

        float currentYaw = mc.player.getYaw();
        float currentPitch = mc.player.getPitch();

        if (!initialized) {
            smoothedYaw = currentYaw;
            smoothedPitch = currentPitch;
            initialized = true;
        }

        // Decay recoil
        recoilYaw *= 0.65f;
        recoilPitch *= 0.65f;

        // Subtle organic noise (human hand tremor)
        long now = System.currentTimeMillis();
        if (now - lastNoiseUpdate > 45) {
            microNoiseYaw = (float) (Math.sin(now / 120.0) * 0.35 + Math.cos(now / 55.0) * 0.15);
            microNoisePitch = (float) (Math.cos(now / 140.0) * 0.25 + Math.sin(now / 70.0) * 0.10);
            lastNoiseUpdate = now;
        }

        float yawDelta = MathHelper.wrapDegrees(targetYaw - smoothedYaw);
        float pitchDelta = targetPitch - smoothedPitch;
        float totalDelta = (float) Math.hypot(yawDelta, pitchDelta);

        // Dynamic interpolation factor based on angular distance
        float lerpFactor;
        if (totalDelta > 45.0f) {
            lerpFactor = MathUtil.randomLerp(0.60f, 0.75f);
        } else if (totalDelta > 15.0f) {
            lerpFactor = MathUtil.randomLerp(0.45f, 0.60f);
        } else if (totalDelta > 5.0f) {
            lerpFactor = MathUtil.randomLerp(0.35f, 0.50f);
        } else {
            lerpFactor = MathUtil.randomLerp(0.25f, 0.38f);
        }

        smoothedYaw += yawDelta * lerpFactor;
        smoothedPitch += pitchDelta * lerpFactor;
        smoothedPitch = MathHelper.clamp(smoothedPitch, -89.5F, 89.5F);

        float finalYaw = smoothedYaw + microNoiseYaw + recoilYaw;
        float finalPitch = MathHelper.clamp(smoothedPitch + microNoisePitch + recoilPitch, -89.5F, 89.5F);

        // Apply mouse GCD to ensure bypass on FunTime/Grim/Matrix
        finalYaw = GCD.applyGCDYaw(finalYaw, currentYaw);
        finalPitch = GCD.applyGCDPitch(finalPitch, currentPitch);

        AttackAura.lastYaw = finalYaw;
        AttackAura.lastPitch = finalPitch;

        float speedYaw = MathUtil.randomLerp(75.0F, 110.0F);
        float speedPitch = MathUtil.randomLerp(45.0F, 65.0F);

        RotationProcess.update(
                new Rotation(finalYaw, finalPitch),
                speedYaw,
                speedPitch,
                MathUtil.randomLerp(60.0F, 80.0F),
                MathUtil.randomLerp(40.0F, 60.0F),
                1,
                1,
                false
        );
    }
}
