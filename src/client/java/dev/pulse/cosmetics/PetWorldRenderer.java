package dev.pulse.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.utils.render.MultiBufferSource;
import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;

public final class PetWorldRenderer {
    private static final long START_NANOS = System.nanoTime();

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(PetWorldRenderer::renderPets);
    }

    private static void renderPets(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return;
        }
        MultiBufferSource.BufferSource providers = MultiBufferSource.from(context.submitNodeCollector());
        for (AbstractClientPlayer player : client.level.players()) {
            renderPet(context, providers, client, player);
        }
        providers.endBatch();
    }

    private static void renderPet(LevelRenderContext context, MultiBufferSource.BufferSource providers, Minecraft client, AbstractClientPlayer player) {
        if (player.isInvisible()) {
            return;
        }
        if (player == client.player && client.options.getCameraType().isFirstPerson() && !CosmeticDisplaySettings.showOwnPetFirstPerson()) {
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
        float tickDelta = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 pos = player.getPosition(tickDelta);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        PoseStack matrices = context.poseStack();
        matrices.pushPose();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.rotate((Quaternionfc) Axis.YP.rotationDegrees(-player.getYRot(tickDelta)));
        matrices.translate(placement.x(), player.getBbHeight() - placement.y(), placement.z());
        switch (entry.id()) {
            case 45, 46, 90 -> matrices.translate(0.0, -3.0, 0.0);
            case 133 -> matrices.translate(-1.0, -0.5, 0.0);
            case 134, 135 -> matrices.translate(-1.0, 0.0, 0.0);
            case 132 -> matrices.translate(0.0, -2.0, 0.0);
            default -> {
            }
        }
        float time = (float) ((System.nanoTime() - START_NANOS) / 1.0E9);
        int brightness = client.level.getRawBrightness(BlockPos.containing(pos), 15);
        int light = (brightness << 20) | (brightness << 4);
        PulseGeoRenderer.renderPet(entry, matrices, providers, light, player.isFallFlying(), player.isSwimming(), player.isShiftKeyDown(), PetMovementTracker.isMoving(player), time);
        matrices.popPose();
    }

    private PetWorldRenderer() {
    }
}
