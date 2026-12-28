/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.render.OverlayTexture
 *  net.minecraft.client.render.RenderLayer
 *  net.minecraft.client.render.VertexConsumer
 *  net.minecraft.client.render.command.OrderedRenderCommandQueue
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.client.util.math.MatrixStack$Entry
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
import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import dev.pulse.cosmetics.pulserender.PulseSourceModel;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import dev.pulse.cosmetics.pulserender.geo.GeoBone;
import dev.pulse.cosmetics.pulserender.geo.GeoCube;
import dev.pulse.cosmetics.pulserender.geo.GeoQuad;
import dev.pulse.cosmetics.pulserender.geo.GeoVertex;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

public final class PulseCommandGeoRenderer {
    public static boolean render(CosmeticEntry entry, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds) {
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
        RenderLayer layer = VersionCompat.entityCutoutNoCull(entry.textureId());
        for (GeoBone bone : source.model.topLevelBones) {
            PulseCommandGeoRenderer.submitBone(bone, matrices, queue, layer, light);
        }
        matrices.pop();
        return true;
    }

    private static void submitBone(GeoBone bone, MatrixStack matrices, OrderedRenderCommandQueue queue, RenderLayer layer, int light) {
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
            PulseCommandGeoRenderer.submitCube(cube, matrices, queue, layer, light);
        }
        for (GeoBone child : bone.childBones) {
            PulseCommandGeoRenderer.submitBone(child, matrices, queue, layer, light);
        }
        matrices.pop();
    }

    private static void submitCube(GeoCube cube, MatrixStack matrices, OrderedRenderCommandQueue queue, RenderLayer layer, int light) {
        matrices.push();
        GeckoRenderHelper.moveToPivot(cube, matrices);
        GeckoRenderHelper.rotate(cube, matrices);
        GeckoRenderHelper.moveBackFromPivot(cube, matrices);
        queue.submitCustom(matrices, layer, (entry, consumer) -> PulseCommandGeoRenderer.emitCube(cube, entry, consumer, light));
        matrices.pop();
    }

    private static void emitCube(GeoCube cube, MatrixStack.Entry entry, VertexConsumer consumer, int light) {
        Matrix4f positionMatrix = entry.getPositionMatrix();
        Matrix3f normalMatrix = entry.getNormalMatrix();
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
                consumer.vertex((Matrix4fc)positionMatrix, vertex.position.getX(), vertex.position.getY(), vertex.position.getZ()).color(255, 255, 255, 255).texture(vertex.textureU, vertex.textureV).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx, ny, nz);
            }
        }
    }

    private PulseCommandGeoRenderer() {
    }
}

