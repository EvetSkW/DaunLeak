package daunleak.base.module.impl.combat.aura.rotation;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.UpdateAttack;
import daunleak.base.utils.math.MathUtil;

public class ReallyWorldRotation implements RotationAura {

    private int snapTicks = 0;

    private float smoothedYaw = 0;
    private float smoothedPitch = 0;
    private boolean smoothInitialized = false;

    private float hitJerkYaw = 0.0f;
    private float hitJerkPitch = 0.0f;

    @Override
    public void onAttack() {
        if (mc.player != null) {

            hitJerkYaw = MathUtil.randomLerp(-0.6f, 0.6f);
            hitJerkPitch = MathUtil.randomLerp(-0.4f, 0.4f);

            snapTicks = 0;
        }
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null) return;

        if (!mc.player.isSubmergedInWater()) {
            FreeLookUtil.active = true;

            Vec3d vec = AuraUtility.getVector6(target);
            if (vec == null || vec.equals(Vec3d.ZERO)) {
                vec = AuraUtility.getVector2(target);
            }

            float rawYaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
            float rawPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90F, 90F);

            canAttack = UpdateAttack.shouldAttack(target, false, true, true, (long) -MathUtil.random(40, 75), ranges);

            if (canAttack) {

                snapTicks = MathUtil.randomInt(1, 2);
            }

            boolean isSnapping = snapTicks > 0;
            if (snapTicks > 0) {
                snapTicks--;
            }

            float cameraYaw = FreeLookUtil.freeYaw;
            float cameraPitch = FreeLookUtil.freePitch;

            if (!smoothInitialized) {
                smoothedYaw = mc.player.getYaw();
                smoothedPitch = mc.player.getPitch();
                smoothInitialized = true;
            }

            float goalYaw;
            float goalPitch;
            float lerpFactor;

            if (isSnapping) {

                goalYaw = rawYaw;
                goalPitch = rawPitch;
                lerpFactor = 1.0f;
            } else {

                goalYaw = cameraYaw;
                goalPitch = cameraPitch;
                if (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) {
                    lerpFactor = MathUtil.randomLerp(0.18f, 0.28f);
                } else {
                    lerpFactor = 1.0f;
                }
            }

            if (!aura.pitchFlickActive) {
                float yawDiff = MathHelper.wrapDegrees(goalYaw - smoothedYaw);
                smoothedYaw += yawDiff * lerpFactor;
                smoothedPitch += (goalPitch - smoothedPitch) * lerpFactor;
                smoothedPitch = MathHelper.clamp(smoothedPitch, -90F, 90F);

                AttackAura.lastYaw = smoothedYaw;
                AttackAura.lastPitch = smoothedPitch;
            }

            float speedYaw;
            float speedPitch;
            if (isSnapping) {
                speedYaw = 360.0F;
                speedPitch = 360.0F;
            } else {
                if (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) {
                    speedYaw = MathUtil.randomLerp(45.0F, 65.0F);
                    speedPitch = MathUtil.randomLerp(30.0F, 50.0F);
                } else {
                    speedYaw = 360.0F;
                    speedPitch = 360.0F;
                }
            }

            float jitterSmoothness = isSnapping ? 0.4f : 0.2f;

            hitJerkYaw *= 0.7f;
            hitJerkPitch *= 0.7f;

            if (aura.pitchFlickActive) {
                if (System.currentTimeMillis() > aura.pitchFlickEndTime) {
                    aura.pitchFlickActive = false;
                } else {
                    AttackAura.lastYaw += MathUtil.random(-60, 60);
                }
            }

            if (aura.justAttacked && System.currentTimeMillis() >= aura.attackFlickAt) {
                aura.justAttacked = false;
            }

            float finalYaw = AttackAura.lastYaw + hitJerkYaw;
            float finalPitch = MathHelper.clamp(AttackAura.lastPitch + hitJerkPitch, -90F, 90F);

            finalYaw = GCD.applyGCDYaw(finalYaw, mc.player.getYaw());
            finalPitch = GCD.applyGCDPitch(finalPitch, mc.player.getPitch());

            float returnSpeed = (aura != null && aura.typeOtvodka != null && aura.typeOtvodka.is("Плавная")) ? MathUtil.randomLerp(30.0F, 45.0F) : 360.0F;

            RotationProcess.update(new Rotation(finalYaw, finalPitch),
                    speedYaw,
                    speedPitch,
                    returnSpeed,
                    returnSpeed,
                    0,
                    1,
                    false);
        }
    }
}

