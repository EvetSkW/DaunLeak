package daunleak.base.mixin;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.block.SkullBlock;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.block.entity.state.SkullBlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkullBlockEntityRenderer.class)
public class SkullBlockEntityRendererMixin {

    @Inject(method = "updateRenderState(Lnet/minecraft/block/entity/SkullBlockEntity;Lnet/minecraft/client/render/block/entity/state/SkullBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V", at = @At("TAIL"))
    private void onUpdateRenderState(SkullBlockEntity entity, SkullBlockEntityRenderState state, float tickDelta, Vec3d vec3d, ModelCommandRenderer.CrumblingOverlayCommand cmd, CallbackInfo ci) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (state.skullType == SkullBlock.Type.PLAYER) {
                state.renderLayer = SkullBlockEntityRenderer.getCutoutRenderLayer(SkullBlock.Type.PLAYER, skins.getSkinIdentifier());
            }
        }
    }

    @Inject(method = "renderSkull", at = @At("HEAD"), cancellable = true)
    private void onRenderSkull(SkullBlock.SkullType type, SkullBlockEntity skull, CallbackInfoReturnable<RenderLayer> cir) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (type == SkullBlock.Type.PLAYER) {
                cir.setReturnValue(SkullBlockEntityRenderer.getCutoutRenderLayer(type, skins.getSkinIdentifier()));
            }
        }
    }
}
