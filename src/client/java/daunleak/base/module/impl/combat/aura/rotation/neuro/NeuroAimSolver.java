package daunleak.base.module.impl.combat.aura.rotation.neuro;

import daunleak.base.utils.aura.GCD;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;

@Getter
@Setter
@Environment(value = EnvType.CLIENT)
public final class NeuroAimSolver {
    private float[] hiddenState;
    private float hitStreak = 20.0f;
    private float idleTicks = 0.0f;
    private float prevTargetYaw;
    private float prevTargetPitch;
    private float errorYaw;
    private float errorPitch;
    private float prevErrorYaw;
    private float prevErrorPitch;
    private float deltaYaw;
    private float deltaPitch;
    private float prevDeltaYaw;
    private float prevDeltaPitch;
    private float yawHalfWidth = 5.0f;
    private float pitchHalfHeight = 15.0f;
    private double distance = 3.0;
    private boolean onTarget;

    public boolean isInitialized() {
        return this.hiddenState != null;
    }

    public void init(NeuroModel model, float curYaw, float curPitch, float targetYaw, float targetPitch) {
        this.hiddenState = model.newHiddenState();
        this.prevTargetYaw = targetYaw;
        this.prevTargetPitch = targetPitch;
        this.idleTicks = 0.0f;
        this.deltaYaw = 0.0f;
        this.deltaPitch = 0.0f;
        this.prevDeltaYaw = 0.0f;
        this.prevDeltaPitch = 0.0f;
        this.errorYaw = this.prevErrorYaw = MathHelper.wrapDegrees(targetYaw - curYaw);
        this.errorPitch = this.prevErrorPitch = targetPitch - curPitch;
    }

    public void reset() {
        this.hiddenState = null;
        this.idleTicks = 0.0f;
    }

    public void resetHitStreak() {
        this.hitStreak = 0.0f;
    }

    public void incrementHitStreak() {
        this.hitStreak = Math.min(this.hitStreak + 1.0f, 20.0f);
    }

    public boolean isOnTarget() {
        return this.onTarget;
    }

