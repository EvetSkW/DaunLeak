/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.render.OverlayTexture
 *  net.minecraft.client.render.VertexConsumer
 *  net.minecraft.client.render.command.OrderedRenderCommandQueue
 *  net.minecraft.client.render.entity.state.PlayerEntityRenderState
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
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

public final class PulseCommandCapeRenderer {
    public static void render(CosmeticEntry cosmetic, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float timeSeconds, PlayerEntityRenderState state) {
        if (cosmetic == null || cosmetic.textureId() == null) {
            return;
        }
        matrices.push();
        PlayerCapeStateAccessor capeState = (PlayerCapeStateAccessor)state;
        matrices.translate(0.0, 0.0, 0.125);
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_X.rotationDegrees(6.0f + capeState.pulsecosmetics$capeLean() / 2.0f + capeState.pulsecosmetics$capeFlap()));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(capeState.pulsecosmetics$capeLean2() / 2.0f));
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - capeState.pulsecosmetics$capeLean2() / 2.0f));
        Uv uv = PulseCommandCapeRenderer.frameUv(cosmetic, timeSeconds);
        queue.submitCustom(matrices, VersionCompat.entityCutoutNoCull(cosmetic.textureId()), (entry, consumer) -> PulseCommandCapeRenderer.emit(consumer, entry.getPositionMatrix(), uv, light));
        matrices.pop();
    }

    private static void emit(VertexConsumer vc, Matrix4f m, Uv uv, int light) {
        float halfW = 0.3125f;
        float height = 1.0f;
        float inner = 0.0f;
        float outer = 0.0625f;
        PulseCommandCapeRenderer.quad(vc, m, -halfW, 0.0f, outer, halfW, 0.0f, outer, halfW, height, outer, -halfW, height, outer, uv.u1, uv.v0, uv.u0, uv.v1, 0.0f, 0.0f, 1.0f, light);
        PulseCommandCapeRenderer.quad(vc, m, halfW, 0.0f, inner, -halfW, 0.0f, inner, -halfW, height, inner, halfW, height, inner, uv.u1, uv.v0, uv.u0, uv.v1, 0.0f, 0.0f, -1.0f, light);
        PulseCommandCapeRenderer.quad(vc, m, -halfW, 0.0f, inner, -halfW, 0.0f, outer, -halfW, height, outer, -halfW, height, inner, uv.u0, uv.v0, uv.u0 + 4.8828125E-4f, uv.v1, -1.0f, 0.0f, 0.0f, light);
        PulseCommandCapeRenderer.quad(vc, m, halfW, 0.0f, outer, halfW, 0.0f, inner, halfW, height, inner, halfW, height, outer, uv.u1, uv.v0, uv.u1 - 4.8828125E-4f, uv.v1, 1.0f, 0.0f, 0.0f, light);
        float du = uv.u1 - uv.u0;
        float dv = uv.v1 - uv.v0;
        PulseCommandCapeRenderer.quad(vc, m, -halfW, 0.0f, inner, halfW, 0.0f, inner, halfW, 0.0f, outer, -halfW, 0.0f, outer, uv.u0 + du * 0.1f, uv.v0 + dv * 0.04f, uv.u1 - du * 0.1f, uv.v0 + dv * 0.12f, 0.0f, -1.0f, 0.0f, light);
        PulseCommandCapeRenderer.quad(vc, m, -halfW, height, outer, halfW, height, outer, halfW, height, inner, -halfW, height, inner, uv.u0 + du * 0.1f, uv.v1 - dv * 0.12f, uv.u1 - du * 0.1f, uv.v1 - dv * 0.04f, 0.0f, 1.0f, 0.0f, light);
    }

    private static Uv frameUv(CosmeticEntry entry, float time) {
        if (entry.frameCount() > 1 && entry.frameHeight() > 0 && entry.textureHeight() > 0) {
            float frameSeconds = (float)Math.max(1, entry.frameTime()) / 20.0f;
            int frame = (int)(time / frameSeconds) % entry.frameCount();
            return new Uv(0.0f, (float)(frame * entry.frameHeight()) / (float)entry.textureHeight(), Math.min(1.0f, (float)entry.frameWidth() / (float)Math.max(1, entry.textureWidth())), (float)((frame + 1) * entry.frameHeight()) / (float)entry.textureHeight());
        }
        if (entry.textureWidth() > 0 && entry.textureHeight() > 0 && Math.abs((float)entry.textureWidth() / (float)entry.textureHeight() - 2.0f) < 0.25f) {
            return new Uv(0.015625f, 0.03125f, 0.171875f, 0.53125f);
        }
        return new Uv(0.0f, 0.0f, 1.0f, 1.0f);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light) {
        PulseCommandCapeRenderer.vertex(vc, m, ax, ay, az, u0, v0, nx, ny, nz, light);
        PulseCommandCapeRenderer.vertex(vc, m, bx, by, bz, u1, v0, nx, ny, nz, light);
        PulseCommandCapeRenderer.vertex(vc, m, cx, cy, cz, u1, v1, nx, ny, nz, light);
        PulseCommandCapeRenderer.vertex(vc, m, dx, dy, dz, u0, v1, nx, ny, nz, light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
        vc.vertex((Matrix4fc)m, x, y, z).color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx, ny, nz);
    }

    private PulseCommandCapeRenderer() {
    }

    private record Uv(float u0, float v0, float u1, float v1) {
    }
}

