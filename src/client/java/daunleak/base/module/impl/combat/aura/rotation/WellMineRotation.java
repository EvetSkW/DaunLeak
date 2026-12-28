package daunleak.base.module.impl.combat.aura.rotation;

import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationAura;
import daunleak.base.utils.aura.AntiCheatEvasion;
import daunleak.base.utils.aura.BestPoint;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.security.SecureRandom;

public class WellMineRotation implements RotationAura {
    private final SecureRandom secureRandom = new SecureRandom();
    private int targetId = Integer.MIN_VALUE;
    private int tickCounter = 0;
    private long lastAttackTime = 0L;
    private float currentSpeed = 0.0F;
    private float lastYawDelta = 0.0F;
    private float lastPitchDelta = 0.0F;
    private float dynamicSpeed = 0.0F;
    private boolean accelerating = true;
    private long lastDeltaResetTime = 0L;
    private long nextDeltaReset = 7000L;
    private boolean isAimingAway = false;
    private int aimAwayTick = 0;
    private int aimAwayDuration = 0;
    private float aimAwayYawOffset = 0.0F;
    private float aimAwayPitchOffset = 0.0F;
    private float aimAwayCurrentYaw = 0.0F;
    private float aimAwayCurrentPitch = 0.0F;
    private int aimAwayCooldown = 0;
    private int hitsBeforeMiss = 0;
    private int currentHitCount = 0;
    private boolean shouldMiss = false;
    private float missYawOffset = 0.0F;
    private float missPitchOffset = 0.0F;
    private float jitterYaw = 0.0F;
    private float jitterPitch = 0.0F;
    private float noiseYaw = 0.0F;
    private float noisePitch = 0.0F;
    private int noisePattern = 0;
    private long noisePatternSwitch = 0L;

    public WellMineRotation() {
        this.randomizeTimings();
    }

    private void randomizeTimings() {
        this.nextDeltaReset = 4000 + this.secureRandom.nextInt(6000);
        this.hitsBeforeMiss = 2 + this.secureRandom.nextInt(5);
        this.aimAwayCooldown = 10 + this.secureRandom.nextInt(30);
    }

    private float randomLerp(float min, float max) {
        return MathHelper.lerp(this.secureRandom.nextFloat(), min, max);
    }

    public void reset() {
        this.targetId = Integer.MIN_VALUE;
        this.tickCounter = 0;
        this.lastAttackTime = 0L;
        this.currentSpeed = 0.0F;
        this.lastYawDelta = 0.0F;
        this.lastPitchDelta = 0.0F;
        this.dynamicSpeed = 0.0F;
        this.accelerating = true;
        this.lastDeltaResetTime = System.currentTimeMillis();
        this.isAimingAway = false;
        this.aimAwayTick = 0;
        this.aimAwayDuration = 0;
        this.aimAwayYawOffset = 0.0F;
        this.aimAwayPitchOffset = 0.0F;
        this.aimAwayCurrentYaw = 0.0F;
        this.aimAwayCurrentPitch = 0.0F;
        this.aimAwayCooldown = 10 + this.secureRandom.nextInt(30);
        this.currentHitCount = 0;
        this.shouldMiss = false;
        this.missYawOffset = 0.0F;
        this.missPitchOffset = 0.0F;
        this.jitterYaw = 0.0F;
        this.jitterPitch = 0.0F;
        this.noiseYaw = 0.0F;
        this.noisePitch = 0.0F;
        this.noisePattern = 0;
        this.noisePatternSwitch = 0L;
        this.randomizeTimings();
        AntiCheatEvasion.INSTANCE.reset();
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null) {
            reset();
            return;
        }

        FreeLookUtil.active = true;

