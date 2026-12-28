/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.render.OverlayTexture
 *  net.minecraft.client.render.VertexConsumer
 *  net.minecraft.client.render.VertexConsumerProvider
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.util.math.RotationAxis
 *  org.joml.Matrix3f
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Quaternionfc
 *  org.joml.Vector3f
 */
package dev.pulse.cosmetics.pulserender;

import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.VersionCompat;
import dev.pulse.cosmetics.pulserender.GeckoRenderHelper;
import dev.pulse.cosmetics.pulserender.PulseSourceModel;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import dev.pulse.cosmetics.pulserender.geo.GeoBone;
import dev.pulse.cosmetics.pulserender.geo.GeoCube;
import dev.pulse.cosmetics.pulserender.geo.GeoQuad;
import dev.pulse.cosmetics.pulserender.geo.GeoVertex;
import java.util.Map;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

public final class PulseGeoRenderer {
    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean render(CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds) {
        PulseSourceModel.AnimationData animation;
        PulseSourceModel source = PulseSourceModelLoader.get(entry);
        if (source == null || entry.textureId() == null) {
            return false;
        }
        source.resetBones();
        String animationName = source.chooseAnimation(gliding, swimming, sneaking, moving);
        if (animationName != null && (animation = source.animations.get(animationName)) != null) {
            PulseGeoRenderer.applyAnimation(source, animation, timeSeconds);
        }
        matrices.push();
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(180.0f));
        matrices.translate(source.x, source.y, source.z);
        if (source.yaw != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(source.yaw));
        }
        if (source.pitch != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(source.pitch));
        }
        if (source.roll != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(source.roll));
        }
        matrices.scale(source.scale, source.scale, source.scale);
        VertexConsumer consumer = providers.getBuffer(VersionCompat.entityCutoutNoCull(entry.textureId()));
        try {
            for (GeoBone bone : source.model.topLevelBones) {
                PulseGeoRenderer.renderBone(bone, matrices, consumer, light, OverlayTexture.DEFAULT_UV);
            }
        }
        finally {
            matrices.pop();
        }
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean renderPet(CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds) {
        PulseSourceModel.AnimationData animation;
        PulseSourceModel source = PulseSourceModelLoader.get(entry);
        if (source == null || entry.textureId() == null) {
            return false;
        }
        source.resetBones();
        String animationName = source.chooseAnimation(gliding, swimming, sneaking, moving);
        if (animationName != null && (animation = source.animations.get(animationName)) != null) {
            PulseGeoRenderer.applyAnimation(source, animation, timeSeconds);
        }
        matrices.push();
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(180.0f));
        if (source.yaw != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(source.yaw));
        }
        if (source.pitch != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(source.pitch));
        }
        if (source.roll != 0.0f) {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(source.roll));
        }
        matrices.scale(source.scale, source.scale, source.scale);
        if (!source.model.topLevelBones.isEmpty()) {
            GeoBone root = source.model.topLevelBones.get(0);
            float px = root.getPivotX() / 16.0f;
            float py = root.getPivotY() / 16.0f;
            float pz = root.getPivotZ() / 16.0f;
            matrices.translate(px, py, pz);
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(180.0f));
            matrices.scale(1.0f, -1.0f, 1.0f);
            matrices.translate(-px, -py, -pz);
        } else {
            matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(180.0f));
            matrices.scale(1.0f, -1.0f, 1.0f);
        }
        VertexConsumer consumer = providers.getBuffer(VersionCompat.entityCutoutNoCull(entry.textureId()));
        try {
            for (GeoBone bone : source.model.topLevelBones) {
                PulseGeoRenderer.renderBone(bone, matrices, consumer, light, OverlayTexture.DEFAULT_UV);
            }
        }
        finally {
            matrices.pop();
        }
        return true;
    }

    static void applyAnimation(PulseSourceModel source, PulseSourceModel.AnimationData animation, float timeSeconds) {
        float t = animation.loop ? timeSeconds % animation.length : Math.min(timeSeconds, animation.length);
        for (Map.Entry<String, PulseSourceModel.BoneAnimationData> entry : animation.bones.entrySet()) {
            float[] v;
            GeoBone bone = source.findBone(entry.getKey());
            if (bone == null) continue;
            float[] base = source.initialBoneTransforms.get(entry.getKey());
            if (base == null) {
                base = new float[]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f};
            }
            PulseSourceModel.BoneAnimationData data = entry.getValue();
            if (!data.rotation.isEmpty()) {
                v = data.rotation.sample(t, new float[]{0.0f, 0.0f, 0.0f});
                bone.setRotationX(base[0] + (float)Math.toRadians(-v[0]));
                bone.setRotationY(base[1] + (float)Math.toRadians(-v[1]));
                bone.setRotationZ(base[2] + (float)Math.toRadians(v[2]));
            }
            if (!data.position.isEmpty()) {
                v = data.position.sample(t, new float[]{0.0f, 0.0f, 0.0f});
                bone.setPositionX(base[3] + v[0]);
                bone.setPositionY(base[4] + v[1]);
                bone.setPositionZ(base[5] + v[2]);
            }
            if (data.scale.isEmpty()) continue;
            v = data.scale.sample(t, new float[]{1.0f, 1.0f, 1.0f});
            bone.setScaleX(base[6] * v[0]);
            bone.setScaleY(base[7] * v[1]);
            bone.setScaleZ(base[8] * v[2]);
        }
    }

    private static void renderBone(GeoBone bone, MatrixStack matrices, VertexConsumer consumer, int light, int overlay) {
        if (bone.isHidden) {
            return;
        }
        matrices.push();
        GeckoRenderHelper.translate(bone, matrices);
        GeckoRenderHelper.moveToPivot(bone, matrices);
        GeckoRenderHelper.rotate(bone, matrices);
        GeckoRenderHelper.scale(bone, matrices);
        GeckoRenderHelper.moveBackFromPivot(bone, matrices);
        for (GeoCube cube : bone.childCubes) {
            PulseGeoRenderer.renderCube(cube, matrices, consumer, light, overlay);
        }
        for (GeoBone child : bone.childBones) {
            PulseGeoRenderer.renderBone(child, matrices, consumer, light, overlay);
        }
        matrices.pop();
    }

    private static void renderCube(GeoCube cube, MatrixStack matrices, VertexConsumer consumer, int light, int overlay) {
        matrices.push();
        GeckoRenderHelper.moveToPivot(cube, matrices);
        GeckoRenderHelper.rotate(cube, matrices);
        GeckoRenderHelper.moveBackFromPivot(cube, matrices);
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        Matrix3f normalMatrix = matrices.peek().getNormalMatrix();
        for (GeoQuad quad : cube.quads) {
            if (quad == null) continue;
            Vector3f normal = new Vector3f(quad.normal.getX(), quad.normal.getY(), quad.normal.getZ());
            normalMatrix.transform(normal);
            float nx = normal.x();
            float ny = normal.y();
            float nz = normal.z();
            if ((cube.size.getY() == 0.0f || cube.size.getZ() == 0.0f) && nx < 0.0f) {
                nx = -nx;
            }
            if ((cube.size.getX() == 0.0f || cube.size.getZ() == 0.0f) && ny < 0.0f) {
                ny = -ny;
            }
            if ((cube.size.getX() == 0.0f || cube.size.getY() == 0.0f) && nz < 0.0f) {
                nz = -nz;
            }
            for (GeoVertex vertex : quad.vertices) {
                consumer.vertex((Matrix4fc)positionMatrix, vertex.position.getX(), vertex.position.getY(), vertex.position.getZ()).color(255, 255, 255, 255).texture(vertex.textureU, vertex.textureV).overlay(overlay).light(light).normal(nx, ny, nz);
            }
        }
        matrices.pop();
    }

    private PulseGeoRenderer() {
    }
}