    public boolean step(
            NeuroModel model,
            float curYaw,
            float curPitch,
            float targetYaw,
            float targetPitch,
            float yawHalfWidth,
            float pitchHalfHeight,
            double dist,
            float reachDist,
            int freezeCut,
            float fovLimit,
            int candidateCount,
            float pitchSpeed,
            float[] outDeltas
    ) {
        if (model == null) {
            return false;
        }
        if (this.hiddenState == null) {
            this.init(model, curYaw, curPitch, targetYaw, targetPitch);
        }

        this.yawHalfWidth = yawHalfWidth;
        this.pitchHalfHeight = pitchHalfHeight;
        this.distance = dist;

        float gcd = GCD.getGCDValue();
        float targetDeltaYaw = MathHelper.wrapDegrees(targetYaw - this.prevTargetYaw);
        float targetDeltaPitch = targetPitch - this.prevTargetPitch;
        this.prevTargetYaw = targetYaw;
        this.prevTargetPitch = targetPitch;

        float fullYawDiff = MathHelper.wrapDegrees(targetYaw - curYaw);
        float fullPitchDiff = targetPitch - curPitch;

        float[] feats = this.buildFeatures(model, targetDeltaYaw, targetDeltaPitch);
        float[] out = model.forward(feats, this.hiddenState);

        float bestDeltaYaw = 0.0f;
        float bestDeltaPitch = 0.0f;

        boolean freeze = this.idleTicks >= (float) Math.min(freezeCut, model.getFreezeCut());
        if (freeze || ThreadLocalRandom.current().nextFloat() >= NeuroModel.sigmoid(out[0])) {
            float minCost = Float.MAX_VALUE;
            for (int i = candidateCount; i > 0; --i) {
                int mixIdx = 1 + 6 * model.sampleMixture(out, ThreadLocalRandom.current().nextFloat());
                float rho = NeuroModel.boundedTanh(out[mixIdx + 5]);
                float blend = (float) Math.sqrt(Math.max(0.0f, 1.0f - rho * rho));
                float zy = nextGaussian();
                float zp = rho * zy + blend * nextGaussian();

                float qYaw = quantize(pitchSpeed * model.computeStep(out[mixIdx + 1], out[mixIdx + 3], true, zy, fovLimit), gcd);
                float qPitch = quantize(pitchSpeed * model.computeStep(out[mixIdx + 2], out[mixIdx + 4], false, zp, fovLimit), gcd);

                float cost = Math.abs((float) Math.hypot(
                        MathHelper.wrapDegrees(fullYawDiff - qYaw) / this.yawHalfWidth,
                        (fullPitchDiff - qPitch) / this.pitchHalfHeight
                ) - reachDist);

                if (cost < minCost) {
                    minCost = cost;
                    bestDeltaYaw = qYaw;
                    bestDeltaPitch = qPitch;
                }
            }
        }

        if (freeze && bestDeltaYaw == 0.0f && bestDeltaPitch == 0.0f) {
            if (Math.abs(fullYawDiff) >= Math.abs(fullPitchDiff)) {
                bestDeltaYaw = Math.copySign(gcd, fullYawDiff);
            } else {
                bestDeltaPitch = Math.copySign(gcd, fullPitchDiff);
            }
        }

        this.idleTicks = (bestDeltaYaw == 0.0f && bestDeltaPitch == 0.0f) ? (this.idleTicks + 1.0f) : 0.0f;
        float clampedPitch = MathHelper.clamp(curPitch + bestDeltaPitch, -90.0f, 90.0f);
        bestDeltaPitch = clampedPitch - curPitch;

        this.prevDeltaYaw = this.deltaYaw;
        this.prevDeltaPitch = this.deltaPitch;
        this.deltaYaw = bestDeltaYaw;
        this.deltaPitch = bestDeltaPitch;

        this.prevErrorYaw = this.errorYaw;
        this.prevErrorPitch = this.errorPitch;
        this.errorYaw = MathHelper.wrapDegrees(targetYaw - (curYaw + bestDeltaYaw));
        this.errorPitch = targetPitch - clampedPitch;
        this.onTarget = Math.abs(this.errorYaw) <= this.yawHalfWidth && Math.abs(this.errorPitch) <= this.pitchHalfHeight;

        outDeltas[0] = bestDeltaYaw;
        outDeltas[1] = bestDeltaPitch;
        return true;
    }

    private float[] buildFeatures(NeuroModel model, float targetDeltaYaw, float targetDeltaPitch) {
        return new float[]{
                asinhNorm(this.errorYaw),
                asinhNorm(this.errorPitch),
                asinhNorm(MathHelper.wrapDegrees(this.errorYaw - this.prevErrorYaw)),
                asinhNorm(this.errorPitch - this.prevErrorPitch),
                asinhNorm(targetDeltaYaw),
                asinhNorm(targetDeltaPitch),
                asinhNorm(this.deltaYaw),
                asinhNorm(this.deltaPitch),
                asinhNorm(this.prevDeltaYaw),
                asinhNorm(this.prevDeltaPitch),
                asinhNorm(this.errorYaw / this.yawHalfWidth),
                asinhNorm(this.errorPitch / this.pitchHalfHeight),
                (float) Math.log(Math.max(this.distance, 0.05) + 0.5) / 2.0f,
                (float) Math.log(this.yawHalfWidth) / 3.0f,
                this.onTarget ? 1.0f : 0.0f,
                this.hitStreak / 20.0f,
                this.idleTicks / (float) model.getFreezeCut()
        };
    }

    private static float asinhNorm(float f) {
        return (float) (Math.log((double) f + Math.sqrt((double) (f * f) + 1.0)) / 3.0);
    }

    private static float nextGaussian() {
        return (float) ThreadLocalRandom.current().nextGaussian();
    }

    private static float quantize(float val, float step) {
        return (float) Math.round(val / step) * step;
    }
}
