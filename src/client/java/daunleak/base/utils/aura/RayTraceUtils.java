package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import lombok.experimental.UtilityClass;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.Optional;
import java.util.function.Predicate;

@UtilityClass
public class RayTraceUtils implements IMinecraft {

    public static boolean isFullBlock(BlockState state, BlockPos pos) {
        if (state == null || state.isAir() || mc.level == null) return false;
        VoxelShape collisionShape = state.getCollisionShape(mc.level, pos);
        if (collisionShape.isEmpty()) return false;
        return state.isCollisionShapeFullBlock(mc.level, pos);
    }

    public static boolean isIncompleteBlock(BlockState state, BlockPos pos) {
        if (state == null || state.isAir() || mc.level == null) return false;
        VoxelShape collisionShape = state.getCollisionShape(mc.level, pos);
        if (collisionShape.isEmpty()) return false;
        return !state.isCollisionShapeFullBlock(mc.level, pos);
    }

    public static boolean canSeeThroughBlocks(Vec3 start, Vec3 end, boolean allowIncomplete, boolean allowFull) {
        if (mc.level == null) return false;

        if (allowIncomplete && allowFull) {
            return true;
        }

        Vec3 currentStart = start;
        Vec3 direction = end.subtract(start);
        double totalDistance = direction.length();
        if (totalDistance < 1.0E-5) return true;
        Vec3 dirNorm = direction.normalize();

        int maxIterations = 32;
        int iterations = 0;

        while (iterations++ < maxIterations) {
            HitResult hit = mc.level.clip(new ClipContext(
                    currentStart,
                    end,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    mc.player
            ));

            if (hit == null || hit.getType() == HitResult.Type.MISS) {
                return true;
            }

            if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
                BlockPos pos = blockHit.getBlockPos();
                BlockState state = mc.level.getBlockState(pos);

                boolean isFull = isFullBlock(state, pos);
                if (isFull) {
                    if (!allowFull) {
                        return false;
                    }
                } else {
                    if (!allowIncomplete) {
                        return false;
                    }
                }

                Vec3 hitPos = blockHit.getLocation();
                currentStart = hitPos.add(dirNorm.scale(0.01));

                if (currentStart.subtract(start).length() >= totalDistance || currentStart.distanceTo(end) < 0.02) {
                    return true;
                }
            } else {
                break;
            }
        }

