package daunleak.base.mixin;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.blockentity.state.SkullBlockRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkullBlockRenderer.class)
public class SkullBlockEntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/SkullBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/SkullBlockRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void onUpdateRenderState(SkullBlockEntity entity, SkullBlockRenderState state, float tickDelta, Vec3 vec3d, ModelFeatureRenderer.CrumblingOverlay cmd, CallbackInfo ci) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (state.skullType == SkullBlock.Types.PLAYER) {
                state.renderType = SkullBlockRenderer.getSkullRenderType(SkullBlock.Types.PLAYER, skins.getSkinIdentifier());
            }
        }
    }

    @Inject(method = "resolveSkullRenderType", at = @At("HEAD"), cancellable = true)
    private void onRenderSkull(SkullBlock.Type type, SkullBlockEntity skull, CallbackInfoReturnable<RenderType> cir) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            if (type == SkullBlock.Types.PLAYER) {
                cir.setReturnValue(SkullBlockRenderer.getSkullRenderType(type, skins.getSkinIdentifier()));
            }
        }
    }
}
