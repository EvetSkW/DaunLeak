package daunleak.base.utils.other;

import org.joml.Vector4f;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.render.RenderUtil;
import lombok.experimental.UtilityClass;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.*;

import java.lang.Math;

import static java.lang.Math.hypot;
import static java.lang.Math.toDegrees;
import static net.minecraft.util.Mth.wrapDegrees;

@UtilityClass
public class Projection implements IMinecraft {

    private static final double NEAR_PLANE = 0.05;

    public Vec3 worldSpaceToScreenSpace(Vec3 pos) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return Vec3.ZERO;

        int displayHeight = mc.getWindow().getHeight();

        int[] viewport = {0, 0, mc.getWindow().getWidth(), displayHeight};
        Vector3f target = new Vector3f();

        double deltaX = pos.x - camera.position().x;
        double deltaY = pos.y - camera.position().y;
        double deltaZ = pos.z - camera.position().z;

        Vector4f transformedCoordinates = new Vector4f((float) deltaX, (float) deltaY, (float) deltaZ, 1.0F);
        transformedCoordinates.mul(RenderUtil.Render3D.lastWorldSpaceMatrix);

        Matrix4f matrixProj = new Matrix4f(RenderUtil.Render3D.lastProjMat);
        Matrix4f matrixModel = new Matrix4f(RenderUtil.Render3D.lastModMat);

        matrixProj.mul(matrixModel).project(transformedCoordinates.x(), transformedCoordinates.y(), transformedCoordinates.z(), viewport, target);

