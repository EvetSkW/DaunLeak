package daunleak.base.utils.aura;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.PerlinNoise;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;

public class AntiCheatEvasion implements IMinecraft {
    public static final AntiCheatEvasion INSTANCE = new AntiCheatEvasion();
    private EvasionMode mode = EvasionMode.DISABLED;
    private boolean isReturningToOriginal = false;
    private boolean isSmoothStarting = false;
    private float transStartYaw = 0.0F;
    private float transStartPitch = 0.0F;
    private float transTargetYaw = 0.0F;
    private float transTargetPitch = 0.0F;
    private float originalPlayerYaw = 0.0F;
    private float originalPlayerPitch = 0.0F;
    private long transitionStartTime = 0L;
    private long transitionNoiseSeed = 0L;
    private static final long TRANSITION_DURATION = 1200L;
    private boolean testEvasionActive = false;
    private int testEvasionPhase = 0;
    private long testEvasionStart = 0L;
    private long testEvasionNextAt = 0L;
    private float testOffsetYaw = 0.0F;
    private float testOffsetPitch = 0.0F;
    private float testFromYaw = 0.0F;
    private float testFromPitch = 0.0F;
    private float testToYaw = 0.0F;
    private float testToPitch = 0.0F;
    private static final long TEST_HOLD_MS = 120L;
    private static final long TEST_RETURN_MS = 180L;
    private double noiseT = 0.0;
    private final PerlinNoise perlinNoise = new PerlinNoise();

    public void setMode(String modeName) {
        this.mode = switch (modeName) {
            case "Плавная" -> EvasionMode.SMOOTH;
            case "Испытательная" -> EvasionMode.TEST;
            default -> EvasionMode.DISABLED;
        };
    }

    public void setMode(boolean smoothEnabled, boolean testEnabled) {
        if (testEnabled) {
            this.mode = EvasionMode.TEST;
        } else if (smoothEnabled) {
            this.mode = EvasionMode.SMOOTH;
        } else {
            this.mode = EvasionMode.DISABLED;
        }
    }

    public EvasionMode getMode() {
        return this.mode;
    }

    public void startSmoothStart() {
        if (mc.player != null && this.mode != EvasionMode.DISABLED) {
            this.originalPlayerYaw = mc.player.getYaw();
            this.originalPlayerPitch = mc.player.getPitch();
            this.transStartYaw = this.originalPlayerYaw;
            this.transStartPitch = this.originalPlayerPitch;
            this.transTargetYaw = this.originalPlayerYaw;
            this.transTargetPitch = this.originalPlayerPitch;
            this.transitionStartTime = System.currentTimeMillis();
            this.transitionNoiseSeed = System.currentTimeMillis();
            this.isSmoothStarting = true;
            this.isReturningToOriginal = false;
        }
    }

    public void startSmoothReturn() {
        if (mc.player != null && this.mode != EvasionMode.DISABLED) {
            this.transStartYaw = mc.player.getYaw();
            this.transStartPitch = mc.player.getPitch();
            this.transTargetYaw = this.originalPlayerYaw + (float) ((Math.random() - 0.5) * 2.0);
            this.transTargetPitch = this.originalPlayerPitch + (float) ((Math.random() - 0.5) * 1.2);
            this.transTargetYaw = MathHelper.wrapDegrees(this.transTargetYaw);
            this.transTargetPitch = MathHelper.clamp(this.transTargetPitch, -90.0F, 90.0F);
            this.transitionStartTime = System.currentTimeMillis();
            this.transitionNoiseSeed = System.currentTimeMillis();
            this.isReturningToOriginal = true;
            this.isSmoothStarting = false;
        }
    }

    public void triggerTestEvasion(float currentYaw, float currentPitch) {
        if (!this.testEvasionActive) {
            this.testOffsetYaw = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 10.0F;
            this.testOffsetPitch = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 5.0F;
            this.testFromYaw = currentYaw;
            this.testFromPitch = currentPitch;
            this.testToYaw = currentYaw + this.testOffsetYaw;
            this.testToPitch = MathHelper.clamp(currentPitch + this.testOffsetPitch, -90.0F, 90.0F);
            this.testEvasionStart = System.currentTimeMillis();
            this.testEvasionPhase = 1;
            this.testEvasionActive = true;
        }
    }

    public boolean handleTransitions() {
        if (this.mode == EvasionMode.DISABLED) {
            return false;
        } else if (this.isSmoothStarting) {
            this.handleSmoothTransition(true);
            return true;
        } else if (this.isReturningToOriginal) {
            this.handleSmoothTransition(false);
            return true;
        } else {
            return false;
        }
    }

    public float[] process(float targetYaw, float targetPitch, LivingEntity target, String rotationType) {
        if (mc.player == null) {
            return new float[]{targetYaw, targetPitch};
        } else {
            float currentYaw = mc.player.getYaw();
            float currentPitch = mc.player.getPitch();
            long now = System.currentTimeMillis();
            if (this.isSmoothStarting) {
                this.transTargetYaw = targetYaw;
                this.transTargetPitch = targetPitch;
            }

            if (this.mode == EvasionMode.DISABLED) {
                return new float[]{targetYaw, targetPitch};
            } else {
                if (this.mode == EvasionMode.TEST) {
                    if (!this.testEvasionActive && now >= this.testEvasionNextAt) {
                        float angDist = (float) Math.hypot(MathHelper.wrapDegrees(targetYaw - currentYaw), targetPitch - currentPitch);
                        if (angDist < 12.0F) {
                            this.triggerTestEvasion(currentYaw, currentPitch);
                            this.scheduleNextTestEvasion();
                        }
                    }

                    if (this.testEvasionActive) {
                        float[] te = this.tickTestEvasion(targetYaw, targetPitch, currentYaw, currentPitch, now);
                        if (te != null) {
                            targetYaw = te[0];
                            targetPitch = te[1];
                        }
                    }
                }

                return this.addMicroNoise(targetYaw, targetPitch, rotationType);
            }
        }
    }