        if (!AntiCheatEvasion.INSTANCE.handleTransitions()) {
            this.tickCounter++;
            long now = System.currentTimeMillis();
            if (target.getId() != this.targetId) {
                this.targetId = target.getId();
                this.reset();
            }

            long timeSinceAttack = now - this.lastAttackTime;
            if (now - this.lastDeltaResetTime >= this.nextDeltaReset) {
                this.lastYawDelta = 0.0F;
                this.lastPitchDelta = 0.0F;
                this.dynamicSpeed = 0.0F;
                this.accelerating = true;
                this.lastDeltaResetTime = now;
                this.randomizeTimings();
            }

            Vec3d aimPoint = this.getMatrixStyleAimPoint(target);
            Vec3d eyePos = mc.player.getEyePos();
            Vec3d direction = aimPoint.subtract(eyePos);
            float targetYaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            float targetPitch = (float) MathHelper.clamp(
                    -Math.toDegrees(Math.atan2(direction.y, Math.sqrt(Math.max(1.0E-4, direction.x * direction.x + direction.z * direction.z)))), -90.0, 90.0
            );
            float baseYaw = mc.player.getYaw();
            float basePitch = mc.player.getPitch();
            if (!this.isAimingAway && this.aimAwayCooldown <= 0 && this.secureRandom.nextFloat() < 0.04F) {
                this.isAimingAway = true;
                this.aimAwayTick = 0;
                this.aimAwayDuration = 5 + this.secureRandom.nextInt(15);
                this.aimAwayYawOffset = (this.secureRandom.nextFloat() - 0.5F) * 25.0F;
                this.aimAwayPitchOffset = (this.secureRandom.nextFloat() - 0.5F) * 10.0F;
                this.aimAwayCurrentYaw = 0.0F;
                this.aimAwayCurrentPitch = 0.0F;
            }

            if (this.isAimingAway) {
                this.aimAwayTick++;
                float progress = (float) this.aimAwayTick / this.aimAwayDuration;
                float smoothProgress = (float) Math.sin(progress * Math.PI);
                this.aimAwayCurrentYaw = this.aimAwayYawOffset * smoothProgress;
                this.aimAwayCurrentPitch = this.aimAwayPitchOffset * smoothProgress;
                if (this.aimAwayTick >= this.aimAwayDuration) {
                    this.isAimingAway = false;
                    this.aimAwayCooldown = 20 + this.secureRandom.nextInt(50);
                    this.aimAwayCurrentYaw = 0.0F;
                    this.aimAwayCurrentPitch = 0.0F;
                }
            } else {
                this.aimAwayCooldown--;
            }

            targetYaw += this.aimAwayCurrentYaw;
            targetPitch += this.aimAwayCurrentPitch;
            if (this.shouldMiss) {
                targetYaw += this.missYawOffset;
                targetPitch += this.missPitchOffset;
            }

            boolean isAttacking = timeSinceAttack < 3000L;
            if (isAttacking) {
                this.jitterYaw = 0.0F;
                this.jitterPitch = 0.0F;
            } else {
                this.jitterYaw = (float) (3.0 * Math.sin(now / 85.0));
                this.jitterPitch = (float) (2.0 * Math.cos(now / 85.0));
            }

            targetYaw += this.jitterYaw;
            targetPitch += this.jitterPitch;
            this.updateNoise(now);
            targetYaw += this.noiseYaw;
            targetPitch += this.noisePitch;
            float yawDiff = MathHelper.wrapDegrees(targetYaw - baseYaw);
            float pitchDiff = targetPitch - basePitch;
            float rotationDifference = (float) Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);
            float speed;
            if (timeSinceAttack < 250L) {
                speed = 0.1F;
            } else if (timeSinceAttack < 350L) {
                speed = 0.15F;
            } else if (timeSinceAttack < 500L) {
                speed = 0.25F;
            } else {
                speed = 0.7F;
            }

            boolean canAttackFlag = timeSinceAttack > 500L;
            float maxYaw = Math.abs(yawDiff / Math.max(rotationDifference, 0.01F)) * (canAttackFlag ? 360 : 100);
            float maxPitch = Math.abs(pitchDiff / Math.max(rotationDifference, 0.01F)) * 180.0F;
            float moveYaw = MathHelper.clamp(yawDiff, -maxYaw, maxYaw);
            float movePitch = MathHelper.clamp(pitchDiff, -maxPitch, maxPitch);
            float lerpSpeed = this.randomLerp(speed * 0.8F, speed * 1.2F);
            float newYaw = MathHelper.lerp(lerpSpeed, baseYaw, baseYaw + moveYaw);
            float newPitch = MathHelper.lerp(lerpSpeed * 0.5F, basePitch, MathHelper.clamp(basePitch + movePitch, -89.0F, 89.0F));
            float yawStep = MathHelper.wrapDegrees(newYaw - baseYaw);
            float pitchStep = newPitch - basePitch;

            yawStep = GCD.applyGCDYaw(baseYaw + yawStep, baseYaw) - baseYaw;
            pitchStep = GCD.applyGCDPitch(basePitch + pitchStep, basePitch) - basePitch;

