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
import dev.pulse.cosmetics.VersionCompat;
import dev.pulse.cosmetics.mixin.PlayerCapeStateAccessor;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

public final class CapeRenderer {
    public static void render(CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, float timeSeconds, Object state) {
        if (entry == null || entry.textureId() == null) {
            return;
        }
        matrices.push();
        CapeRenderer.applyVanillaPhysics(matrices, state);
        CapeRenderer.renderPrism(entry, matrices, providers, light, timeSeconds);
        matrices.pop();
    }

    private static void renderPrism(CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, float timeSeconds) {
        float halfW = 0.3125f;
        float height = 1.0f;
        float thickness = 0.0625f;
        float zInner = 0.0f;
        float zOuter = 0.0625f;
        Uv uv = CapeRenderer.frameUv(entry, timeSeconds);
        VertexConsumer vc = providers.getBuffer(VersionCompat.entityCutoutNoCull(entry.textureId()));
        Matrix4f m = matrices.peek().getPositionMatrix();
        CapeRenderer.quad(vc, m, -0.3125f, 0.0f, 0.0625f, 0.3125f, 0.0f, 0.0625f, 0.3125f, 1.0f, 0.0625f, -0.3125f, 1.0f, 0.0625f, uv.u1, uv.v0, uv.u0, uv.v1, 0.0f, 0.0f, 1.0f, light);
        CapeRenderer.quad(vc, m, 0.3125f, 0.0f, 0.0f, -0.3125f, 0.0f, 0.0f, -0.3125f, 1.0f, 0.0f, 0.3125f, 1.0f, 0.0f, uv.u1, uv.v0, uv.u0, uv.v1, 0.0f, 0.0f, -1.0f, light);
        CapeRenderer.edgeQuad(vc, m, -0.3125f, 0.0f, 0.0f, -0.3125f, 0.0f, 0.0625f, -0.3125f, 1.0f, 0.0625f, -0.3125f, 1.0f, 0.0f, uv.u0, uv.v0, uv.u0, uv.v1, -1.0f, 0.0f, 0.0f, light);
        CapeRenderer.edgeQuad(vc, m, 0.3125f, 0.0f, 0.0625f, 0.3125f, 0.0f, 0.0f, 0.3125f, 1.0f, 0.0f, 0.3125f, 1.0f, 0.0625f, uv.u1, uv.v0, uv.u1, uv.v1, 1.0f, 0.0f, 0.0f, light);
        CapeRenderer.capQuad(vc, m, -0.3125f, 0.0f, 0.0f, 0.3125f, 0.0f, 0.0f, 0.3125f, 0.0f, 0.0625f, -0.3125f, 0.0f, 0.0625f, uv, true, 0.0f, -1.0f, 0.0f, light);
        CapeRenderer.capQuad(vc, m, -0.3125f, 1.0f, 0.0625f, 0.3125f, 1.0f, 0.0625f, 0.3125f, 1.0f, 0.0f, -0.3125f, 1.0f, 0.0f, uv, false, 0.0f, 1.0f, 0.0f, light);
    }

    public static void applyVanillaPhysics(MatrixStack matrices, Object state) {
        PlayerCapeStateAccessor cape = (PlayerCapeStateAccessor)state;
        CapeRenderer.applyCapePhysics(matrices, cape.pulsecosmetics$capeFlap(), cape.pulsecosmetics$capeLean(), cape.pulsecosmetics$capeLean2());
    }

    private static void applyCapePhysics(MatrixStack matrices, float flap, float lean, float lean2) {
        matrices.translate(0.0, 0.0, 0.125);
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(6.0f + lean / 2.0f + flap));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(lean2 / 2.0f));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - lean2 / 2.0f));
    }

    public static void render(CosmeticEntry entry, MatrixStack matrices, VertexConsumerProvider providers, int light, float timeSeconds, float limbAngle, float limbDistance, boolean sneaking, boolean gliding) {
        if (entry == null || entry.textureId() == null) {
            return;
        }
        float movement = Math.min(1.0f, Math.abs(limbDistance));
        matrices.push();
        CapeRenderer.applyCapePhysics(matrices, movement * 26.0f, 0.0f, (float)Math.sin(limbAngle) * movement * 10.0f);
        CapeRenderer.renderPrism(entry, matrices, providers, light, timeSeconds);
        matrices.pop();
    }

    private static Uv frameUv(CosmeticEntry entry, float timeSeconds) {
        float v1;
        float v0;
        float u1;
        float u0;
        if (entry.frameCount() > 1 && entry.frameHeight() > 0 && entry.textureHeight() > 0) {
            float secondsPerFrame = (float)Math.max(1, entry.frameTime()) / 20.0f;
            int frame = (int)(timeSeconds / secondsPerFrame) % entry.frameCount();
            u0 = 0.0f;
            u1 = Math.min(1.0f, (float)entry.frameWidth() / (float)Math.max(1, entry.textureWidth()));
            v0 = (float)(frame * entry.frameHeight()) / (float)entry.textureHeight();
            v1 = (float)((frame + 1) * entry.frameHeight()) / (float)entry.textureHeight();
        } else if (entry.textureWidth() > 0 && entry.textureHeight() > 0 && Math.abs((float)entry.textureWidth() / (float)entry.textureHeight() - 2.0f) < 0.25f) {
            u0 = 0.015625f;
            v0 = 0.03125f;
            u1 = 0.171875f;
            v1 = 0.53125f;
        } else {
            u0 = 0.0f;
            v0 = 0.0f;
            u1 = 1.0f;
            v1 = 1.0f;
        }
        return new Uv(u0, v0, u1, v1);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float uLeft, float vTop, float uRight, float vBottom, float nx, float ny, float nz, int light) {
        CapeRenderer.vert(vc, m, ax, ay, az, uLeft, vTop, nx, ny, nz, light);
        CapeRenderer.vert(vc, m, bx, by, bz, uRight, vTop, nx, ny, nz, light);
        CapeRenderer.vert(vc, m, cx, cy, cz, uRight, vBottom, nx, ny, nz, light);
        CapeRenderer.vert(vc, m, dx, dy, dz, uLeft, vBottom, nx, ny, nz, light);
    }

    private static void capQuad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, Uv uv, boolean top, float nx, float ny, float nz, int light) {
        float v1;
        float v0;
        float du = uv.u1 - uv.u0;
        float dv = uv.v1 - uv.v0;
        float u0 = uv.u0 + du * 0.1f;
        float u1 = uv.u1 - du * 0.1f;
        if (top) {
            v0 = uv.v0 + dv * 0.04f;
            v1 = uv.v0 + dv * 0.12f;
        } else {
            v0 = uv.v1 - dv * 0.12f;
            v1 = uv.v1 - dv * 0.04f;
        }
        CapeRenderer.quad(vc, m, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, u0, v0, u1, v1, nx, ny, nz, light);
    }

    private static void edgeQuad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light) {
        float du = Math.max(4.8828125E-4f, Math.abs(u1 - u0));
        float dv = Math.max(4.8828125E-4f, Math.abs(v1 - v0));
        float uu1 = u0 == u1 ? u0 + du : u1;
        float vv1 = v0 == v1 ? v0 + dv : v1;
        CapeRenderer.quad(vc, m, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, u0, v0, uu1, vv1, nx, ny, nz, light);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
        vc.vertex((Matrix4fc)m, x, y, z).color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx, ny, nz);
    }

    private CapeRenderer() {
    }

    private record Uv(float u0, float v0, float u1, float v1) {
    }
}

