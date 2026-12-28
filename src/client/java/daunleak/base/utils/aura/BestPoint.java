package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.concurrent.ThreadLocalRandom;

public final class BestPoint implements IMinecraft {
    private static Vec3d rotationPoint = Vec3d.ZERO;
    private static Vec3d rotationMotion = Vec3d.ZERO;

    public static Vec3d getRotationPoint() {
        return rotationPoint;
    }

    public static Vec3d getNearestPoint(Entity entity) {
        if (entity == null || mc.player == null) return Vec3d.ZERO;
        Box box = entity.getBoundingBox();
        double step = 0.1;
        Vec3d bestVec = null;
        double closestDistance = Double.MAX_VALUE;

        for (double x = box.minX; x <= box.maxX; x += step) {
            for (double y = box.minY; y <= box.maxY; y += step) {
                for (double z = box.minZ; z <= box.maxZ; z += step) {
                    Vec3d sample = new Vec3d(x, y, z);
                    double dist = mc.player.getEyePos().distanceTo(sample);
                    if (dist < closestDistance) {
                        closestDistance = dist;
                        bestVec = sample;
                    }
                }
            }
        }

        return bestVec != null ? bestVec : entity.getBoundingBox().getCenter();
    }

    public static Vec3d getPoint(Entity target) {
        if (target == null) return Vec3d.ZERO;
        Box box = target.getBoundingBox();
        double width = box.maxX - box.minX;
        double height = box.maxY - box.minY;
        double depth = box.maxZ - box.minZ;
        double baseX = box.minX + width / 2.0;
        double baseY = box.minY + height * 0.7;
        double baseZ = box.minZ + depth / 2.0;
        double time = System.currentTimeMillis() / 50.0;
        int id = target.getId();
        double offsetX = Math.sin(time + id) * (width * 0.45);
        double offsetY = Math.cos(time * 0.8 + id) * (height * 0.1);
        double offsetZ = Math.cos(time * 1.2 + id) * (depth * 0.45);
        return new Vec3d(baseX + offsetX, baseY + offsetY, baseZ + offsetZ);
    }

    public static Vec3d getPoint2(Entity target) {
        if (target == null) return Vec3d.ZERO;
        Box box = target.getBoundingBox();
        double width = box.maxX - box.minX;
        double height = box.maxY - box.minY;
        double depth = box.maxZ - box.minZ;
        double baseX = box.minX + width / 2.0;
        double baseY = box.minY + height * 0.65;
        double baseZ = box.minZ + depth / 2.0;
        double time = System.currentTimeMillis() / 65.0;
        int id = target.getId();
        double offsetX = Math.sin(time + id) * (width * 0.7);
        double offsetY = Math.cos(time * 0.8 + id) * (height * 0.4);
        double offsetZ = Math.cos(time * 1.2 + id) * (depth * 0.7);
        return new Vec3d(baseX + offsetX, baseY + offsetY, baseZ + offsetZ);
    }

    public static Vec3d getMultipoint(Entity target, double distance) {
        if (target == null || mc.player == null) return Vec3d.ZERO;
        float minMotionXZ = 0.005F;
        float maxMotionXZ = 0.015F;
        float minMotionY = 0.0015F;
        float maxMotionY = 0.015F;
        double lenghtX = target.getBoundingBox().getLengthX();
        double lenghtY = target.getBoundingBox().getLengthY();
        double lenghtZ = target.getBoundingBox().getLengthZ();
        if (rotationMotion.equals(Vec3d.ZERO)) {
            rotationMotion = new Vec3d(randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F));
        }

        if (rotationPoint.equals(Vec3d.ZERO)) {
            rotationPoint = new Vec3d(0.0, lenghtY * 0.5, 0.0);
        }

        rotationPoint = rotationPoint.add(rotationMotion);
        double safeX = (lenghtX - 0.1) / 2.0;
        double safeZ = (lenghtZ - 0.1) / 2.0;
        if (rotationPoint.x >= safeX) {
            rotationMotion = new Vec3d(-randomBest(minMotionXZ, maxMotionXZ), rotationMotion.getY(), rotationMotion.getZ());
        } else if (rotationPoint.x <= -safeX) {
            rotationMotion = new Vec3d(randomBest(minMotionXZ, maxMotionXZ), rotationMotion.getY(), rotationMotion.getZ());
        }

        if (rotationPoint.y >= lenghtY * 0.75) {
            rotationMotion = new Vec3d(rotationMotion.getX(), -randomBest(minMotionY, maxMotionY), rotationMotion.getZ());
        } else if (rotationPoint.y <= lenghtY * 0.3) {
            rotationMotion = new Vec3d(rotationMotion.getX(), randomBest(minMotionY, maxMotionY), rotationMotion.getZ());
        }

        if (rotationPoint.z >= safeZ) {
            rotationMotion = new Vec3d(rotationMotion.getX(), rotationMotion.getY(), -randomBest(minMotionXZ, maxMotionXZ));
        } else if (rotationPoint.z <= -safeZ) {
            rotationMotion = new Vec3d(rotationMotion.getX(), rotationMotion.getY(), randomBest(minMotionXZ, maxMotionXZ));
        }

        rotationPoint = rotationPoint.add(randomBest(-0.05F, 0.05F), 0.0, randomBest(-0.05F, 0.05F));
        return new Vec3d(target.getX(), target.getY(), target.getZ()).add(rotationPoint);
    }

    public static Vec3d getNearestPoint(Box box) {
        if (mc.player == null) return box.getCenter();
        Vec3d eyePos = mc.player.getEyePos();
        return new Vec3d(
                MathHelper.clamp(eyePos.x, box.minX, box.maxX),
                MathHelper.clamp(eyePos.y, box.minY, box.maxY),
                MathHelper.clamp(eyePos.z, box.minZ, box.maxZ)
        );
    }

    private static float randomBest(float min, float max) {
        return min + ThreadLocalRandom.current().nextFloat() * (max - min);
    }
}
