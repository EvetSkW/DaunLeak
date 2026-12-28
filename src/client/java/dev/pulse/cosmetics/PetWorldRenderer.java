/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext
 *  net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.network.AbstractClientPlayerEntity
 *  net.minecraft.client.render.WorldRenderer
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.util.math.BlockPos
 *  net.minecraft.util.math.Position
 *  net.minecraft.util.math.RotationAxis
 *  net.minecraft.util.math.Vec3d
 *  net.minecraft.world.BlockRenderView
 *  org.joml.Quaternionfc
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticDisplaySettings;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticKind;
import dev.pulse.cosmetics.CosmeticSelection;
import dev.pulse.cosmetics.PetMovementTracker;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockRenderView;
import org.joml.Quaternionfc;

public final class PetWorldRenderer {
    private static final long START_NANOS = System.nanoTime();

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) {
                return;
            }
            for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
                PetWorldRenderer.renderPet(context, client, player);
            }
        });
    }

    private static void renderPet(WorldRenderContext context, MinecraftClient client, AbstractClientPlayerEntity player) {
        if (player.isInvisible()) {
            return;
        }
        if (player == client.player && client.options.getPerspective().isFirstPerson() && !CosmeticDisplaySettings.showOwnPetFirstPerson()) {
            return;
        }
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(player.getId(), CosmeticCategory.PET);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) {
            return;
        }
        PulseSourceModelLoader.Placement placement = PulseSourceModelLoader.placement(entry);
        if (placement == null) {
            return;
        }
        float tickDelta = client.getRenderTickCounter().getTickProgress(false);
        Vec3d pos = player.getLerpedPos(tickDelta);
        Vec3d camera = client.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = context.matrices();
        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.multiply((Quaternionfc)RotationAxis.POSITIVE_Y.rotationDegrees(-player.getLerpedYaw(tickDelta)));
        matrices.translate(placement.x(), player.getHeight() - placement.y(), placement.z());
        switch (entry.id()) {
            case 45: 
            case 46: 
            case 90: {
                matrices.translate(0.0, -3.0, 0.0);
                break;
            }
            case 133: {
                matrices.translate(-1.0, -0.5, 0.0);
                break;
            }
            case 134: 
            case 135: {
                matrices.translate(-1.0, 0.0, 0.0);
                break;
            }
            case 132: {
                matrices.translate(0.0, -2.0, 0.0);
                break;
            }
        }
        float time = (float)((double)(System.nanoTime() - START_NANOS) / 1.0E9);
        PulseGeoRenderer.renderPet(entry, matrices, context.consumers(), WorldRenderer.getLightmapCoordinates((BlockRenderView)client.world, (BlockPos)BlockPos.ofFloored((Position)pos)), player.isGliding(), player.isSwimming(), player.isSneaking(), PetMovementTracker.isMoving(player), time);
        matrices.pop();
    }

    private PetWorldRenderer() {
    }
}

