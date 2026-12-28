package daunleak.base.module.impl.combat.aura.rotation.neuro;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.math.ServerUtil;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@Environment(value = EnvType.CLIENT)
public class NeuroRotation implements RotationAura {
    private static final float REACH_SLACK = 0.45f;
    private static final float TEMPERATURE = 0.7f;
    private static final int CANDIDATES = 4;
    private static final int FREEZE_CUT = 12;
    private static final float DEFAULT_PITCH_SPEED = 1.1f;
    private static final float WATER_PITCH_SPEED = 0.8f;
    private static final float SILENT_FOV_YAW = 5.0f;
    private static final float SILENT_FOV_PITCH = 15.0f;
    private static final float SILENT_DIST = 3.0f;

    private final NeuroAimSolver solver = new NeuroAimSolver();
    private final NeuroAimSolver silentSolver = new NeuroAimSolver();
    private final NeuroDataRecorder recorder = new NeuroDataRecorder();
    private final float[] rotationOutput = new float[2];
    private final float[] silentOutput = new float[2];

    private int lastTargetId = -1;
    private int silentSettleTicks = 0;
    private boolean pendingAttack = false;
    private boolean modelWarningShown = false;

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null || mc.level == null) {
            this.solver.reset();
            this.lastTargetId = -1;
            this.pendingAttack = false;
            return;
        }

        NeuroModel model = NeuroModel.getActive();
        if (model == null) {
            this.showModelNotLoadedWarning();
            Vec3 diff = target.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
            double d = Math.max(Math.hypot(diff.x, diff.z), 0.05);
            float targetYaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0f;
            float targetPitch = (float) (-Math.toDegrees(Math.atan2(diff.y, d)));
            FreeLookUtil.active = true;
            Rotation rot = new Rotation(targetYaw, targetPitch);
            RotationProcess.update(rot, 180.0f, 180.0f, 180.0f, 180.0f, 1, 1, false);
            mc.player.yHeadRot = targetYaw;
            mc.player.yBodyRot = targetYaw;
            return;
        }

        AABB box = target.getBoundingBox();
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 diff = box.getCenter().subtract(eyePos);
        double d = Math.max(Math.hypot(diff.x, diff.z), 0.05);
        float targetYaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0f;
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(diff.y, d)));
        float yawHalfWidth = Math.max((float) Math.toDegrees(Math.atan2(box.getXsize() / 2.0, d)), 0.5f);
        float pitchHalfHeight = Math.max((float) Math.toDegrees(Math.atan2(box.getYsize() / 2.0, d)), 0.5f);
        double dist = distanceToBox(eyePos, box);

        float curYaw = FreeLookUtil.active ? FreeLookUtil.freeYaw : mc.player.getYRot();
        float curPitch = FreeLookUtil.active ? FreeLookUtil.freePitch : mc.player.getXRot();

        if (target.getId() != this.lastTargetId || !this.solver.isInitialized()) {
            this.solver.init(model, curYaw, curPitch, targetYaw, targetPitch);
            this.lastTargetId = target.getId();
        }

        float reachDist = REACH_SLACK * model.sampleErrorCurve(ThreadLocalRandom.current().nextFloat());
        float pitchSpeed = getPitchSpeedMultiplier();

        if (!this.solver.step(
                model,
                curYaw,
                curPitch,
                targetYaw,
                targetPitch,
                yawHalfWidth,
                pitchHalfHeight,
                dist,
                reachDist,
                FREEZE_CUT,
                TEMPERATURE,
                CANDIDATES,
                pitchSpeed,
                this.rotationOutput
        )) {
            return;
        }

        float newYaw = curYaw + this.rotationOutput[0];
        float newPitch = Mth.clamp(curPitch + this.rotationOutput[1], -90.0f, 90.0f);

        FreeLookUtil.active = true;
        Rotation rot = new Rotation(newYaw, newPitch);
        RotationProcess.update(rot, 180.0f, 180.0f, 180.0f, 180.0f, 1, 1, false);

        mc.player.yHeadRot = newYaw;
        mc.player.yBodyRot = newYaw;

        if (this.pendingAttack) {
            this.pendingAttack = false;
            this.solver.resetHitStreak();
        } else {
            this.solver.incrementHitStreak();
        }
    }

    public Rotation computeSilentRotation(Rotation currentRot, Rotation targetRot) {
        NeuroModel model = NeuroModel.getActive();
        if (model == null || mc.player == null) {
            return null;
        }
        float gcd = Math.max(3.0f, GCD.getGCDValue());
        if (Math.abs(Mth.wrapDegrees(targetRot.getYaw() - currentRot.getYaw())) <= gcd
                && Math.abs(targetRot.getPitch() - currentRot.getPitch()) <= gcd) {
            this.silentSolver.reset();
            this.silentSettleTicks = 0;
            return null;
        }
        if (++this.silentSettleTicks > 30) {
            this.silentSolver.reset();
            return null;
        }
        if (!this.silentSolver.isInitialized()) {
            this.silentSolver.init(model, currentRot.getYaw(), currentRot.getPitch(), targetRot.getYaw(), targetRot.getPitch());
        }
        if (!this.silentSolver.step(
                model,
                currentRot.getYaw(),
                currentRot.getPitch(),
                targetRot.getYaw(),
                targetRot.getPitch(),
                SILENT_FOV_YAW,
                SILENT_FOV_PITCH,
                SILENT_DIST,
                0.0f,
                FREEZE_CUT,
                TEMPERATURE,
                CANDIDATES,
                DEFAULT_PITCH_SPEED,
                this.silentOutput
        )) {
            return null;
        }
        this.silentSolver.incrementHitStreak();
        return new Rotation(
                currentRot.getYaw() + this.silentOutput[0],
                Mth.clamp(currentRot.getPitch() + this.silentOutput[1], -90.0f, 90.0f)
        );
    }

    private float getPitchSpeedMultiplier() {
        if (mc.player != null && (mc.player.isUnderWater() || mc.player.isInWater()) && ServerUtil.isFunTime()) {
            return WATER_PITCH_SPEED;
        }
        return DEFAULT_PITCH_SPEED;
    }

    @Override
    public void onAttack() {
        this.pendingAttack = true;
    }

    public void reset() {
        this.solver.reset();
        this.silentSolver.reset();
        this.lastTargetId = -1;
        this.silentSettleTicks = 0;
        this.pendingAttack = false;
        this.modelWarningShown = false;
    }

    private void showModelNotLoadedWarning() {
        if (this.modelWarningShown) {
            return;
        }
        this.modelWarningShown = true;
        ChatUtils.addChatMessage("§cМодель " + NeuroModel.getActiveName() + " не загрузилась — обучи через .neuro train или выбери другую: .neuro list§r");
    }

    public static double distanceToBox(Vec3 eyePos, AABB box) {
        double dx = Math.max(Math.max(box.minX - eyePos.x, 0.0), eyePos.x - box.maxX);
        double dy = Math.max(Math.max(box.minY - eyePos.y, 0.0), eyePos.y - box.maxY);
        double dz = Math.max(Math.max(box.minZ - eyePos.z, 0.0), eyePos.z - box.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
