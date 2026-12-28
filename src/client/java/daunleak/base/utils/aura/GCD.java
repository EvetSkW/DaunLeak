package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.util.math.MathHelper;

public class GCD implements IMinecraft {

    public static float getSensitivity(float rot) {
        return getDeltaMouse(rot) * getGCDValue();
    }

    public static float getGCDValue() {
        return (float) (getGCD() * 0.15);
    }

    public static float getGCD() {
        if (mc.options == null || mc.options.getMouseSensitivity() == null) return 0.5F;
        float f1 = (float) (mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2);
        return f1 * f1 * f1 * 8.0F;
    }
    public static float getGCDNEW() {
        double f = 0.5 * 0.6000000238418579D + 0.20000000298023224D;
        return (float)(f * f * f * 8.0D);
    }
    public static float getDeltaMouse(float delta) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return delta;
        return Math.round(delta / gcd);
    }

    public static float applyGCD(float targetRotation, float currentRotation) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return targetRotation;
        float delta = targetRotation - currentRotation;
        float adjustedDelta = Math.round(delta / gcd) * gcd;
        return currentRotation + adjustedDelta;
    }

    public static float applyGCDYaw(float targetYaw, float currentYaw) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return targetYaw;
        float delta = MathHelper.wrapDegrees(targetYaw - currentYaw);
        float adjustedDelta = Math.round(delta / gcd) * gcd;
        return currentYaw + adjustedDelta;
    }

    public static float applyGCDPitch(float targetPitch, float currentPitch) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return targetPitch;
        float delta = targetPitch - currentPitch;
        float adjustedDelta = Math.round(delta / gcd) * gcd;
        return currentPitch + adjustedDelta;
    }

    public static float applySmoothedGCDYaw(float targetYaw, float currentYaw, float lastDeltaYaw, float smoothFactor) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return targetYaw;
        float rawDelta = MathHelper.wrapDegrees(targetYaw - currentYaw);
        float smoothedDelta = MathHelper.lerp(smoothFactor, lastDeltaYaw, rawDelta);
        float adjustedDelta = Math.round(smoothedDelta / gcd) * gcd;
        return currentYaw + adjustedDelta;
    }

    public static float applySmoothedGCDPitch(float targetPitch, float currentPitch, float lastDeltaPitch, float smoothFactor) {
        float gcd = getGCDValue();
        if (gcd <= 0.0001F) return targetPitch;
        float rawDelta = targetPitch - currentPitch;
        float smoothedDelta = MathHelper.lerp(smoothFactor, lastDeltaPitch, rawDelta);
        float adjustedDelta = Math.round(smoothedDelta / gcd) * gcd;
        return currentPitch + adjustedDelta;
    }
}