        return true;
    }

    public static boolean isPointVisible(Vec3 start, Vec3 end) {
        if (mc.level == null || mc.player == null) return false;
        HitResult hit = mc.level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));
        return hit == null || hit.getType() == HitResult.Type.MISS;
    }

    public static boolean canSeeEntityThroughBlocks(LivingEntity target, boolean allowIncomplete, boolean allowFull) {
        if (mc.player == null || target == null || mc.level == null) return false;

        if (mc.player.hasLineOfSight(target)) return true;

        if (allowFull) return true;

        Vec3 eyePos = mc.player.getEyePosition();
        AABB box = target.getBoundingBox();

        double minY = box.minY;
        double height = box.maxY - box.minY;
        double centerX = (box.minX + box.maxX) / 2.0;
        double centerZ = (box.minZ + box.maxZ) / 2.0;
        double hx = (box.maxX - box.minX) * 0.35;
        double hz = (box.maxZ - box.minZ) * 0.35;

        double[] heightFactors = {0.70, 0.80, 0.90, 0.50, 0.35, 0.20, 0.06};

        for (double hf : heightFactors) {
            double y = minY + height * hf;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX + hx, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX - hx, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX, y, centerZ + hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX, y, centerZ - hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX + hx, y, centerZ + hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3(centerX - hx, y, centerZ - hz), allowIncomplete, allowFull)) return true;
        }

        return false;
    }

    public static EntityHitResult traceEntities(Entity shooter, Vec3 startVector, Vec3 endVector, AABB boundingBox, Predicate<Entity> filter, double distance) {
        Level world = shooter.level();
        double closestDistance = distance;
        Entity closestEntity = null;
        Vec3 closestHitVector = null;

        for (Entity entity : world.getEntities(shooter, boundingBox, filter)) {

            AABB entityBoundingBox = entity.getBoundingBox().inflate(entity.getPickRadius());

            Optional<Vec3> optional = entityBoundingBox.clip(startVector, endVector);

            if (entityBoundingBox.contains(startVector) || optional.isPresent()) {

                double distanceToHit = optional.map(startVector::distanceToSqr).orElse(0.0D);
                distanceToHit = Math.sqrt(distanceToHit);
                if (distanceToHit < closestDistance || closestDistance == 0.0D) {
                    if (entity.getRootVehicle() != shooter.getRootVehicle()) {
                        closestEntity = entity;
                        closestHitVector = optional.orElse(startVector);
                        closestDistance = distanceToHit;
                    }
                }
            }
        }

        return closestEntity == null ? null : new EntityHitResult(closestEntity, closestHitVector);
    }

    public HitResult calculateRayTrace(double distance, float yaw, float pitch, Entity entity, boolean ignoreBlocks) {

        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        Vec3 startVector = mc.player.getEyePosition(tickDelta);
        Vec3 directionVector = getVectorForRotation(pitch, yaw);

        Vec3 endVector = startVector.add(directionVector.scale(distance));

        HitResult blockResult = traceBlock(startVector, endVector, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE);

        double entityDistance = blockResult.getLocation().distanceToSqr(startVector);

        AABB entityBoundingBox = entity.getBoundingBox().expandTowards(directionVector.scale(distance)).inflate(1.0D);

        EntityHitResult entityHitResult = ProjectileUtil.getEntityHitResult(
                entity,
                startVector,
                endVector,
                entityBoundingBox,
                (x) -> !x.isSpectator() && x.isAlive() && x.isPickable(),
                distance * distance
        );

        if (entityHitResult != null && (ignoreBlocks || entityHitResult.getLocation().distanceToSqr(startVector) < entityDistance)) {
            return entityHitResult;
        }

        return blockResult;
    }

    public static boolean rayTraceEntity(float yaw, float pitch, double distance, Entity entity) {
        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eyeVec = mc.player.getEyePosition(tickDelta);
        Vec3 lookVec = getVectorForRotation(pitch, yaw);
        Vec3 endVec = eyeVec.add(lookVec.scale(distance));
        if(mc.player != null && mc.player.isFallFlying() && entity.distanceTo(entity) > distance * 3) {
            return true;
        }

        AABB entityBox = entity.getBoundingBox();
        return entityBox.contains(eyeVec) || entityBox.clip(eyeVec, endVec).isPresent();
    }

    public static Vec3 getVectorForRotation(float pitch, float yaw) {
        float yawRadians = -yaw * ((float) Math.PI / 180) - (float) Math.PI;
        float pitchRadians = -pitch * ((float) Math.PI / 180);

        float cosYaw = Mth.cos(yawRadians);
        float sinYaw = Mth.sin(yawRadians);
        float cosPitch = -Mth.cos(pitchRadians);
        float sinPitch = Mth.sin(pitchRadians);

        return new Vec3(sinYaw * cosPitch, sinPitch, cosYaw * cosPitch);
    }

    public HitResult traceBlock(Vec3 startVec, Vec3 endVec, ClipContext.Block blockMode, ClipContext.Fluid fluidMode) {

        return mc.level.clip(new ClipContext(
                startVec,
                endVec,
                blockMode,
                fluidMode,
                mc.player)
        );
    }

    public Vec3 calculateViewVector(float yaw, float pitch) {
        float pitchRad = (float) (pitch * (Math.PI / 180F));
        float yawRad = (float) (-yaw * (Math.PI / 180F));

        float cosYaw = Mth.cos(yawRad);
        float sinYaw = Mth.sin(yawRad);
        float cosPitch = Mth.cos(pitchRad);
        float sinPitch = Mth.sin(pitchRad);

        return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }
}