    public void reset() {
        this.isSmoothStarting = false;
        this.isReturningToOriginal = false;
        this.testEvasionActive = false;
        this.testEvasionPhase = 0;
        this.noiseT = 0.0;
        this.scheduleNextTestEvasion();
    }

    public boolean isTransitionActive() {
        return this.isSmoothStarting || this.isReturningToOriginal;
    }

    public boolean isTestEvasionActive() {
        return this.testEvasionActive;
    }

    private void handleSmoothTransition(boolean isStarting) {
        if (mc.player != null) {
            long now = System.currentTimeMillis();
            long elapsed = now - this.transitionStartTime;
            if (elapsed >= TRANSITION_DURATION) {
                if (!isStarting) {
                    RotationProcess.update(new Rotation(this.transTargetYaw, this.transTargetPitch), 180.0F, 180.0F, 0.0F, 0.0F, 0, 1, false);
                }

                this.isReturningToOriginal = false;
                this.isSmoothStarting = false;
            } else {
                double progress = elapsed / 1200.0;
                progress = progress < 0.5 ? 8.0 * progress * progress * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 4.0) / 2.0;
                float interpYaw = (float) (this.transStartYaw + MathHelper.wrapDegrees(this.transTargetYaw - this.transStartYaw) * progress);
                float interpPitch = (float) (this.transStartPitch + (this.transTargetPitch - this.transStartPitch) * progress);
                float noiseAmp = (float) (1.0 - progress * 0.7);
                float n1 = (float) perlinNoise.noise(this.transitionNoiseSeed * 6.0E-4 + elapsed * 0.0012);
                float n2 = (float) perlinNoise.noise(this.transitionNoiseSeed * 9.0E-4 + elapsed * 0.0018);
                interpYaw += n1 * 0.8F * noiseAmp;
                interpPitch += n2 * 0.6F * noiseAmp;
                interpYaw = MathHelper.wrapDegrees(interpYaw);
                interpPitch = MathHelper.clamp(interpPitch, -90.0F, 90.0F);
                float yawDiff = Math.abs(MathHelper.wrapDegrees(interpYaw - (isStarting ? this.originalPlayerYaw : this.transTargetYaw)));
                float pitchDiff = Math.abs(interpPitch - (isStarting ? this.originalPlayerPitch : this.transTargetPitch));
                float yawSpeed = Math.min(90.0F, yawDiff * 0.8F + 15.0F);
                float pitchSpeed = Math.min(90.0F, pitchDiff * 0.6F + 10.0F);
                RotationProcess.update(new Rotation(interpYaw, interpPitch), yawSpeed, pitchSpeed, yawSpeed, pitchSpeed, 0, 1, false);
            }
        }
    }

    private float[] tickTestEvasion(float targetYaw, float targetPitch, float currentYaw, float currentPitch, long now) {
        long elapsed = now - this.testEvasionStart;
        if (this.testEvasionPhase == 1) {
            if (elapsed < TEST_HOLD_MS) {
                float t = smoothStep((float) elapsed / (float) TEST_HOLD_MS);
                float y = MathHelper.lerp(t, this.testFromYaw, this.testToYaw);
                float p = MathHelper.lerp(t, this.testFromPitch, this.testToPitch);
                return new float[]{y, MathHelper.clamp(p, -90.0F, 90.0F)};
            }

            this.testEvasionPhase = 2;
            this.testEvasionStart = now;
            elapsed = 0L;
        }

        if (this.testEvasionPhase == 2) {
            if (elapsed < TEST_RETURN_MS) {
                float t = smoothStep((float) elapsed / (float) TEST_RETURN_MS);
                float y = MathHelper.lerp(t, this.testToYaw, targetYaw);
                float p = MathHelper.lerp(t, this.testToPitch, targetPitch);
                return new float[]{y, MathHelper.clamp(p, -90.0F, 90.0F)};
            }

            this.testEvasionActive = false;
            this.testEvasionPhase = 0;
        }

        return null;
    }

    private void scheduleNextTestEvasion() {
        this.testEvasionNextAt = System.currentTimeMillis() + 4000L + (long) (ThreadLocalRandom.current().nextDouble() * 5000.0);
    }

    private float[] addMicroNoise(float yaw, float pitch, String rotationType) {
        this.noiseT = this.noiseT + (0.08 + ThreadLocalRandom.current().nextDouble() * 0.04);
        String rotType = rotationType.toLowerCase();

        float scale = switch (rotType) {
            case "sloth", "neurollm" -> 0.35F;
            case "legit" -> 0.15F;
            case "wellmine" -> 0.25F;
            default -> 0.2F;
        };
        float ny = (float) perlinNoise.noise(this.noiseT * 1.3) * 0.18F + (float) perlinNoise.noise(this.noiseT * 2.7) * 0.09F;
        float np = (float) perlinNoise.noise(this.noiseT * 1.1 + 5.0) * 0.12F + (float) perlinNoise.noise(this.noiseT * 2.3 + 3.0) * 0.06F;
        return new float[]{yaw + ny * scale, MathHelper.clamp(pitch + np * scale * 0.6F, -90.0F, 90.0F)};
    }

    private static float smoothStep(float x) {
        x = MathHelper.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    public enum EvasionMode {
        DISABLED,
        SMOOTH,
        TEST
    }
}
