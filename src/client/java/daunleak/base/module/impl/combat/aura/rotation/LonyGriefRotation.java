package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class LonyGriefRotation implements RotationAura {
    private int ticksSinceLastJerk = 0;
    private int nextJerkTick = 8;
    private float yawSpeedMultiplier = 0.0f;
    private float pitchSpeedMultiplier = 0.0f;

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.level == null) {
            reset();
            return;
        }

        boolean inWater = mc.player.isInWater() || mc.player.isUnderWater() || target.isInWater() || target.isUnderWater();
        float heightMultiplier = inWater ? 0.65f : 0.6f;
        Vec3 targetVec = new Vec3(target.getX(), target.getY() + target.getBbHeight() * heightMultiplier, target.getZ());
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 diff = targetVec.subtract(eyePos);

        float targetYaw = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));

        if (inWater) {
            double torsoMiddleY = (target.getY() + target.getBbHeight() * 0.5) - mc.player.getEyeY();
            float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, Math.hypot(diff.x, diff.z)));
            targetPitch = Math.min(targetPitch, maxDownPitch);
        }

        targetPitch = Mth.clamp(targetPitch, -89.0f, 89.0f);

        Rotation currentRotation = new Rotation(mc.player.getYRot(), mc.player.getXRot());
        Rotation targetRotation = new Rotation(targetYaw, targetPitch);

        Rotation result = process(aura, currentRotation, targetRotation, target);

        RotationProcess.update(result, 360f, 360f, 360f, 360f, 1, 1, false);
    }

    public Rotation process(AttackAura aura, Rotation currentRotation, Rotation targetRotation, LivingEntity entity) {
        float yawDelta = Mth.wrapDegrees(targetRotation.getYaw() - currentRotation.getYaw());
        float pitchDelta = targetRotation.getPitch() - currentRotation.getPitch();

        float distance = aura != null ? aura.attackRange.getValue() + 1.0f : 4.0f;
        boolean hasTarget = entity != null;
        boolean hasTrace = hasTarget && RayTraceUtils.rayTraceEntity(currentRotation.getYaw(), currentRotation.getPitch(), distance, entity);

        float accelSpeed = 0.12f;
        if (Math.abs(yawDelta) > 15.0f) {
            accelSpeed = MathUtil.random(0.18f, 0.50f);
            yawDelta *= 1.5f;
        }

        if (!hasTrace) {
            yawSpeedMultiplier = MathUtil.interpolate(yawSpeedMultiplier, 1.0f, accelSpeed);
            pitchSpeedMultiplier = MathUtil.interpolate(pitchSpeedMultiplier, 1.0f, accelSpeed);
        } else {
            float decelSpeed = 0.55f;
            yawSpeedMultiplier = MathUtil.interpolate(yawSpeedMultiplier, 0.0f, decelSpeed);
            pitchSpeedMultiplier = MathUtil.interpolate(pitchSpeedMultiplier, 0.0f, decelSpeed);
        }

        boolean gliding = mc.player != null && mc.player.isFallFlying();
        float baseYawSpeed = MathUtil.random(58.0f, 72.0f) / (gliding ? 3f : 1f);
        float basePitchSpeed = MathUtil.random(22.0f, 32.0f) / (gliding ? 3f : 1f);

        float distanceFactor = Mth.clamp(Math.abs(yawDelta) / 15.0f, 0.35f, 1.0f);

        float yawSmoothMultiplier = yawSpeedMultiplier * yawSpeedMultiplier * (3 - 2 * yawSpeedMultiplier);
        float pitchSmoothMultiplier = pitchSpeedMultiplier * pitchSpeedMultiplier * (3 - 2 * pitchSpeedMultiplier);

        float yawSpeed = baseYawSpeed * yawSmoothMultiplier * distanceFactor;
        float pitchSpeed = basePitchSpeed * pitchSmoothMultiplier;

        if (Math.abs(yawDelta) > 5.0f) {
            float noise = (float) Math.sin(System.currentTimeMillis() / 20.0) * 5.0f;
            yawDelta += noise;
        }

        if (Math.abs(pitchDelta) > 3.0f) {
            float pitchNoise = (float) Math.cos(System.currentTimeMillis() / 20.0) * 1.5f;
            pitchDelta += pitchNoise;
        }

        ticksSinceLastJerk++;
        if (ticksSinceLastJerk >= nextJerkTick) {
            boolean isFliking = Math.abs(yawDelta) > 15.0f;
            if (!isFliking && hasTrace) {
                float jerkYaw = MathUtil.random(0.4f, 0.8f);
                float jerkPitch = MathUtil.random(0.5f, 0.9f);
                yawDelta *= jerkYaw;
                pitchDelta *= jerkPitch;
            }
            ticksSinceLastJerk = 0;
            nextJerkTick = (int) MathUtil.random(4, 10);
        }

        float clampedYawDelta = Mth.clamp(yawDelta, -yawSpeed, yawSpeed);
        float clampedPitchDelta = Mth.clamp(pitchDelta, -pitchSpeed, pitchSpeed);

        if (hasTrace && Math.abs(clampedYawDelta) < 0.2f) {
            clampedYawDelta = 0;
        }

        float finalYaw = currentRotation.getYaw() + clampedYawDelta;
        float finalPitch = Mth.clamp(currentRotation.getPitch() + clampedPitchDelta, -89.0f, 89.0f);

        boolean inWater = (mc.player != null && (mc.player.isInWater() || mc.player.isUnderWater()))
                || (entity != null && (entity.isInWater() || entity.isUnderWater()));
        if (inWater && entity != null && mc.player != null) {
            double torsoMiddleY = (entity.getY() + entity.getBbHeight() * 0.5) - mc.player.getEyeY();
            double diffX = entity.getX() - mc.player.getX();
            double diffZ = entity.getZ() - mc.player.getZ();
            float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, Math.hypot(diffX, diffZ)));
            finalPitch = Math.min(finalPitch, maxDownPitch);
        }

        finalPitch = Mth.clamp(finalPitch, -89.0f, 89.0f);

        finalYaw = GCD.applyGCDYaw(finalYaw, mc.player.getYRot());
        finalPitch = GCD.applyGCDPitch(finalPitch, mc.player.getXRot());

        return new Rotation(finalYaw, finalPitch);
    }

    public void reset() {
        ticksSinceLastJerk = 0;
        nextJerkTick = 8;
        yawSpeedMultiplier = 0.0f;
        pitchSpeedMultiplier = 0.0f;
    }
}
