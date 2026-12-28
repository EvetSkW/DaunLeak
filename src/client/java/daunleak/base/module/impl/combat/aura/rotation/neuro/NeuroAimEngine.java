package daunleak.base.module.impl.combat.aura.rotation.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

@Environment(value = EnvType.CLIENT)
public final class NeuroAimEngine {
    private static final float SLACK = 0.45f;
    private static final int CANDIDATES = 4;
    private static final int FREEZE_CUT = 12;
    private static final float SPEED = 1.0f;

    private final NeuroAimSolver solver = new NeuroAimSolver();
    private final float[] outDeltas = new float[2];
    private int lastTargetId = -1;
    private boolean pendingAttack = false;

    public boolean isModelLoaded() {
        return NeuroModel.getActive() != null;
    }

    public void onAttack() {
        this.pendingAttack = true;
    }

    public void reset() {
        this.solver.reset();
        this.lastTargetId = -1;
        this.pendingAttack = false;
    }

    public boolean solve(ClientPlayerEntity player, ClientWorld world, LivingEntity target, float fovLimit, float[] result) {
        NeuroModel model = NeuroModel.getActive();
        if (model == null || player == null || world == null || target == null) {
            return false;
        }

        Box box = target.getBoundingBox();
        Vec3d eyePos = player.getEyePos();
        Vec3d diff = box.getCenter().subtract(eyePos);
        double d = Math.max(Math.hypot(diff.x, diff.z), 0.05);
        float targetYaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0f;
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(diff.y, d)));
        float yawHalfWidth = Math.max((float) Math.toDegrees(Math.atan2(box.getLengthX() / 2.0, d)), 0.5f);
        float pitchHalfHeight = Math.max((float) Math.toDegrees(Math.atan2(box.getLengthY() / 2.0, d)), 0.5f);

        if (target.getId() != this.lastTargetId || !this.solver.isInitialized()) {
            this.solver.init(model, player.getYaw(), player.getPitch(), targetYaw, targetPitch);
            this.lastTargetId = target.getId();
        }

        float reachDist = SLACK * model.sampleErrorCurve(ThreadLocalRandom.current().nextFloat());

        if (!this.solver.step(
                model,
                player.getYaw(),
                player.getPitch(),
                targetYaw,
                targetPitch,
                yawHalfWidth,
                pitchHalfHeight,
                NeuroRotation.distanceToBox(eyePos, box),
                reachDist,
                FREEZE_CUT,
                fovLimit,
                CANDIDATES,
                SPEED,
                this.outDeltas
        )) {
            return false;
        }

        if (this.pendingAttack) {
            this.pendingAttack = false;
            this.solver.resetHitStreak();
        } else {
            this.solver.incrementHitStreak();
        }

        result[0] = this.outDeltas[0];
        result[1] = this.outDeltas[1];
        return true;
    }
}
