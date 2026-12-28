/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
 *  net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
 *  net.minecraft.util.Identifier
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.GraffitiManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.util.Identifier;

public final class GraffitiRenderBridge {
    public static void register() {
        HudElementRegistry.addLast((Identifier)Identifier.of((String)"pulsecosmetics", (String)"graffiti_hint"), (context, tickCounter) -> GraffitiManager.renderHud(context));
        WorldRenderEvents.AFTER_ENTITIES.register(context -> GraffitiManager.renderWorld(context.matrices(), context.consumers()));
    }

    private GraffitiRenderBridge() {
    }
}

