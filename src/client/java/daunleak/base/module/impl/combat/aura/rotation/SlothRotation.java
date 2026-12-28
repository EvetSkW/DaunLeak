package daunleak.base.module.impl.combat.aura.rotation;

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
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class SlothRotation implements RotationAura {

    private int snapTicks = 0;
    private float smoothedYaw = 0.0f;
    private float smoothedPitch = 0.0f;
    private boolean initialized = false;

    private float recoilYaw = 0.0f;
    private float recoilPitch = 0.0f;

    @Override
    public void onAttack() {
        if (mc.player != null) {
            // Recoil jitter on hit
            recoilYaw = MathUtil.randomLerp(-0.35f, 0.35f);
            recoilPitch = MathUtil.randomLerp(-0.25f, 0.15f);
            snapTicks = 0;
        }
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.world == null) {
            reset();
            return;
        }

        FreeLookUtil.active = true;

        Vec3d eyePos = mc.player.getEyePos();
        Vec3d aimPoint = AuraUtility.getSmartPoint(target);
        if (aimPoint == null) {
            Box box = target.getBoundingBox();
            double heightPct = (mc.player.isTouchingWater() || target.isTouchingWater()) ? 0.52 : 0.68;
            aimPoint = new Vec3d(
                    (box.minX + box.maxX) / 2.0,
                    box.minY + (box.maxY - box.minY) * heightPct,
                    (box.minZ + box.maxZ) / 2.0
            );
        }

        Vec3d diff = aimPoint.subtract(eyePos);
        double distHoriz = Math.max(Math.hypot(diff.x, diff.z), 0.001);

        float targetYaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
        float targetPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(diff.y, distHoriz)), -89.5F, 89.5F);

        // Water pitch correction
        boolean inWater = mc.player.isTouchingWater() || mc.player.isSubmergedInWater() || target.isTouchingWater() || target.isSubmergedInWater();
        if (inWater) {
            double torsoMiddleY = (target.getY() + target.getHeight() * 0.52) - mc.player.getEyeY();
            float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, distHoriz));
            targetPitch = Math.min(targetPitch, maxDownPitch);
        }
        targetPitch = MathHelper.clamp(targetPitch, -89.5F, 89.5F);

        float cameraYaw = FreeLookUtil.freeYaw;
        float cameraPitch = FreeLookUtil.freePitch;

        if (!initialized) {
            smoothedYaw = cameraYaw;
            smoothedPitch = cameraPitch;
            initialized = true;
        }

        // Sloth 60-degree FOV check from camera angle
        float maxFov = 60.0f;
        float yawOffset = Math.abs(MathHelper.wrapDegrees(targetYaw - cameraYaw));
        float pitchOffset = Math.abs(targetPitch - cameraPitch);
        float totalOffset = (float) Math.hypot(yawOffset, pitchOffset);

        boolean inFov = yawOffset <= maxFov && totalOffset <= maxFov;

        // Trigger snap on attack timing
        canAttack = UpdateAttack.shouldAttack(target, false, true, true, (long) -MathUtil.random(40, 75), ranges);

        if (canAttack && inFov) {
            snapTicks = 1;
        }

        boolean isSnapping = snapTicks > 0 && inFov;
        if (snapTicks > 0) {
            snapTicks--;
        }

        // Decay recoil
        recoilYaw *= 0.65f;
        recoilPitch *= 0.65f;

        float goalYaw;
        float goalPitch;
        float speed;

        if (isSnapping) {
            // Instant snap directly to target hitbox
            goalYaw = targetYaw;
            goalPitch = targetPitch;
            speed = 360.0F;
        } else {
            // Return to camera view
            goalYaw = cameraYaw;
            goalPitch = cameraPitch;
            speed = (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) ? MathUtil.randomLerp(55.0F, 85.0F) : 360.0F;
        }

        float finalYaw;
        float finalPitch;

        if (isSnapping) {
            finalYaw = goalYaw;
            finalPitch = goalPitch;
            smoothedYaw = goalYaw;
            smoothedPitch = goalPitch;
        } else {
            if (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) {
                float yawDiff = MathHelper.wrapDegrees(goalYaw - smoothedYaw);
                float pitchDiff = goalPitch - smoothedPitch;
                smoothedYaw += yawDiff * MathUtil.randomLerp(0.22f, 0.35f);
                smoothedPitch += pitchDiff * MathUtil.randomLerp(0.22f, 0.35f);
                finalYaw = smoothedYaw;
                finalPitch = smoothedPitch;
            } else {
                finalYaw = goalYaw;
                finalPitch = goalPitch;
                smoothedYaw = goalYaw;
                smoothedPitch = goalPitch;
            }
        }

        if (!isSnapping) {
            finalYaw += recoilYaw;
            finalPitch += recoilPitch;
        }

        finalPitch = MathHelper.clamp(finalPitch, -89.5F, 89.5F);

        // Apply mouse GCD quantization for seamless anticheat bypass
        finalYaw = GCD.applyGCDYaw(finalYaw, mc.player.getYaw());
        finalPitch = GCD.applyGCDPitch(finalPitch, mc.player.getPitch());

        AttackAura.lastYaw = finalYaw;
        AttackAura.lastPitch = finalPitch;

        float returnSpeed = (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) ? MathUtil.randomLerp(40.0F, 60.0F) : 360.0F;

        RotationProcess.update(
                new Rotation(finalYaw, finalPitch),
                speed,
                speed,
                returnSpeed,
                returnSpeed,
                0,
                1,
                false
        );

        mc.player.bodyYaw = finalYaw;
        mc.player.headYaw = finalYaw;
    }

    public void reset() {
        initialized = false;
        snapTicks = 0;
        recoilYaw = 0.0f;
        recoilPitch = 0.0f;
    }
}
