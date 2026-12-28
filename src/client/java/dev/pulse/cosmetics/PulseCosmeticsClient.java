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
 *  net.minecraft.client.render.entity.PlayerEntityRenderer
 *  net.minecraft.client.render.entity.feature.FeatureRenderer
 *  net.minecraft.client.render.entity.feature.FeatureRendererContext
 *  net.minecraft.client.render.entity.model.PlayerEntityModel
 *  net.minecraft.client.render.entity.state.PlayerEntityRenderState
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
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

public final class PulseCosmeticsClient
implements ClientModInitializer {
    public void onInitializeClient() {
        CosmeticSelection.get(CosmeticCategory.WINGS);
        CosmeticWarmup.warmLocalSelections();
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer) {
                PlayerEntityRenderer playerRenderer = (PlayerEntityRenderer)entityRenderer;
                registrationHelper.register((FeatureRenderer)new PulseCosmeticsFeatureRenderer((FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel>)playerRenderer));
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

