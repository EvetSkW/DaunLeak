package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BestPoint implements IMinecraft {
    private static Vec3 rotationPoint = Vec3.ZERO;
    private static Vec3 rotationMotion = Vec3.ZERO;

    public static Vec3 getRotationPoint() {
        return rotationPoint;
    }

    public static Vec3 getNearestPoint(Entity entity) {
        if (entity == null || mc.player == null) return Vec3.ZERO;
        AABB box = entity.getBoundingBox();
        double step = 0.1;
        Vec3 bestVec = null;
        double closestDistance = Double.MAX_VALUE;

        for (double x = box.minX; x <= box.maxX; x += step) {
            for (double y = box.minY; y <= box.maxY; y += step) {
                for (double z = box.minZ; z <= box.maxZ; z += step) {
                    Vec3 sample = new Vec3(x, y, z);
                    double dist = mc.player.getEyePosition().distanceTo(sample);
                    if (dist < closestDistance) {
                        closestDistance = dist;
                        bestVec = sample;
                    }
                }
            }
        }

        return bestVec != null ? bestVec : entity.getBoundingBox().getCenter();
    }

    public static Vec3 getPoint(Entity target) {
        if (target == null) return Vec3.ZERO;
        AABB box = target.getBoundingBox();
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
        return new Vec3(baseX + offsetX, baseY + offsetY, baseZ + offsetZ);
    }

    public static Vec3 getPoint2(Entity target) {
        if (target == null) return Vec3.ZERO;
        AABB box = target.getBoundingBox();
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
        return new Vec3(baseX + offsetX, baseY + offsetY, baseZ + offsetZ);
    }

    public static Vec3 getMultipoint(Entity target, double distance) {
        if (target == null || mc.player == null) return Vec3.ZERO;
        float minMotionXZ = 0.005F;
        float maxMotionXZ = 0.015F;
        float minMotionY = 0.0015F;
        float maxMotionY = 0.015F;
        double lenghtX = target.getBoundingBox().getXsize();
        double lenghtY = target.getBoundingBox().getYsize();
        double lenghtZ = target.getBoundingBox().getZsize();
        if (rotationMotion.equals(Vec3.ZERO)) {
            rotationMotion = new Vec3(randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F));
        }

        if (rotationPoint.equals(Vec3.ZERO)) {
            rotationPoint = new Vec3(0.0, lenghtY * 0.5, 0.0);
        }

        rotationPoint = rotationPoint.add(rotationMotion);
        double safeX = (lenghtX - 0.1) / 2.0;
        double safeZ = (lenghtZ - 0.1) / 2.0;
        if (rotationPoint.x >= safeX) {
            rotationMotion = new Vec3(-randomBest(minMotionXZ, maxMotionXZ), rotationMotion.y(), rotationMotion.z());
        } else if (rotationPoint.x <= -safeX) {
            rotationMotion = new Vec3(randomBest(minMotionXZ, maxMotionXZ), rotationMotion.y(), rotationMotion.z());
        }

        if (rotationPoint.y >= lenghtY * 0.75) {
            rotationMotion = new Vec3(rotationMotion.x(), -randomBest(minMotionY, maxMotionY), rotationMotion.z());
        } else if (rotationPoint.y <= lenghtY * 0.3) {
            rotationMotion = new Vec3(rotationMotion.x(), randomBest(minMotionY, maxMotionY), rotationMotion.z());
        }

        if (rotationPoint.z >= safeZ) {
            rotationMotion = new Vec3(rotationMotion.x(), rotationMotion.y(), -randomBest(minMotionXZ, maxMotionXZ));
        } else if (rotationPoint.z <= -safeZ) {
            rotationMotion = new Vec3(rotationMotion.x(), rotationMotion.y(), randomBest(minMotionXZ, maxMotionXZ));
        }

        rotationPoint = rotationPoint.add(randomBest(-0.05F, 0.05F), 0.0, randomBest(-0.05F, 0.05F));
        return new Vec3(target.getX(), target.getY(), target.getZ()).add(rotationPoint);
    }

    public static Vec3 getNearestPoint(AABB box) {
        if (mc.player == null) return box.getCenter();
        Vec3 eyePos = mc.player.getEyePosition();
        return new Vec3(
                Mth.clamp(eyePos.x, box.minX, box.maxX),
                Mth.clamp(eyePos.y, box.minY, box.maxY),
                Mth.clamp(eyePos.z, box.minZ, box.maxZ)
        );
    }

    private static float randomBest(float min, float max) {
        return min + ThreadLocalRandom.current().nextFloat() * (max - min);
    }
}
