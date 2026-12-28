/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.model.ModelPart
 *  net.minecraft.client.network.AbstractClientPlayerEntity
 *  net.minecraft.client.renderer.RenderLayer
 *  net.minecraft.client.renderer.RenderLayers
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.util.Identifier
 *  net.minecraft.util.Vec3d
 */
package dev.pulse.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class VersionCompat {
    public static void applyModelPart(ModelPart part, PoseStack matrices) {
        part.translateAndRotate(matrices);
    }

    public static float playerYaw(AbstractClientPlayer player, float tickDelta) {
        return player.getYRot(tickDelta);
    }

    public static boolean isGliding(AbstractClientPlayer player) {
        return player.isFallFlying();
    }

    public static RenderType entityCutoutNoCull(Identifier texture) {
        return RenderTypes.entityCutout((Identifier)texture);
    }

    public static RenderType entityTranslucent(Identifier texture) {
        return RenderTypes.entityTranslucent((Identifier)texture);
    }

    public static Vec3 cameraPos(Minecraft client) {
        return client.gameRenderer.mainCamera().position();
    }

    public static int lightAt(Minecraft client, BlockPos pos) {
        int brightness = client.level.getRawBrightness(pos, 15);
        return (brightness << 20) | (brightness << 4);
    }

    private VersionCompat() {
    }
}

