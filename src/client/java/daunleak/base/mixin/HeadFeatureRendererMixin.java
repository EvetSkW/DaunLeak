package daunleak.base.mixin;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HeadFeatureRenderer.class)
public class HeadFeatureRendererMixin {

    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void onGetRenderLayer(LivingEntityRenderState state, SkullBlock.SkullType type, CallbackInfoReturnable<RenderLayer> cir) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (type == SkullBlock.Type.PLAYER) {
                cir.setReturnValue(SkullBlockEntityRenderer.getCutoutRenderLayer(type, skins.getSkinIdentifier()));
            }
        }
    }
}
