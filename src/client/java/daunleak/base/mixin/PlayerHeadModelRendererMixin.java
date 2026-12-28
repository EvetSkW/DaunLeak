package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerHeadSpecialRenderer.class)
public class PlayerHeadModelRendererMixin {

    @Shadow @Final private SkullModelBase modelBase;

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void onRender(PlayerSkinRenderCache.RenderInfo entry, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int light, int overlay, boolean glint, int outlineColor, CallbackInfo ci) {
        CustomSkins skins = CustomSkins.getInstance();
        if (skins != null && skins.isEnabled() && skins.playerHead.getValue() && skins.hasCustomSkin()) {
            RenderType renderLayer = SkullBlockRenderer.getSkullRenderType(SkullBlock.Types.PLAYER, skins.getSkinIdentifier());
            SkullBlockRenderer.submitSkull(0.0F, matrixStack, orderedRenderCommandQueue, light, this.modelBase, renderLayer, outlineColor, null);
            ci.cancel();
        }
    }
}
