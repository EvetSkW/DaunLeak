package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;

import daunleak.base.utils.math.MathUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class SlimeWorldRotation implements RotationAura {

    private float currentSpeedYaw = 50;
    private float currentSpeedPitch = 20;

    private float currentSpeedYawf = 0;
    private float currentSpeedPitchf = 0;

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null) return;

        Vec3 vec = AuraUtility.getVector4(target);

        boolean isBypass = false;

        float yawJitter = (float) (Math.cos(System.currentTimeMillis() / 200D) * MathUtil.randomLerp(6, 8));
        float pitchJitter = (float) (Math.sin(System.currentTimeMillis() / 200D) * MathUtil.randomLerp(6, 8));

        float targetSpeedYaw = isBypass ? MathUtil.randomLerp(52, 60) : MathUtil.randomLerp(35, 40);
        float targetSpeedPitch = isBypass ? MathUtil.randomLerp(12, 18) : MathUtil.randomLerp(4, 8);

        float rawYaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
        float rawPitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90F, 90F);

        float smoothFactor = 0.6f;

        if (RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), 5, target)) {
            targetSpeedYaw = 0;
            targetSpeedPitch = 0;
        }

        currentSpeedYaw += (targetSpeedYaw - currentSpeedYaw) * smoothFactor;
        currentSpeedPitch += (targetSpeedPitch - currentSpeedPitch) * smoothFactor;

        float finalYaw = rawYaw + yawJitter;
        float finalPitch = Mth.clamp(rawPitch + pitchJitter, -90F, 90F);

        double torsoMiddleY = (target.getY() + target.getBbHeight() * 0.4) - mc.player.getEyeY();
        float maxDownPitch = (float) -Math.toDegrees(Math.atan2(torsoMiddleY, Math.hypot(vec.x, vec.z)));
        finalPitch = Math.min(finalPitch, maxDownPitch);
        finalPitch = Mth.clamp(finalPitch, -90F, 90F);

        RotationProcess.update(new Rotation(finalYaw, finalPitch),
                currentSpeedYaw, currentSpeedPitch, MathUtil.random(360, 390), MathUtil.random(360, 390), (int)
                        MathUtil.random(3, 5), 1, false);
    }
}