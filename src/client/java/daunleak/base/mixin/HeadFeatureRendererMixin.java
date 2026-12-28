package daunleak.base.mixin;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CustomHeadLayer.class)
public class HeadFeatureRendererMixin {

    @Inject(method = "resolveSkullRenderType", at = @At("HEAD"), cancellable = true)
    private void onGetRenderLayer(LivingEntityRenderState state, SkullBlock.Type type, CallbackInfoReturnable<RenderType> cir) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (type == SkullBlock.Types.PLAYER) {
                cir.setReturnValue(SkullBlockRenderer.getSkullRenderType(type, skins.getSkinIdentifier()));
            }
        }
    }
}
