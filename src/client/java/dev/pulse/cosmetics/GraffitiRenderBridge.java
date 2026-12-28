package dev.pulse.cosmetics;

import daunleak.base.utils.render.MultiBufferSource;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.resources.Identifier;

public final class GraffitiRenderBridge {
    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pulsecosmetics", "graffiti_hint"),
                (context, tickCounter) -> GraffitiManager.renderHud(context));
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            MultiBufferSource.BufferSource providers = MultiBufferSource.from(context.submitNodeCollector());
            GraffitiManager.renderWorld(context.poseStack(), providers);
            providers.endBatch();
        });
    }

    private GraffitiRenderBridge() {
    }
}
