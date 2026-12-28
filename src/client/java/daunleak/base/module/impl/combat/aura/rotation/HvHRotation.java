package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class HvHRotation implements RotationAura {

    @Override
    public void onAttack() {
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.level == null) {
            return;
        }

        FreeLookUtil.active = true;

        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 targetPoint = AuraUtility.getClosestVec(eyePos, target.getBoundingBox());
        Vec3 diff = targetPoint.subtract(eyePos);

        float targetYaw = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0F);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));
        targetPitch = Mth.clamp(targetPitch, -89.9F, 89.9F);

        float finalYaw = GCD.applyGCDYaw(targetYaw, mc.player.getYRot());
        float finalPitch = GCD.applyGCDPitch(targetPitch, mc.player.getXRot());
        finalPitch = Mth.clamp(finalPitch, -89.9F, 89.9F);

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

        mc.player.yBodyRot = finalYaw;
        mc.player.yHeadRot = finalYaw;
    }
}
