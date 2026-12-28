package daunleak.base.utils.aura;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.math.PerlinNoise;
import lombok.experimental.UtilityClass;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.util.Mth.clamp;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

@UtilityClass
public class AuraUtility implements IMinecraft {

    public static Vec3 getNearestPoint(LivingEntity entity) {
        Vec3 pos = mc.player.getEyePosition();
        return new Vec3(Mth.clamp((double)pos.x, (double)entity.getBoundingBox().minX, (double)entity.getBoundingBox().maxX), Mth.clamp((double)pos.y, (double)entity.getBoundingBox().minY, (double)entity.getBoundingBox().maxY), Mth.clamp((double)pos.z, (double)entity.getBoundingBox().minZ, (double)entity.getBoundingBox().maxZ));
    }

    public double[] calculateDirection(double distance) {
        float[] movement = getMovementFromKeys();
        return calculateDirection(
                movement[0],
                movement[1],
                distance
        );
    }
    public boolean nullCheck() {
        return mc.player == null || mc.level == null;
    }
    public boolean isPlayerInWeb() {
        AABB playerBox = mc.player.getBoundingBox();
        BlockPos playerPosition = mc.player.blockPosition();

        return getNearbyBlockPositions(playerPosition).stream()
                .anyMatch(pos -> isBlockCobweb(playerBox, pos));
    }
    private boolean isBlockCobweb(AABB playerBox, BlockPos pos) {
        if (!mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
            return false;
        }

        AABB blockBox = new AABB(pos);
        return playerBox.intersects(blockBox);
    }
    private List<BlockPos> getNearbyBlockPositions(BlockPos center) {
        List<BlockPos> positions = new ArrayList<>();
        for (int x = center.getX() - 2; x <= center.getX() + 2; x++) {
            for (int y = center.getY() - 1; y <= center.getY() + 4; y++) {
                for (int z = center.getZ() - 2; z <= center.getZ() + 2; z++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        return positions;
    }

    public double[] calculateDirection(float forward, float sideways, double distance) {
        float yaw = mc.player.getYRot();
        if (forward != 0.0f) {
            if (sideways > 0.0f) {
                yaw += (forward > 0.0f) ? -45 : 45;
            } else if (sideways < 0.0f) {
                yaw += (forward > 0.0f) ? 45 : -45;
            }
            sideways = 0.0f;
            forward = (forward > 0.0f) ? 1.0f : -1.0f;
        }

        double sinYaw = Math.sin(Math.toRadians(yaw + 90.0f));
        double cosYaw = Math.cos(Math.toRadians(yaw + 90.0f));
        double xMovement = forward * distance * cosYaw + sideways * distance * sinYaw;
        double zMovement = forward * distance * sinYaw - sideways * distance * cosYaw;

        return new double[]{xMovement, zMovement};
    }
    public float[] getMovementFromKeys() {
        float forward = 0;
        float strafe = 0;

        Window handle = mc.getWindow();

        if (InputConstants.isKeyDown(mc.options.keyUp.getDefaultKey().getValue())) {
            forward += 1.0F;
        }
        if (InputConstants.isKeyDown(mc.options.keyDown.getDefaultKey().getValue())) {
            forward -= 1.0F;
        }
        if (InputConstants.isKeyDown(mc.options.keyLeft.getDefaultKey().getValue())) {
            strafe += 1.0F;
        }
        if (InputConstants.isKeyDown(mc.options.keyRight.getDefaultKey().getValue())) {
            strafe -= 1.0F;
        }

        return new float[]{forward, strafe};
    }

    public static float calculateCorrectYawOffset(float yaw) {

        double xDiff = mc.player.getX() - mc.player.xo;
        double zDiff = mc.player.getZ() - mc.player.zo;
        float distSquared = (float) (xDiff * xDiff + zDiff * zDiff);
        float renderYawOffset = mc.player.yBodyRotO;
        float offset = renderYawOffset;
        float yawOffsetDiff;

        if (distSquared > 0.0025000002f) {
            offset = (float) Mth.atan2(zDiff, xDiff) * 180.0f / (float) Math.PI - 90.0f;
        }
        if (mc.player != null && mc.player.isSwinging()) {
             offset = yaw;
        }
         yawOffsetDiff = Mth.wrapDegrees(yaw - (renderYawOffset + Mth.wrapDegrees(offset - renderYawOffset) * 0.3f));
        yawOffsetDiff = Mth.clamp(yawOffsetDiff, -15.0f, 15.0f);
        renderYawOffset = yaw - yawOffsetDiff;
        if (yawOffsetDiff * yawOffsetDiff > 2500.0f) {
            renderYawOffset += yawOffsetDiff * 0.2f;
        }

        return renderYawOffset;
    }

    public static boolean collideWith(LivingEntity entity, float grow) {
        AABB box = mc.player.getBoundingBox();
        AABB targetbox = entity.getBoundingBox().inflate((double)grow, 0.0, (double)grow);
        return box.maxX > targetbox.minX && box.maxY > targetbox.minY && box.maxZ > targetbox.minZ && box.minX < targetbox.maxX && box.minY < targetbox.maxY && box.minZ < targetbox.maxZ;
    }public static float getAngleDiff(float targetYaw, float currentYaw) {

        float diff = targetYaw - currentYaw;

        while (diff <= -180.0F) diff += 360.0F;
        while (diff > 180.0F) diff -= 360.0F;

        return Math.abs(diff);
    }
    public BlockHitResult raycast(Vec3 start, Vec3 end, ClipContext.Block shapeType, Entity entity) {
        return mc.level.clip(new ClipContext(start, end, shapeType, ClipContext.Fluid.NONE, entity));
    }
    public static Rotation getOffset(Rotation deltaToTarget, float progress) {
        float curveStrength = 3.0f;
        float smoothness = 1.0f - (float) Math.cos(progress * Math.PI);

        float yawSign = Math.signum(deltaToTarget.getYaw());
        float pitchSign = Math.signum(deltaToTarget.getPitch());

        float offsetYaw = 0f;
        float offsetPitch = 0f;

        boolean verticalAiming = Math.abs(deltaToTarget.getYaw()) < 1.5f && Math.abs(deltaToTarget.getYaw()) > 10f;

        if (verticalAiming) {
            offsetYaw = pitchSign * curveStrength * (1f - progress);
            offsetPitch = 0f;
        } else {

            if (pitchSign > 0 && yawSign >= 0) {
                offsetYaw = -curveStrength * (1f - progress);
                offsetPitch = -curveStrength * smoothness;
            } else if (pitchSign > 0 && yawSign < 0) {
                offsetYaw = curveStrength * (1f - progress);
                offsetPitch = -curveStrength * smoothness;
            } else if (pitchSign < 0 && yawSign >= 0) {
                offsetYaw = -curveStrength * (1f - progress);
                offsetPitch = curveStrength * smoothness;
            } else if (pitchSign < 0 && yawSign < 0) {
                offsetYaw = curveStrength * (1f - progress);
                offsetPitch = curveStrength * smoothness;
            }
        }

        return new Rotation(offsetYaw, offsetPitch);
    }
    public static double getStrictDistance(Entity entity) {
        return getClosestVec(entity).length();
    }
    public Rotation cameraAngle() {return new Rotation(mc.player.getYRot(), mc.player.getXRot());}
    public static float interpolate(double oldValue, double newValue, double interpolationValue) {
        return (float)(oldValue + (newValue - oldValue) * interpolationValue);
    }
    public static boolean validDistance(Entity entity, float distance, boolean smart) {
        return getStrictDistance(entity) < distance;

    }
    public static Vec3 getClosestVec(Entity entity) {
        Vec3 eyePosVec = mc.player.getEyePosition();
        if (entity instanceof LivingEntity living) {
            daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
            daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
            if (aura != null && aura.isEnabled() && aura.attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled()) {
                daunleak.base.module.impl.combat.Backtrack.Position pos = backtrack.getBestPosition(living);
                if (pos != null) {
                    return getClosestVec(eyePosVec, pos.box).subtract(eyePosVec);
                }
            }
        }
        return getClosestVec(eyePosVec, entity).subtract(eyePosVec);
    }

    public static Vec3 getClosestVec(Vec3 vec, AABB AABB) {
        return new Vec3(
                MathUtil.clamp(vec.x, AABB.minX, AABB.maxX),
                MathUtil.clamp(vec.y, AABB.minY, AABB.maxY),
                MathUtil.clamp(vec.z, AABB.minZ, AABB.maxZ)
        );
    }

    public static Vec3 getVector5(LivingEntity target) {
        if (target == null || mc.player == null) return Vec3.ZERO;

        double wHalf = target.getBbWidth() / 2.0;

        double minTorsoHeight = target.getBbHeight() * 0.5;
        double torsoHeight = target.getBbHeight() * 0.65;
        double yExpand = clamp(torsoHeight, minTorsoHeight, target.getBbHeight());

        double xExpand = clamp(mc.player.getX() - target.getX(), -wHalf, wHalf);
        double zExpand = clamp(mc.player.getZ() - target.getZ(), -wHalf, wHalf);

        return new Vec3(
                target.getX() - mc.player.getX() + xExpand,
                target.getY() - mc.player.getEyeY() + yExpand,
                target.getZ() - mc.player.getZ() + zExpand
        );
    }

    public static Vec3 getClosestVec(Vec3 vec, Entity entity) {
        return getClosestVec(vec, entity.getBoundingBox());
    }

    public static Vec3 getVector4(LivingEntity target) {
        if (target == null || mc.player == null) return Vec3.ZERO;

        double wHalf = target.getBbWidth() / 2.0;

        double minTorsoHeight = target.getBbHeight() * 0.5;
        double torsoHeight = target.getBbHeight() * 0.65;
        double yExpand = clamp(torsoHeight, minTorsoHeight, target.getBbHeight());

        double xExpand = clamp(mc.player.getX() - target.getX(), -wHalf, wHalf);
        double zExpand = clamp(mc.player.getZ() - target.getZ(), -wHalf, wHalf);

        return new Vec3(
                target.getX() - mc.player.getX() + xExpand,
                target.getY() - mc.player.getEyeY() + yExpand,
                target.getZ() - mc.player.getZ() + zExpand
        );
    }
    private static LivingEntity v7LastTarget = null;
    private static int v7LastHurtTime = 0;
    private static int v7CurrentPoint = 0;
    private static Vec3 v7SmoothVec = null;
    private static final PerlinNoise v7Noise = new PerlinNoise();
    public static boolean v7PointLocked = false;

    public static void switchMultipoint7() {
        if (v7PointLocked) return;
        if (v7LastTarget != null) {
            switchMultipoint7(v7LastTarget);
        } else {
            v7CurrentPoint = (v7CurrentPoint + 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(19)) % 20;
        }
    }

    public static void switchMultipoint7(LivingEntity target) {
        if (v7PointLocked) return;
        if (target == null || mc.player == null) return;
        v7CurrentPoint = findSmartMultipoint20(target, v7CurrentPoint);
    }

    public static void forceSwitchMultipoint7(LivingEntity target) {
        if (target == null || mc.player == null) return;
        v7CurrentPoint = findSmartMultipoint20(target, v7CurrentPoint);
    }

    public static int findSmartMultipoint20(LivingEntity target, int excludePoint) {
        if (target == null || mc.player == null) return 0;

        Vec3 eyePos = mc.player.getEyePosition();
        float playerYaw = mc.player.getYRot();
        float playerPitch = mc.player.getXRot();

        class PointCandidate {
            final int index;
            final double score;
            PointCandidate(int index, double score) {
                this.index = index;
                this.score = score;
            }
        }

        List<PointCandidate> scoredPoints = new ArrayList<>();

        for (int i = 0; i < 20; i++) {
            if (i == excludePoint) continue;

            Vec3 pointWorld = getMultipoint20World(target, i);
            boolean visible = RayTraceUtils.isPointVisible(eyePos, pointWorld);

            Vec3 diff = pointWorld.subtract(eyePos);
            double dist = diff.length();
            double horizontalDist = Math.hypot(diff.x, diff.z);

            float targetYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
            float targetPitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(diff.y, horizontalDist)), -90F, 90F);

            float yawDelta = Math.abs(Mth.wrapDegrees(targetYaw - playerYaw));
            float pitchDelta = Math.abs(targetPitch - playerPitch);

            double anglePenalty = yawDelta * 1.0 + pitchDelta * 1.1;

            double distPenalty = dist * 2.5;

            double visibilityBonus = visible ? 500.0 : 0.0;

            double heightDiff = target.getY() - mc.player.getY();
            double heightBonus = 0.0;
            if (heightDiff > 0.5 && i >= 14) {

                heightBonus = 20.0;
            } else if (heightDiff < -0.5 && i <= 8) {

                heightBonus = 20.0;
            }

            double totalScore = anglePenalty + distPenalty - visibilityBonus - heightBonus;
            scoredPoints.add(new PointCandidate(i, totalScore));
        }

        scoredPoints.sort((a, b) -> Double.compare(a.score, b.score));

        if (scoredPoints.isEmpty()) {
            return 0;
        }

        int poolSize = Math.min(3, scoredPoints.size());
        int pick = java.util.concurrent.ThreadLocalRandom.current().nextInt(poolSize);
        return scoredPoints.get(pick).index;
    }

    public static Vec3 getMultipoint20World(LivingEntity target, int pointIndex) {
        AABB box = target.getBoundingBox();
        double minX = box.minX, maxX = box.maxX;
        double minY = box.minY, maxY = box.maxY;
        double minZ = box.minZ, maxZ = box.maxZ;
        double centerX = (minX + maxX) / 2.0;
        double centerZ = (minZ + maxZ) / 2.0;
        double height = maxY - minY;
        double width = (maxX - minX) * 0.42;

        double bodyYawRad = Math.toRadians(target.yBodyRot);
        double forwardX = -Math.sin(bodyYawRad);
        double forwardZ = Math.cos(bodyYawRad);
        double rightX = -Math.cos(bodyYawRad);
        double rightZ = -Math.sin(bodyYawRad);

        double dynamicWave = Math.sin(System.currentTimeMillis() / 200.0) * 0.02;

        double pointY;
        double offsetX = 0;
        double offsetZ = 0;

        switch (pointIndex) {

            case 0 -> {
                pointY = minY + height * 0.96;
            }
            case 1 -> {
                pointY = minY + height * 0.90;
                offsetX = forwardX * (width * 0.45) + dynamicWave;
                offsetZ = forwardZ * (width * 0.45) + dynamicWave;
            }
            case 2 -> {
                pointY = minY + height * 0.88;
                offsetX = -rightX * (width * 0.45);
                offsetZ = -rightZ * (width * 0.45);
            }
            case 3 -> {
                pointY = minY + height * 0.88;
                offsetX = rightX * (width * 0.45);
                offsetZ = rightZ * (width * 0.45);
            }

            case 4 -> {
                pointY = minY + height * 0.82;
            }
            case 5 -> {
                pointY = minY + height * 0.78;
                offsetX = -rightX * (width * 0.85);
                offsetZ = -rightZ * (width * 0.85);
            }
            case 6 -> {
                pointY = minY + height * 0.78;
                offsetX = rightX * (width * 0.85);
                offsetZ = rightZ * (width * 0.85);
            }

            case 7 -> {
                pointY = minY + height * 0.72;
                offsetX = forwardX * (width * 0.3);
                offsetZ = forwardZ * (width * 0.3);
            }
            case 8 -> {
                pointY = minY + height * 0.62;
            }
            case 9 -> {
                pointY = minY + height * 0.58;
                offsetX = -rightX * (width * 0.80);
                offsetZ = -rightZ * (width * 0.80);
            }
            case 10 -> {
                pointY = minY + height * 0.58;
                offsetX = rightX * (width * 0.80);
                offsetZ = rightZ * (width * 0.80);
            }

            case 11 -> {
                pointY = minY + height * 0.48;
                offsetX = forwardX * (width * 0.25);
                offsetZ = forwardZ * (width * 0.25);
            }
            case 12 -> {
                pointY = minY + height * 0.46;
                offsetX = -rightX * (width * 0.95) + dynamicWave;
                offsetZ = -rightZ * (width * 0.95) + dynamicWave;
            }
            case 13 -> {
                pointY = minY + height * 0.46;
                offsetX = rightX * (width * 0.95) + dynamicWave;
                offsetZ = rightZ * (width * 0.95) + dynamicWave;
            }

            case 14 -> {
                pointY = minY + height * 0.38;
            }
            case 15 -> {
                pointY = minY + height * 0.35;
                offsetX = -forwardX * (width * 0.3);
                offsetZ = -forwardZ * (width * 0.3);
            }

            case 16 -> {
                pointY = minY + height * 0.28;
                offsetX = -rightX * (width * 0.55);
                offsetZ = -rightZ * (width * 0.55);
            }
            case 17 -> {
                pointY = minY + height * 0.28;
                offsetX = rightX * (width * 0.55);
                offsetZ = rightZ * (width * 0.55);
            }

            case 18 -> {
                pointY = minY + height * 0.18;
            }
            case 19 -> {
                pointY = minY + height * 0.06;
                double sideOffset = Math.sin(System.currentTimeMillis() / 250.0) * (width * 0.35);
                offsetX = rightX * sideOffset;
                offsetZ = rightZ * sideOffset;
            }
            default -> pointY = minY + height * 0.70;
        }

        double time = System.currentTimeMillis();
        double noiseX = v7Noise.noise(time * 0.002, pointIndex * 0.5) * 0.025;
        double noiseZ = v7Noise.noise(time * 0.002 + 40.0, pointIndex * 0.5) * 0.025;
        double noiseY = v7Noise.noise(time * 0.002 + 80.0, pointIndex * 0.5) * 0.02;

        return new Vec3(centerX + offsetX + noiseX, pointY + noiseY, centerZ + offsetZ + noiseZ);
    }

    public static Vec3 getVector7(LivingEntity target) {
        if (target == null || mc.player == null) {
            v7LastTarget = null;
            v7LastHurtTime = 0;
            v7SmoothVec = null;
            return Vec3.ZERO;
        }

        if (v7LastTarget != target) {
            v7LastTarget = target;
            v7LastHurtTime = target.hurtTime;
            v7CurrentPoint = findSmartMultipoint20(target, -1);
            v7SmoothVec = null;
        }

        int currentHurtTime = target.hurtTime;
        if (!v7PointLocked && currentHurtTime > v7LastHurtTime && currentHurtTime >= 8) {
            switchMultipoint7(target);
        }
        v7LastHurtTime = currentHurtTime;

        Vec3 targetPointWorld = getMultipoint20World(target, v7CurrentPoint);

        Vec3 targetPointVec = targetPointWorld.subtract(mc.player.getEyePosition());

        if (v7SmoothVec == null) {
            v7SmoothVec = targetPointVec;
        } else {
            double smoothLerp = 0.45;
            v7SmoothVec = new Vec3(
                    Mth.lerp(smoothLerp, v7SmoothVec.x, targetPointVec.x),
                    Mth.lerp(smoothLerp, v7SmoothVec.y, targetPointVec.y),
                    Mth.lerp(smoothLerp, v7SmoothVec.z, targetPointVec.z)
            );
        }

        return v7SmoothVec;
    }
    public static Vec3 getVector3(LivingEntity target) {
        double yExpand = net.minecraft.util.Mth.clamp(target.getY() - target.getY(), 0, target.getBbHeight());
        double xExpand = net.minecraft.util.Mth.clamp(mc.player.getX() - target.getX(), -0, 0);
        double zExpand = net.minecraft.util.Mth.clamp(mc.player.getZ() - target.getZ(), -0, 0);

        return new Vec3(
                target.getX() - mc.player.getX() + xExpand,
                target.getY() - mc.player.getY()  - 0.8F,
                target.getZ() - mc.player.getZ() + zExpand
        );
    }

    public static Vec2 getVecTAKSA1(Vec3 targetedEntity) {
        double posX = targetedEntity.x();
        double posY = targetedEntity.y();
        double posZ = targetedEntity.z();

        double deltaX = posX - mc.player.getX();
        double deltaY = posY
                - (mc.player.getY() + mc.player.getEyeHeight(mc.player.getPose()));
        double deltaZ = posZ - mc.player.getZ();

        double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);

        float yaw = (float) Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(deltaY, horizontalDistance));

