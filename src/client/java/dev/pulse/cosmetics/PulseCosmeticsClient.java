/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.api.ClientModInitializer
 *  net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
 *  net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
 *  net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback
 *  net.minecraft.client.gui.screen.Screen
 *  net.minecraft.client.option.KeyBinding
 *  net.minecraft.client.option.KeyBinding$Category
 *  net.minecraft.client.renderer.entity.PlayerEntityRenderer
 *  net.minecraft.client.renderer.entity.feature.FeatureRenderer
 *  net.minecraft.client.renderer.entity.feature.FeatureRendererContext
 *  net.minecraft.client.renderer.entity.model.PlayerEntityModel
 *  net.minecraft.client.renderer.entity.state.PlayerEntityRenderState
 *  net.minecraft.client.util.InputUtil$Type
 *  net.minecraft.util.Identifier
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticSelection;
import dev.pulse.cosmetics.CosmeticWarmup;
import dev.pulse.cosmetics.GraffitiManager;
import dev.pulse.cosmetics.PetWorldRenderer;
import dev.pulse.cosmetics.PulseCosmeticsFeatureRenderer;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

public final class PulseCosmeticsClient
implements ClientModInitializer {
    public void onInitializeClient() {
        CosmeticSelection.get(CosmeticCategory.WINGS);
        CosmeticWarmup.warmLocalSelections();
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof AvatarRenderer<?> avatarRenderer) {
                registrationHelper.register(new PulseCosmeticsFeatureRenderer(avatarRenderer));
            }
        });
        PetWorldRenderer.register();
        GraffitiManager.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PulseOnlineCosmetics.getInstance().tick(client);
            GraffitiManager.handleEscape(client);
        });
    }
}

