package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class LonyGriefRotation implements RotationAura {
    private int ticksSinceLastJerk = 0;
    private int nextJerkTick = 8;
    private float yawSpeedMultiplier = 0.0f;
    private float pitchSpeedMultiplier = 0.0f;

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.world == null) {
            reset();
            return;
        }

        boolean inWater = mc.player.isTouchingWater() || mc.player.isSubmergedInWater() || target.isTouchingWater() || target.isSubmergedInWater();
        float heightMultiplier = inWater ? 0.65f : 0.6f;
        Vec3d targetVec = new Vec3d(target.getX(), target.getY() + target.getHeight() * heightMultiplier, target.getZ());
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d diff = targetVec.subtract(eyePos);

        float targetYaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));

        if (inWater) {
            double torsoMiddleY = (target.getY() + target.getHeight() * 0.5) - mc.player.getEyeY();
            float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, Math.hypot(diff.x, diff.z)));
            targetPitch = Math.min(targetPitch, maxDownPitch);
        }

        targetPitch = MathHelper.clamp(targetPitch, -89.0f, 89.0f);

        Rotation currentRotation = new Rotation(mc.player.getYaw(), mc.player.getPitch());
        Rotation targetRotation = new Rotation(targetYaw, targetPitch);

        Rotation result = process(aura, currentRotation, targetRotation, target);

        RotationProcess.update(result, 360f, 360f, 360f, 360f, 1, 1, false);
    }

    public Rotation process(AttackAura aura, Rotation currentRotation, Rotation targetRotation, LivingEntity entity) {
        float yawDelta = MathHelper.wrapDegrees(targetRotation.getYaw() - currentRotation.getYaw());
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

        boolean gliding = mc.player != null && mc.player.isGliding();
        float baseYawSpeed = MathUtil.random(58.0f, 72.0f) / (gliding ? 3f : 1f);
        float basePitchSpeed = MathUtil.random(22.0f, 32.0f) / (gliding ? 3f : 1f);

        float distanceFactor = MathHelper.clamp(Math.abs(yawDelta) / 15.0f, 0.35f, 1.0f);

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

        float clampedYawDelta = MathHelper.clamp(yawDelta, -yawSpeed, yawSpeed);
        float clampedPitchDelta = MathHelper.clamp(pitchDelta, -pitchSpeed, pitchSpeed);

        if (hasTrace && Math.abs(clampedYawDelta) < 0.2f) {
            clampedYawDelta = 0;
        }

        float finalYaw = currentRotation.getYaw() + clampedYawDelta;
        float finalPitch = MathHelper.clamp(currentRotation.getPitch() + clampedPitchDelta, -89.0f, 89.0f);

        boolean inWater = (mc.player != null && (mc.player.isTouchingWater() || mc.player.isSubmergedInWater()))
                || (entity != null && (entity.isTouchingWater() || entity.isSubmergedInWater()));
        if (inWater && entity != null && mc.player != null) {
            double torsoMiddleY = (entity.getY() + entity.getHeight() * 0.5) - mc.player.getEyeY();
            double diffX = entity.getX() - mc.player.getX();
            double diffZ = entity.getZ() - mc.player.getZ();
            float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, Math.hypot(diffX, diffZ)));
            finalPitch = Math.min(finalPitch, maxDownPitch);
        }

        finalPitch = MathHelper.clamp(finalPitch, -89.0f, 89.0f);

        finalYaw = GCD.applyGCDYaw(finalYaw, mc.player.getYaw());
        finalPitch = GCD.applyGCDPitch(finalPitch, mc.player.getPitch());

        return new Rotation(finalYaw, finalPitch);
    }

    public void reset() {
        ticksSinceLastJerk = 0;
        nextJerkTick = 8;
        yawSpeedMultiplier = 0.0f;
        pitchSpeedMultiplier = 0.0f;
    }
}