        return new Vec2(yaw, pitch);
    }
    public static float wrapAngleTo180(float angle) {

        angle %= 360.0F;

        if (angle >= 180.0F) {
            angle -= 360.0F;
        }

        if (angle < -180.0F) {
            angle += 360.0F;
        }

        return angle;
    }
    public static AABB getTargetBox(LivingEntity target) {
        if (target == null) return null;
        daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        if (aura != null && aura.isEnabled() && aura.attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled()) {
            daunleak.base.module.impl.combat.Backtrack.Position pos = backtrack.getBestPosition(target);
            if (pos != null && pos.box != null && (getStrictDistance(target) > (double) aura.attackRange.getValue() || backtrack.shouldTargetBacktrack(target))) {
                return pos.box;
            }
        }
        return target.getBoundingBox();
    }

    public static Vec3 getSmartPoint(LivingEntity target) {
        if (target == null || mc.player == null || mc.level == null) return null;

        Vec3 eyePos = mc.player.getEyePosition();
        AABB box = getTargetBox(target);
        if (box == null) box = target.getBoundingBox();

        daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
        boolean allowIncomplete = aura != null && aura.isEnabled() && aura.canAttackThroughIncomplete();
        boolean allowFull = aura != null && aura.isEnabled() && aura.canAttackThroughFull();

        if (allowFull) {
            return new Vec3(
                    (box.minX + box.maxX) / 2.0,
                    box.minY + (box.maxY - box.minY) * 0.70,
                    (box.minZ + box.maxZ) / 2.0
            );
        }

        double minX = box.minX, maxX = box.maxX;
        double minY = box.minY, maxY = box.maxY;
        double minZ = box.minZ, maxZ = box.maxZ;
        double height = maxY - minY;
        double centerX = (minX + maxX) / 2.0;
        double centerZ = (minZ + maxZ) / 2.0;
        double halfWidthX = (maxX - minX) * 0.38;
        double halfWidthZ = (maxZ - minZ) * 0.38;

        double[] heightFactors = {0.70, 0.80, 0.90, 0.50, 0.35, 0.20, 0.06};

        double[][] xzOffsets = {
                {0.0, 0.0},
                {halfWidthX, 0.0},
                {-halfWidthX, 0.0},
                {0.0, halfWidthZ},
                {0.0, -halfWidthZ},
                {halfWidthX * 0.7, halfWidthZ * 0.7},
                {-halfWidthX * 0.7, halfWidthZ * 0.7},
                {halfWidthX * 0.7, -halfWidthZ * 0.7},
                {-halfWidthX * 0.7, -halfWidthZ * 0.7}
        };

        for (double hf : heightFactors) {
            double y = minY + height * hf;
            for (double[] offset : xzOffsets) {
                Vec3 point = new Vec3(centerX + offset[0], y, centerZ + offset[1]);
                if (RayTraceUtils.isPointVisible(eyePos, point)) {
                    return point;
                }
            }
        }

        if (allowIncomplete) {
            for (double hf : heightFactors) {
                double y = minY + height * hf;
                for (double[] offset : xzOffsets) {
                    Vec3 point = new Vec3(centerX + offset[0], y, centerZ + offset[1]);
                    if (RayTraceUtils.canSeeThroughBlocks(eyePos, point, true, false)) {
                        return point;
                    }
                }
            }
        }

        return null;
    }

    public static Vec3 getVector2(LivingEntity target) {
        AABB box = getTargetBox(target);
        if (box == null) box = target.getBoundingBox();
        double centerX = (box.minX + box.maxX) / 2.0;
        double centerZ = (box.minZ + box.maxZ) / 2.0;
        double headY = box.minY + (box.maxY - box.minY) * 0.85;

        return new Vec3(
                centerX - mc.player.getX(),
                headY - mc.player.getEyeY(),
                centerZ - mc.player.getZ()
        );
    }
    private static LivingEntity v6LastTarget = null;
    private static int v6LastHurtTime = 0;
    private static int v6CurrentPoint = 0;
    private static Vec3 v6SmoothVec = null;

    public static void switchMultipoint() {
        int newPoint;
        do {
            newPoint = java.util.concurrent.ThreadLocalRandom.current().nextInt(11);
        } while (newPoint == v6CurrentPoint);
        v6CurrentPoint = newPoint;
        switchMultipoint7();
    }

    public static Vec3 getVector6(LivingEntity target) {
        if (target == null || mc.player == null) {
            v6LastTarget = null;
            v6LastHurtTime = 0;
            v6SmoothVec = null;
            return Vec3.ZERO;
        }

        if (v6LastTarget != target) {
            v6LastTarget = target;
            v6LastHurtTime = target.hurtTime;
            v6CurrentPoint = java.util.concurrent.ThreadLocalRandom.current().nextInt(11);
            v6SmoothVec = null;
        }

        int currentHurtTime = target.hurtTime;
        if (currentHurtTime > v6LastHurtTime && currentHurtTime >= 8) {
            switchMultipoint();
        }
        v6LastHurtTime = currentHurtTime;

        Vec3 targetPointVec;
        if (v6CurrentPoint < 8) {

            targetPointVec = getDynamicTorsoPoint(target, v6CurrentPoint);
        } else if (v6CurrentPoint == 8) {

            targetPointVec = getDynamicArmPoint(target, true);
        } else if (v6CurrentPoint == 9) {

            targetPointVec = getDynamicArmPoint(target, false);
        } else {

            targetPointVec = getDynamicHeadPoint(target);
        }

        if (v6SmoothVec == null) {
            v6SmoothVec = targetPointVec;
        } else {
            double smoothLerp = 0.22;
            v6SmoothVec = new Vec3(
                    net.minecraft.util.Mth.lerp(smoothLerp, v6SmoothVec.x, targetPointVec.x),
                    net.minecraft.util.Mth.lerp(smoothLerp, v6SmoothVec.y, targetPointVec.y),
                    net.minecraft.util.Mth.lerp(smoothLerp, v6SmoothVec.z, targetPointVec.z)
            );
        }

        return v6SmoothVec;
    }

    public static Vec3 getDynamicHeadPoint(LivingEntity target) {
        AABB box = getTargetBox(target);
        if (box == null) box = target.getBoundingBox();
        double centerX = (box.minX + box.maxX) / 2.0;
        double centerZ = (box.minZ + box.maxZ) / 2.0;
        double headY = box.minY + (box.maxY - box.minY) * 0.85 + MathUtil.randomLerp(-0.04f, 0.04f);

        double dynamicWaveX = Math.sin(System.currentTimeMillis() / 240.0) * 0.035;
        double dynamicWaveZ = Math.cos(System.currentTimeMillis() / 260.0) * 0.035;

        return new Vec3(
                (centerX + dynamicWaveX) - mc.player.getX(),
                headY - mc.player.getEyeY(),
                (centerZ + dynamicWaveZ) - mc.player.getZ()
        );
    }

    public static Vec3 getDynamicTorsoPoint(LivingEntity target, int pointIndex) {
        AABB box = getTargetBox(target);
        if (box == null) box = target.getBoundingBox();
        double centerX = (box.minX + box.maxX) / 2.0;
        double centerZ = (box.minZ + box.maxZ) / 2.0;
        double boxHeight = box.maxY - box.minY;
        double bodyBaseY = box.minY + boxHeight * 0.22;
        double torsoHeight = boxHeight * 0.58;
        double width = (box.maxX - box.minX) * 0.38;

        double bodyYawRad = Math.toRadians(target.yBodyRot);
        double forwardX = -Math.sin(bodyYawRad);
        double forwardZ = Math.cos(bodyYawRad);
        double rightX = -Math.cos(bodyYawRad);
        double rightZ = -Math.sin(bodyYawRad);

        double dynamicScale = MathUtil.randomLerp(0.80f, 1.15f);
        double dynamicWave = Math.sin(System.currentTimeMillis() / 180.0) * 0.04;

        double offsetX = 0;
        double offsetZ = 0;
        double offsetY = 0;

        switch (pointIndex % 8) {
            case 0 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.84f, 0.90f);
                offsetX = forwardX * (0.04 * dynamicScale) + dynamicWave;
                offsetZ = forwardZ * (0.04 * dynamicScale) + dynamicWave;
            }
            case 1 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.78f, 0.85f);
                offsetX = -rightX * width * (0.85 * dynamicScale);
                offsetZ = -rightZ * width * (0.85 * dynamicScale);
            }
            case 2 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.78f, 0.85f);
                offsetX = rightX * width * (0.85 * dynamicScale);
                offsetZ = rightZ * width * (0.85 * dynamicScale);
            }
            case 3 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.50f, 0.58f);
                offsetX = forwardX * (0.03 * dynamicScale) + dynamicWave * 0.5;
                offsetZ = forwardZ * (0.03 * dynamicScale) + dynamicWave * 0.5;
            }
            case 4 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.46f, 0.54f);
                offsetX = -rightX * width * (0.90 * dynamicScale);
                offsetZ = -rightZ * width * (0.90 * dynamicScale);
            }
            case 5 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.46f, 0.54f);
                offsetX = rightX * width * (0.90 * dynamicScale);
                offsetZ = rightZ * width * (0.90 * dynamicScale);
            }
            case 6 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.18f, 0.24f);
                offsetX = forwardX * (0.03 * dynamicScale);
                offsetZ = forwardZ * (0.03 * dynamicScale);
            }
            case 7 -> {
                offsetY = torsoHeight * MathUtil.randomLerp(0.20f, 0.28f);
                double side = MathUtil.randomLerp(-0.85f, 0.85f);
                offsetX = rightX * width * side * dynamicScale;
                offsetZ = rightZ * width * side * dynamicScale;
            }
            default -> offsetY = torsoHeight * 0.50;
        }

        return new Vec3(
                (centerX + offsetX) - mc.player.getX(),
                (bodyBaseY + offsetY) - mc.player.getEyeY(),
                (centerZ + offsetZ) - mc.player.getZ()
        );
    }

    public static Vec3 getDynamicArmPoint(LivingEntity target, boolean isLeft) {
        double bodyYawRad = Math.toRadians(target.yBodyRot);
        double armDistance = (target.getBbWidth() / 2.0) * MathUtil.randomLerp(0.80f, 1.05f);
        double armY = target.getY() + target.getBbHeight() * MathUtil.randomLerp(0.60f, 0.70f);

        double dynamicWave = Math.sin(System.currentTimeMillis() / 190.0) * 0.03;

        double armOffsetX = (isLeft ? Math.cos(bodyYawRad) : -Math.cos(bodyYawRad)) * armDistance + dynamicWave;
        double armOffsetZ = (isLeft ? Math.sin(bodyYawRad) : -Math.sin(bodyYawRad)) * armDistance + dynamicWave;

        return new Vec3(
                (target.getX() + armOffsetX) - mc.player.getX(),
                armY - mc.player.getEyeY(),
                (target.getZ() + armOffsetZ) - mc.player.getZ()
        );
    }
    public static Vec3 getVector(LivingEntity target) {
        if (target == null || mc.player == null) return Vec3.ZERO;

        daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
        if (aura != null && aura.isEnabled()) {
            if (aura.isSmartThroughBlocks() || !aura.canAttackThroughFull()) {
                Vec3 smartPoint = getSmartPoint(target);
                if (smartPoint != null) {
                    return smartPoint.subtract(mc.player.getEyePosition());
                }
            }
        }

        double wHalf = target.getBbWidth() / 2;

        double yExpand = clamp(target.getEyeY() - target.getY(), 0, target.getBbHeight());

        double xExpand = clamp(mc.player.getX() - target.getX(), -wHalf, wHalf);
        double zExpand = clamp(mc.player.getZ() - target.getZ(), -wHalf, wHalf);

        return new Vec3(
                target.getX() - mc.player.getX() + xExpand,
                target.getY() - mc.player.getEyeY() + yExpand,
                target.getZ() - mc.player.getZ() + zExpand
        );
    }

    public static double direction(float rotationYaw, final float moveForward, final float moveStrafing) {
        if (moveForward < 0F) rotationYaw += 180F;
        float forward = 1F;
        if (moveForward < 0F) forward = -0.5F;
        if (moveForward > 0F) forward = 0.5F;
        if (moveStrafing > 0F) rotationYaw -= 90F * forward;
        if (moveStrafing < 0F) rotationYaw += 90F * forward;
        return Math.toRadians(rotationYaw);
    }

    public Vec3 getClosestTargetPoint(Vec3 vec, Entity entity, float point) {
        if (entity == null) {
            return Vec3.ZERO;
        }

        AABB box = entity.getBoundingBox().inflate(-point);
        Vec3 center = box.getCenter();
        Vec3 closestPoint = null;
        double closestDistance = Double.MAX_VALUE;

        for (double offsetX = 0; offsetX <= (box.maxX - box.minX) / 2; offsetX += 0.1) {
            for (double offsetY = 0; offsetY <= (box.maxY - box.minY) / 2; offsetY += 0.1) {
                for (double offsetZ = 0; offsetZ <= (box.maxZ - box.minZ) / 2; offsetZ += 0.1) {
                    for (int signX : new int[]{-1, 1}) {
                        for (int signY : new int[]{-1, 1}) {
                            for (int signZ : new int[]{-1, 1}) {
                                double x = center.x + signX * offsetX;
                                double y = center.y + signY * offsetY;
                                double z = center.z + signZ * offsetZ;
                                Vec3 potentialPoint = new Vec3(x, y, z);

                                Vector2f rotation = calculate(potentialPoint);

                                HitResult result = RayTraceUtils.calculateRayTrace(
                                        6.0D,
                                        rotation.x,
                                        rotation.y,mc.player,false
                                );

                                if (result instanceof EntityHitResult entityTrace && entityTrace.getEntity().equals(entity)) {
                                    double distance = vec.distanceTo(potentialPoint);
                                    if (distance < closestDistance) {
                                        closestDistance = distance;
                                        closestPoint = potentialPoint;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (closestPoint != null) {
            return closestPoint;
        }

        double closestX = MathUtil.clamp(vec.x, box.minX, box.maxX);
        double closestY = MathUtil.clamp(vec.y, box.minY, box.maxY);
        double closestZ = MathUtil.clamp(vec.z, box.minZ, box.maxZ);

        return new Vec3(closestX, closestY, closestZ);
    }

    public Vector2f calculate(final Vec3 toVec) {
        return calculate(mc.player.position().add(0, mc.player.getEyeY(), 0), toVec);
    }

    public Vector2f calculate(final Vec3 fromVec, final Vec3 toVec) {
        final double TO_DEGREES = 180.0F / Math.PI;
        final Vec3 diff = toVec.subtract(fromVec);
        final double distance = Math.hypot(diff.x, diff.z);
        float yaw = (float) (Mth.atan2(diff.z, diff.x) * TO_DEGREES) - 90.0F;
        final float pitch = (float) (-(Mth.atan2(diff.y, distance) * TO_DEGREES));
        return new Vector2f(yaw, pitch);
    }

    public Vec3 getClosestTargetPoint(Entity entity) {

        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        return getClosestTargetPoint(mc.player.getEyePosition(tickDelta), entity,
                Math.min(entity.getBbWidth(), entity.getBbHeight()) / 4F);
    }

    public Vector4f calculateRotationFromCamera(LivingEntity target) {
        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eyePos = mc.player.getEyePosition(tickDelta);
        Vec3 vec = getClosestTargetPoint(target).subtract(eyePos);

        float rawYaw = (float) Mth.wrapDegrees((float) (Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90.0F));
        float rawPitch = (float) (-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));

        float yawDelta = Mth.wrapDegrees(rawYaw - mc.player.getYRot());
        float pitchDelta = rawPitch - mc.player.getXRot();

        return new Vector4f(rawYaw, rawPitch, yawDelta, pitchDelta);
    }

    public double calculateFOVFromCamera(LivingEntity target) {
        Vector4f rotation = calculateRotationFromCamera(target);

        float yawDelta = rotation.z;
        float pitchDelta = rotation.w;

        return Math.sqrt(yawDelta * yawDelta + pitchDelta * pitchDelta);
    }

}
