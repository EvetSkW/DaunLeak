/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.render.OverlayTexture
 *  net.minecraft.client.render.VertexConsumer
 *  net.minecraft.client.render.VertexConsumerProvider
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.util.math.RotationAxis
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Quaternionfc
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.ParsedCosmeticModel;
import dev.pulse.cosmetics.VersionCompat;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

public final class GeometryRenderer {
    public static void render(ParsedCosmeticModel model, CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds) {
        GeometryRenderer.render(model, entry, matrices, providers, light, gliding, swimming, sneaking, moving, timeSeconds, ParsedCosmeticModel.Vec3.ZERO, ParsedCosmeticModel.Vec3.ZERO);
    }

    public static void render(ParsedCosmeticModel model, CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds, ParsedCosmeticModel.Vec3 pixelTranslation, ParsedCosmeticModel.Vec3 localRotation) {
        GeometryRenderer.render(model, entry, matrices, providers, light, gliding, swimming, sneaking, moving, timeSeconds, pixelTranslation, localRotation, ParsedCosmeticModel.Vec3.ZERO, ParsedCosmeticModel.Vec3.ONE);
    }

    public static void render(ParsedCosmeticModel model, CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, boolean gliding, boolean swimming, boolean sneaking, boolean moving, float timeSeconds, ParsedCosmeticModel.Vec3 pixelTranslation, ParsedCosmeticModel.Vec3 localRotation, ParsedCosmeticModel.Vec3 localPivot, ParsedCosmeticModel.Vec3 localScale) {
        if (model == null || entry.textureId() == null) {
            return;
        }
        matrices.push();
        ParsedCosmeticModel.Vec3 g = model.globalRotation;
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(g.z()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(g.y()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(g.x()));
        float pixelScale = Math.max(0.001f, model.globalScale) / 16.0f;
        matrices.scale(pixelScale, -pixelScale, pixelScale);
        matrices.translate(localPivot.x(), localPivot.y(), localPivot.z());
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(localRotation.z()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(localRotation.y()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(localRotation.x()));
        matrices.scale(localScale.x(), localScale.y(), localScale.z());
        matrices.translate(-localPivot.x(), -localPivot.y(), -localPivot.z());
        matrices.translate(pixelTranslation.x(), pixelTranslation.y(), pixelTranslation.z());
        String animationName = model.chooseAnimation(gliding, swimming, sneaking, moving);
        ParsedCosmeticModel.Animation animation = animationName == null ? null : model.animations.get(animationName);
        float animationTime = animation == null ? 0.0f : timeSeconds % animation.length;
        VertexConsumer vc = providers.getBuffer(VersionCompat.entityCutoutNoCull(entry.textureId()));
        for (String root : model.roots) {
            GeometryRenderer.renderBone(model, root, matrices, vc, light, animation, animationTime);
        }
        matrices.pop();
    }

    private static void renderBone(ParsedCosmeticModel model, String name, MatrixStack matrices, VertexConsumer vc, int light, ParsedCosmeticModel.Animation animation, float time) {
        ParsedCosmeticModel.Bone bone = model.bones.get(name);
        if (bone == null || !bone.style.visible()) {
            return;
        }
        matrices.push();
        ParsedCosmeticModel.AnimatedBone animated = animation == null ? null : animation.bones.get(name);
        ParsedCosmeticModel.Vec3 animRot = animated == null ? ParsedCosmeticModel.Vec3.ZERO : animated.rotation().sample(time, ParsedCosmeticModel.Vec3.ZERO);
        ParsedCosmeticModel.Vec3 animPos = animated == null ? ParsedCosmeticModel.Vec3.ZERO : animated.position().sample(time, ParsedCosmeticModel.Vec3.ZERO);
        ParsedCosmeticModel.Vec3 animScale = animated == null ? ParsedCosmeticModel.Vec3.ONE : animated.scale().sample(time, ParsedCosmeticModel.Vec3.ONE);
        ParsedCosmeticModel.Vec3 styleOffset = bone.style.offset();
        matrices.translate(styleOffset.x() + animPos.x(), styleOffset.y() + animPos.y(), styleOffset.z() + animPos.z());
        ParsedCosmeticModel.Vec3 pivot = bone.pivot;
        ParsedCosmeticModel.Vec3 staticRot = bone.rotation.add(bone.style.rotation()).add(animRot);
        matrices.translate(pivot.x(), pivot.y(), pivot.z());
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(staticRot.z()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(staticRot.y()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(staticRot.x()));
        float bs = bone.style.scale();
        matrices.scale(bs * animScale.x(), bs * animScale.y(), bs * animScale.z());
        matrices.translate(-pivot.x(), -pivot.y(), -pivot.z());
        for (ParsedCosmeticModel.Cube cube : bone.cubes) {
            GeometryRenderer.drawCube(model, matrices, vc, cube, light, bone.style.color());
        }
        for (ParsedCosmeticModel.Bone child : model.bones.values()) {
            if (!name.equals(child.parent)) continue;
            GeometryRenderer.renderBone(model, child.name, matrices, vc, light, animation, time);
        }
        matrices.pop();
    }

    private static void drawCube(ParsedCosmeticModel model, MatrixStack matrices, VertexConsumer vc, ParsedCosmeticModel.Cube c, int light, int rgb) {
        matrices.push();
        matrices.translate(c.pivot.x(), c.pivot.y(), c.pivot.z());
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(c.rotation.z()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(c.rotation.y()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(c.rotation.x()));
        matrices.translate(-c.pivot.x(), -c.pivot.y(), -c.pivot.z());
        float inf = c.inflate;
        float x0 = c.origin.x() - inf;
        float y0 = c.origin.y() - inf;
        float z0 = c.origin.z() - inf;
        float x1 = c.origin.x() + c.size.x() + inf;
        float y1 = c.origin.y() + c.size.y() + inf;
        float z1 = c.origin.z() + c.size.z() + inf;
        Matrix4f m = matrices.peek().getPositionMatrix();
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.NORTH, vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.0f, 0.0f, -1.0f, r, g, b, light);
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.SOUTH, vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.0f, 0.0f, 1.0f, r, g, b, light);
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.WEST, vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1.0f, 0.0f, 0.0f, r, g, b, light);
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.EAST, vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1.0f, 0.0f, 0.0f, r, g, b, light);
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.UP, vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0.0f, 1.0f, 0.0f, r, g, b, light);
        GeometryRenderer.face(model, c, ParsedCosmeticModel.Side.DOWN, vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0.0f, -1.0f, 0.0f, r, g, b, light);
        matrices.pop();
    }

    private static void face(ParsedCosmeticModel model, ParsedCosmeticModel.Cube cube, ParsedCosmeticModel.Side side, VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz, int r, int g, int b, int light) {
        ParsedCosmeticModel.Face f = cube.faces.get((Object)side);
        if (f == null) {
            return;
        }
        float u0 = f.u() / model.textureWidth;
        float v0 = f.v() / model.textureHeight;
        float u1 = (f.u() + f.width()) / model.textureWidth;
        float v1 = (f.v() + f.height()) / model.textureHeight;
        GeometryRenderer.vert(vc, m, ax, ay, az, u0, v1, nx, ny, nz, r, g, b, light);
        GeometryRenderer.vert(vc, m, bx, by, bz, u1, v1, nx, ny, nz, r, g, b, light);
        GeometryRenderer.vert(vc, m, cx, cy, cz, u1, v0, nx, ny, nz, r, g, b, light);
        GeometryRenderer.vert(vc, m, dx, dy, dz, u0, v0, nx, ny, nz, r, g, b, light);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, float nx, float ny, float nz, int r, int g, int b, int light) {
        vc.vertex((Matrix4fc)m, x, y, z).color(r, g, b, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx, ny, nz);
    }

    private GeometryRenderer() {
    }
}