        return new Vec3(
                target.x / 2.0,
                (displayHeight - target.y) / 2.0,
                target.z
        );
    }

    private Matrix4d toMatrix4d(Matrix4f mat) {
        Matrix4d result = new Matrix4d();
        result.m00(mat.m00()).m01(mat.m01()).m02(mat.m02()).m03(mat.m03());
        result.m10(mat.m10()).m11(mat.m11()).m12(mat.m12()).m13(mat.m13());
        result.m20(mat.m20()).m21(mat.m21()).m22(mat.m22()).m23(mat.m23());
        result.m30(mat.m30()).m31(mat.m31()).m32(mat.m32()).m33(mat.m33());
        return result;
    }

    private double getViewZ(Vec3 pos, Vec3 cameraPos) {
        double deltaX = pos.x - cameraPos.x;
        double deltaY = pos.y - cameraPos.y;
        double deltaZ = pos.z - cameraPos.z;

        Matrix4d worldSpace = toMatrix4d(RenderUtil.Render3D.lastWorldSpaceMatrix);
        Vector4d view = new Vector4d(deltaX, deltaY, deltaZ, 1.0);
        worldSpace.transform(view);

        return -view.z;
    }

    private ClipResult worldSpaceToClipSpaceDouble(Vec3 pos, Vec3 cameraPos) {
        double deltaX = pos.x - cameraPos.x;
        double deltaY = pos.y - cameraPos.y;
        double deltaZ = pos.z - cameraPos.z;

        Matrix4d worldSpace = toMatrix4d(RenderUtil.Render3D.lastWorldSpaceMatrix);
        Vector4d view = new Vector4d(deltaX, deltaY, deltaZ, 1.0);
        worldSpace.transform(view);

        Matrix4d proj = toMatrix4d(RenderUtil.Render3D.lastProjMat);
        Matrix4d model = toMatrix4d(RenderUtil.Render3D.lastModMat);
        Matrix4d combined = new Matrix4d(proj).mul(model);

        double clipX = combined.m00() * view.x + combined.m10() * view.y + combined.m20() * view.z + combined.m30() * view.w;
        double clipY = combined.m01() * view.x + combined.m11() * view.y + combined.m21() * view.z + combined.m31() * view.w;
        double clipZ = combined.m02() * view.x + combined.m12() * view.y + combined.m22() * view.z + combined.m32() * view.w;
        double clipW = combined.m03() * view.x + combined.m13() * view.y + combined.m23() * view.z + combined.m33() * view.w;

        return new ClipResult(clipX, clipY, clipZ, clipW, -view.z);
    }

    private Vec3 clipToScreenDouble(ClipResult clip, int[] viewport, int displayHeight, double scale) {
        double w = clip.w;
        if (Math.abs(w) < 1e-14) {
            return new Vec3(viewport[2] / scale / 2.0, displayHeight / scale / 2.0, 0);
        }

        double invW = 1.0 / w;
        double ndcX = clip.x * invW;
        double ndcY = clip.y * invW;
        double ndcZ = clip.z * invW;

        double screenX = (ndcX * 0.5 + 0.5) * viewport[2] / scale;
        double screenY = (displayHeight - (ndcY * 0.5 + 0.5) * viewport[3]) / scale;
        double screenZ = ndcZ * 0.5 + 0.5;

        return new Vec3(screenX, screenY, w > 0 ? screenZ : -1);
    }

    public static double getDistanceToGround() {
        if (mc.player == null || mc.level == null) return 256;
        for (double y = mc.player.getY(); y > 0; y -= 0.1) {
            if (!mc.level.getBlockState(mc.player.blockPosition().below((int) ((mc.player.getY() - y) + 1))).isAir()) {
                return mc.player.getY() - y;
            }
        }
        return 256;
    }

    public Vec3 interpolate(Entity entity) {
        float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return entity.getPosition(tickDelta);
    }

    public Vec3 interpolate(Entity entity, float tickDelta) {
        return entity.getPosition(tickDelta);
    }

    public Vector4d getVector4D(Entity ent) {
        return getVector4D(ent, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }

    public Vector4d getVector4D(Entity ent, float tickDelta) {
        if (ent == null) return null;
        Vec3 interp = ent.getPosition(tickDelta);
        Vec3 entityPos = ent.position();
        AABB box = ent.getBoundingBox().move(interp.subtract(entityPos));
        return getVector4D(box);
    }

    public Vector4d getVector4D(AABB box) {
        if (box == null) return null;
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return null;

        Vec3 cameraPos = camera.position();
        Vec3 boxCenter = box.getCenter();

        double centerViewZ = getViewZ(boxCenter, cameraPos);
        if (centerViewZ < -5.0) {
            return null;
        }

        int displayHeight = mc.getWindow().getHeight();
        int[] viewport = {0, 0, mc.getWindow().getWidth(), displayHeight};
        double scale = 2.0;

        double screenW = mc.getWindow().getWidth() / 2.0;
        double screenH = mc.getWindow().getHeight() / 2.0;

        Vec3[] corners = new Vec3[]{
                new Vec3(box.minX, box.minY, box.minZ),
                new Vec3(box.minX, box.minY, box.maxZ),
                new Vec3(box.maxX, box.minY, box.minZ),
                new Vec3(box.maxX, box.minY, box.maxZ),
                new Vec3(box.minX, box.maxY, box.minZ),
                new Vec3(box.minX, box.maxY, box.maxZ),
                new Vec3(box.maxX, box.maxY, box.minZ),
                new Vec3(box.maxX, box.maxY, box.maxZ)
        };

        int[][] edges = {
                {0, 1}, {0, 2}, {1, 3}, {2, 3},
                {4, 5}, {4, 6}, {5, 7}, {6, 7},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };

        ClipResult[] clipResults = new ClipResult[8];
        for (int i = 0; i < 8; i++) {
            clipResults[i] = worldSpaceToClipSpaceDouble(corners[i], cameraPos);
            if (clipResults[i] == null) return null;
        }

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;

        int visibleCount = 0;

        for (int i = 0; i < 8; i++) {
            ClipResult clip = clipResults[i];
            if (clip.viewZ > NEAR_PLANE) {
                visibleCount++;
                Vec3 screen = clipToScreenDouble(clip, viewport, displayHeight, scale);
                double px = clampScreenX(screen.x, screenW);
                double py = clampScreenY(screen.y, screenH);

                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }

        for (int[] edge : edges) {
            ClipResult c0 = clipResults[edge[0]];
            ClipResult c1 = clipResults[edge[1]];

            boolean v0 = c0.viewZ > NEAR_PLANE;
            boolean v1 = c1.viewZ > NEAR_PLANE;

            if (v0 != v1) {
                double denom = c1.viewZ - c0.viewZ;
                if (Math.abs(denom) < 1e-14) continue;

                double t = (NEAR_PLANE - c0.viewZ) / denom;
                t = Math.max(0.0, Math.min(1.0, t));

                ClipResult clipped = new ClipResult(
                        c0.x + t * (c1.x - c0.x),
                        c0.y + t * (c1.y - c0.y),
                        c0.z + t * (c1.z - c0.z),
                        c0.w + t * (c1.w - c0.w),
                        NEAR_PLANE
                );

                Vec3 screen = clipToScreenDouble(clipped, viewport, displayHeight, scale);
                double px = clampScreenX(screen.x, screenW);
                double py = clampScreenY(screen.y, screenH);

                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }

        if (visibleCount == 0 && minX == Double.MAX_VALUE) {
            return null;
        }

        if (maxX <= minX || maxY <= minY) return null;

        minX = Math.max(-screenW, minX);
        minY = Math.max(-screenH, minY);
        maxX = Math.min(screenW * 2, maxX);
        maxY = Math.min(screenH * 2, maxY);

        return new Vector4d(minX, minY, maxX, maxY);
    }

    private double clampScreenX(double x, double screenW) {
        return Math.max(-screenW * 2, Math.min(screenW * 3, x));
    }

    private double clampScreenY(double y, double screenH) {
        return Math.max(-screenH * 2, Math.min(screenH * 3, y));
    }

    private boolean isPointInFrontDouble(Vec3 point, Vec3 cameraPos, Camera camera) {
        double toPointX = point.x - cameraPos.x;
        double toPointY = point.y - cameraPos.y;
        double toPointZ = point.z - cameraPos.z;

        double yaw = camera.yRot();
        double pitch = camera.xRot();

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);

        double cosPitch = Math.cos(pitchRad);
        double lookX = -Math.sin(yawRad) * cosPitch;
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * cosPitch;

        double dot = lookX * toPointX + lookY * toPointY + lookZ * toPointZ;

        return dot > -10.0;
    }

    public boolean canSee(Vec3 vec3d) {
        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null) return false;
        Vec2 angle = fromVec3d(vec3d.subtract(camera.position()));
        return (Math.abs(Mth.wrapDegrees(angle.x - camera.yRot())) < 90 &&
                Math.abs(Mth.wrapDegrees(angle.y - camera.xRot())) < 60) ||
                canSee(new AABB(BlockPos.containing(vec3d)));
    }
    public Vec2 fromVec3d(Vec3 vector) {
        return new Vec2((float) wrapDegrees(toDegrees(Math.atan2(vector.z, vector.x)) - 90), (float) wrapDegrees(toDegrees(-Math.atan2(vector.y, hypot(vector.x, vector.z)))));
    }
    public boolean canSee(AABB box) {
        if (box == null || mc.gameRenderer == null) return false;

        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) return false;

        Vec3 cameraPos = camera.position();

        Matrix4f viewMatrix = new Matrix4f().rotation(camera.rotation());
        Matrix4f projectionMatrix = daunleak.base.utils.render.RenderProjections.withFov(mc, mc.options.fov().get().floatValue());

        Frustum frustum = new Frustum(viewMatrix, projectionMatrix);
        frustum.prepare(cameraPos.x, cameraPos.y, cameraPos.z);

        return frustum.isVisible(box);
    }

    public boolean cantSee(Vector4d vec) {
        if (vec == null) return true;

        double screenWidth  = mc.getWindow().getWidth()  / 2.0;
        double screenHeight = mc.getWindow().getHeight() / 2.0;

        if (Double.isNaN(vec.x) || Double.isNaN(vec.y) || Double.isNaN(vec.z) || Double.isNaN(vec.w)) return true;
        if (Double.isInfinite(vec.x) || Double.isInfinite(vec.y) || Double.isInfinite(vec.z) || Double.isInfinite(vec.w)) return true;

        if (vec.z < -screenWidth || vec.x > screenWidth * 2) return true;
        if (vec.w < -screenHeight || vec.y > screenHeight * 2) return true;

        return false;
    }

    public double centerX(Vector4d vec) {
        return vec.x + (vec.z - vec.x) / 2;
    }

    public boolean isInFrontOfCamera(Vec3 worldPos) {
        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) return false;

        return isPointInFrontDouble(worldPos, camera.position(), camera);
    }

    private record ClipResult(double x, double y, double z, double w, double viewZ) {}
}
