/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.MinecraftClient
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package dev.pulse.cosmetics.mixin;

import dev.pulse.cosmetics.GraffitiManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={MinecraftClient.class})
public abstract class MinecraftClientGraffitiMixin {
    @Inject(method={"doItemUse"}, at={@At(value="HEAD")}, cancellable=true)
    private void pulsecosmetics$handleGraffitiUse(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient)(Object)this;
        if (GraffitiManager.handleUse(client)) {
            ci.cancel();
        }
    }
}