            this.lastYawDelta = yawStep;
            this.lastPitchDelta = pitchStep;
            boolean aimed = RayTraceUtils.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), 6.0, target);
            if (aimed) {
                this.currentHitCount++;
                this.lastAttackTime = now;
                if (this.currentHitCount >= this.hitsBeforeMiss) {
                    this.shouldMiss = true;
                    this.missYawOffset = (this.secureRandom.nextBoolean() ? 1 : -1) * (3.0F + this.secureRandom.nextFloat() * 8.0F);
                    this.missPitchOffset = (this.secureRandom.nextFloat() - 0.5F) * 5.0F;
                    this.currentHitCount = 0;
                    this.hitsBeforeMiss = 2 + this.secureRandom.nextInt(6);
                }
            } else if (this.shouldMiss) {
                this.shouldMiss = false;
                this.missYawOffset = 0.0F;
                this.missPitchOffset = 0.0F;
            }

            Rotation newRotation = new Rotation(baseYaw + yawStep, MathHelper.clamp(basePitch + pitchStep, -89.0F, 89.0F));
            float[] out = AntiCheatEvasion.INSTANCE.process(newRotation.getYaw(), newRotation.getPitch(), target, "wellmine");
            RotationProcess.update(new Rotation(out[0], out[1]), 360.0F, 360.0F, 360.0F, 360.0F, 1, 15, false);
        }
    }

    private Vec3d getMatrixStyleAimPoint(LivingEntity target) {
        double dist = mc.player.distanceTo(target) + 2.5;
        Vec3d point = BestPoint.getMultipoint(target, Math.max(6.0, dist));
        if (point == null) {
            point = target.getBoundingBox().getCenter();
        }

        float offsetX = (this.secureRandom.nextFloat() - 0.5F) * 1.2F;
        float offsetY = (this.secureRandom.nextFloat() - 0.5F) * 0.8F;
        float offsetZ = (this.secureRandom.nextFloat() - 0.5F) * 1.2F;
        return point.add(offsetX, offsetY, offsetZ);
    }

    private void updateNoise(long now) {
        if (now - this.noisePatternSwitch > 400 + this.secureRandom.nextInt(1200)) {
            this.noisePattern = this.secureRandom.nextInt(8);
            this.noisePatternSwitch = now;
        }

        switch (this.noisePattern) {
            case 0:
                this.noiseYaw = (float) Math.sin(this.tickCounter * 0.05) * 1.2F;
                this.noisePitch = (float) Math.cos(this.tickCounter * 0.07) * 0.6F;
                break;
            case 1:
                this.noiseYaw = this.noiseYaw + (this.secureRandom.nextFloat() - 0.5F) * 0.3F;
                this.noisePitch = this.noisePitch + (this.secureRandom.nextFloat() - 0.5F) * 0.15F;
                this.noiseYaw = MathHelper.clamp(this.noiseYaw, -2.0F, 2.0F);
                this.noisePitch = MathHelper.clamp(this.noisePitch, -1.0F, 1.0F);
                break;
            case 2:
                if (this.tickCounter % (this.secureRandom.nextInt(5) + 1) == 0) {
                    this.noiseYaw = (this.secureRandom.nextFloat() - 0.5F) * 3.0F;
                    this.noisePitch = (this.secureRandom.nextFloat() - 0.5F) * 1.5F;
                }

                this.noiseYaw *= 0.8F;
                this.noisePitch *= 0.8F;
                break;
            case 3:
                this.noiseYaw *= 0.9F;
                this.noisePitch *= 0.9F;
                if (Math.abs(this.noiseYaw) < 0.1F) {
                    this.noiseYaw = (this.secureRandom.nextFloat() - 0.5F) * 2.0F;
                }

                if (Math.abs(this.noisePitch) < 0.05F) {
                    this.noisePitch = (this.secureRandom.nextFloat() - 0.5F) * 1.0F;
                }
                break;
            case 4:
                this.noiseYaw = (float) (Math.sin(this.tickCounter * 0.03) * Math.cos(this.tickCounter * 0.07)) * 1.5F;
                this.noisePitch = (float) (Math.sin(this.tickCounter * 0.05) * 0.8F);
                break;
            case 5:
                this.noiseYaw = (float) Math.round(Math.sin(this.tickCounter * 0.1) * 2.0) * 0.5F;
                this.noisePitch = (float) Math.round(Math.cos(this.tickCounter * 0.08) * 1.0) * 0.4F;
                break;
            case 6:
                this.noiseYaw = (float) (this.noiseYaw + this.secureRandom.nextGaussian() * 0.2);
                this.noisePitch = (float) (this.noisePitch + this.secureRandom.nextGaussian() * 0.1);
                this.noiseYaw *= 0.95F;
                this.noisePitch *= 0.95F;
                break;
            case 7:
                if (this.secureRandom.nextFloat() < 0.1F) {
                    this.noiseYaw = (this.secureRandom.nextFloat() - 0.5F) * 4.0F;
                    this.noisePitch = (this.secureRandom.nextFloat() - 0.5F) * 2.0F;
                }

                this.noiseYaw *= 0.85F;
                this.noisePitch *= 0.85F;
        }
    }
}
