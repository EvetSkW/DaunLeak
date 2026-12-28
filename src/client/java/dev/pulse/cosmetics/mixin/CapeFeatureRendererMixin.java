/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.renderer.command.OrderedRenderCommandQueue
 *  net.minecraft.client.renderer.entity.feature.CapeFeatureRenderer
 *  net.minecraft.client.renderer.entity.state.PlayerEntityRenderState
 *  net.minecraft.client.util.math.MatrixStack
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package dev.pulse.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={CapeLayer.class})
public abstract class CapeFeatureRendererMixin {
    @Inject(method={"submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V"}, at={@At(value="HEAD")}, cancellable=true)
    private void pulsecosmetics$replaceVanillaCape(PoseStack matrices, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        if (PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE) != null) {
            ci.cancel();
        }
    }
}

