package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import lombok.experimental.UtilityClass;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Optional;
import java.util.function.Predicate;

@UtilityClass
public class RayTraceUtils implements IMinecraft {

    public static boolean isFullBlock(BlockState state, BlockPos pos) {
        if (state == null || state.isAir() || mc.world == null) return false;
        VoxelShape collisionShape = state.getCollisionShape(mc.world, pos);
        if (collisionShape.isEmpty()) return false;
        return state.isFullCube(mc.world, pos);
    }

    public static boolean isIncompleteBlock(BlockState state, BlockPos pos) {
        if (state == null || state.isAir() || mc.world == null) return false;
        VoxelShape collisionShape = state.getCollisionShape(mc.world, pos);
        if (collisionShape.isEmpty()) return false;
        return !state.isFullCube(mc.world, pos);
    }

    public static boolean canSeeThroughBlocks(Vec3d start, Vec3d end, boolean allowIncomplete, boolean allowFull) {
        if (mc.world == null) return false;

        if (allowIncomplete && allowFull) {
            return true;
        }

        Vec3d currentStart = start;
        Vec3d direction = end.subtract(start);
        double totalDistance = direction.length();
        if (totalDistance < 1.0E-5) return true;
        Vec3d dirNorm = direction.normalize();

        int maxIterations = 32;
        int iterations = 0;

        while (iterations++ < maxIterations) {
            HitResult hit = mc.world.raycast(new RaycastContext(
                    currentStart,
                    end,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    mc.player
            ));

            if (hit == null || hit.getType() == HitResult.Type.MISS) {
                return true;
            }

            if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
                BlockPos pos = blockHit.getBlockPos();
                BlockState state = mc.world.getBlockState(pos);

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

                Vec3d hitPos = blockHit.getPos();
                currentStart = hitPos.add(dirNorm.multiply(0.01));

                if (currentStart.subtract(start).length() >= totalDistance || currentStart.distanceTo(end) < 0.02) {
                    return true;
                }
            } else {
                break;
            }
        }

        return true;
    }

    public static boolean isPointVisible(Vec3d start, Vec3d end) {
        if (mc.world == null || mc.player == null) return false;
        HitResult hit = mc.world.raycast(new RaycastContext(
                start,
                end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                mc.player
        ));
        return hit == null || hit.getType() == HitResult.Type.MISS;
    }

    public static boolean canSeeEntityThroughBlocks(LivingEntity target, boolean allowIncomplete, boolean allowFull) {
        if (mc.player == null || target == null || mc.world == null) return false;

        if (mc.player.canSee(target)) return true;

        if (allowFull) return true;

        Vec3d eyePos = mc.player.getEyePos();
        Box box = target.getBoundingBox();

        double minY = box.minY;
        double height = box.maxY - box.minY;
        double centerX = (box.minX + box.maxX) / 2.0;
        double centerZ = (box.minZ + box.maxZ) / 2.0;
        double hx = (box.maxX - box.minX) * 0.35;
        double hz = (box.maxZ - box.minZ) * 0.35;

        double[] heightFactors = {0.70, 0.80, 0.90, 0.50, 0.35, 0.20, 0.06};

        for (double hf : heightFactors) {
            double y = minY + height * hf;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX + hx, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX - hx, y, centerZ), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX, y, centerZ + hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX, y, centerZ - hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX + hx, y, centerZ + hz), allowIncomplete, allowFull)) return true;
            if (canSeeThroughBlocks(eyePos, new Vec3d(centerX - hx, y, centerZ - hz), allowIncomplete, allowFull)) return true;
        }

        return false;
    }

    public static EntityHitResult traceEntities(Entity shooter, Vec3d startVector, Vec3d endVector, Box boundingBox, Predicate<Entity> filter, double distance) {
        World world = shooter.getEntityWorld();
        double closestDistance = distance;
        Entity closestEntity = null;
        Vec3d closestHitVector = null;

        for (Entity entity : world.getOtherEntities(shooter, boundingBox, filter)) {

            Box entityBoundingBox = entity.getBoundingBox().expand(entity.getTargetingMargin());

            Optional<Vec3d> optional = entityBoundingBox.raycast(startVector, endVector);

            if (entityBoundingBox.contains(startVector) || optional.isPresent()) {

                double distanceToHit = optional.map(startVector::squaredDistanceTo).orElse(0.0D);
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

        float tickDelta = mc.getRenderTickCounter().getTickProgress(true);

        Vec3d startVector = mc.player.getCameraPosVec(tickDelta);
        Vec3d directionVector = getVectorForRotation(pitch, yaw);

        Vec3d endVector = startVector.add(directionVector.multiply(distance));

        HitResult blockResult = traceBlock(startVector, endVector, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE);

        double entityDistance = blockResult.getPos().squaredDistanceTo(startVector);

        Box entityBoundingBox = entity.getBoundingBox().stretch(directionVector.multiply(distance)).expand(1.0D);

        EntityHitResult entityHitResult = ProjectileUtil.raycast(
                entity,
                startVector,
                endVector,
                entityBoundingBox,
                (x) -> !x.isSpectator() && x.isAlive() && x.canHit(),
                distance * distance
        );

        if (entityHitResult != null && (ignoreBlocks || entityHitResult.getPos().squaredDistanceTo(startVector) < entityDistance)) {
            return entityHitResult;
        }

        return blockResult;
    }

    public static boolean rayTraceEntity(float yaw, float pitch, double distance, Entity entity) {
        float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
        Vec3d eyeVec = mc.player.getCameraPosVec(tickDelta);
        Vec3d lookVec = getVectorForRotation(pitch, yaw);
        Vec3d endVec = eyeVec.add(lookVec.multiply(distance));
        if(mc.player != null && mc.player.isGliding() && entity.distanceTo(entity) > distance * 3) {
            return true;
        }

        Box entityBox = entity.getBoundingBox();
        return entityBox.contains(eyeVec) || entityBox.raycast(eyeVec, endVec).isPresent();
    }

    public static Vec3d getVectorForRotation(float pitch, float yaw) {
        float yawRadians = -yaw * ((float) Math.PI / 180) - (float) Math.PI;
        float pitchRadians = -pitch * ((float) Math.PI / 180);

        float cosYaw = MathHelper.cos(yawRadians);
        float sinYaw = MathHelper.sin(yawRadians);
        float cosPitch = -MathHelper.cos(pitchRadians);
        float sinPitch = MathHelper.sin(pitchRadians);

        return new Vec3d(sinYaw * cosPitch, sinPitch, cosYaw * cosPitch);
    }

    public HitResult traceBlock(Vec3d startVec, Vec3d endVec, RaycastContext.ShapeType blockMode, RaycastContext.FluidHandling fluidMode) {

        return mc.world.raycast(new RaycastContext(
                startVec,
                endVec,
                blockMode,
                fluidMode,
                mc.player)
        );
    }

    public Vec3d calculateViewVector(float yaw, float pitch) {
        float pitchRad = (float) (pitch * (Math.PI / 180F));
        float yawRad = (float) (-yaw * (Math.PI / 180F));

        float cosYaw = MathHelper.cos(yawRad);
        float sinYaw = MathHelper.sin(yawRad);
        float cosPitch = MathHelper.cos(pitchRad);
        float sinPitch = MathHelper.sin(pitchRad);

        return new Vec3d(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }
}