package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class HvHRotation implements RotationAura {

    @Override
    public void onAttack() {
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.world == null) {
            return;
        }

        FreeLookUtil.active = true;

        Vec3d eyePos = mc.player.getEyePos();
        Vec3d targetPoint = AuraUtility.getClosestVec(eyePos, target.getBoundingBox());
        Vec3d diff = targetPoint.subtract(eyePos);

        float targetYaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0F);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));
        targetPitch = MathHelper.clamp(targetPitch, -89.9F, 89.9F);

        float finalYaw = GCD.applyGCDYaw(targetYaw, mc.player.getYaw());
        float finalPitch = GCD.applyGCDPitch(targetPitch, mc.player.getPitch());
        finalPitch = MathHelper.clamp(finalPitch, -89.9F, 89.9F);

        AttackAura.lastYaw = finalYaw;
        AttackAura.lastPitch = finalPitch;

        RotationProcess.update(
                new Rotation(finalYaw, finalPitch),
                360.0F,
                360.0F,
                360.0F,
                360.0F,
                0,
                1,
                false
        );

        mc.player.bodyYaw = finalYaw;
        mc.player.headYaw = finalYaw;
    }
}
