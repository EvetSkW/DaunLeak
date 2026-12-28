/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.renderer.OverlayTexture
 *  net.minecraft.client.renderer.VertexConsumer
 *  net.minecraft.client.renderer.command.OrderedRenderCommandQueue
 *  net.minecraft.client.renderer.entity.state.PlayerEntityRenderState
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.util.RotationAxis
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Quaternionfc
 */
package dev.pulse.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.VersionCompat;
import dev.pulse.cosmetics.mixin.PlayerCapeStateAccessor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

public final class PulseCommandCapeRenderer {
    public static void render(CosmeticEntry cosmetic, PoseStack matrices, SubmitNodeCollector queue, int light, float timeSeconds, AvatarRenderState state) {
        if (cosmetic == null || cosmetic.textureId() == null) {
            return;
        }
        matrices.pushPose();
        PlayerCapeStateAccessor capeState = (PlayerCapeStateAccessor)state;
        matrices.translate(0.0, 0.0, 0.125);
        matrices.rotate((Quaternionfc)Axis.XP.rotationDegrees(6.0f + capeState.pulsecosmetics$capeLean() / 2.0f + capeState.pulsecosmetics$capeFlap()));
        matrices.rotate((Quaternionfc)Axis.ZP.rotationDegrees(capeState.pulsecosmetics$capeLean2() / 2.0f));
        matrices.rotate((Quaternionfc)Axis.YP.rotationDegrees(180.0f - capeState.pulsecosmetics$capeLean2() / 2.0f));
        Uv uv = PulseCommandCapeRenderer.frameUv(cosmetic, timeSeconds);
        queue.submitCustomGeometry(matrices, VersionCompat.entityCutoutNoCull(cosmetic.textureId()), (entry, consumer) -> PulseCommandCapeRenderer.emit(consumer, entry.pose(), uv, light));
        matrices.popPose();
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
        vc.addVertex((Matrix4fc)m, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    private PulseCommandCapeRenderer() {
    }

    private record Uv(float u0, float v0, float u1, float v1) {
    }
}

