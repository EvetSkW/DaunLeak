package daunleak.base.mixin;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.PlayerHeadModelRenderer;
import net.minecraft.client.texture.PlayerSkinCache;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerHeadModelRenderer.class)
public class PlayerHeadModelRendererMixin {

    @Shadow @Final private SkullBlockEntityModel model;

    @Inject(method = "render(Lnet/minecraft/client/texture/PlayerSkinCache$Entry;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IIZI)V", at = @At("HEAD"), cancellable = true)
    private void onRender(PlayerSkinCache.Entry entry, ItemDisplayContext itemDisplayContext, MatrixStack matrixStack, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, int overlay, boolean glint, int outlineColor, CallbackInfo ci) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            RenderLayer renderLayer = SkullBlockEntityRenderer.getCutoutRenderLayer(SkullBlock.Type.PLAYER, skins.getSkinIdentifier());
            SkullBlockEntityRenderer.render(null, 180.0f, 0.0f, matrixStack, orderedRenderCommandQueue, light, this.model, renderLayer, outlineColor, null);
            ci.cancel();
        }
    }
}
