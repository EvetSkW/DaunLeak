package daunleak.base.mixin;

import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.CustomCar;
import daunleak.base.module.impl.render.NameTag;
import daunleak.base.utils.render.ChinaHatFeatureRenderer;
import daunleak.base.utils.render.CustomCarFeatureRenderer;
import daunleak.base.utils.render.FpvDroneFeatureRenderer;
import daunleak.base.utils.render.SantaHatFeatureRenderer;
import daunleak.base.utils.render.WheelchairFeatureRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class MixinPlayerEntityRenderer {

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(EntityRendererProvider.Context ctx, boolean slim, CallbackInfo ci) {
        AvatarRenderer renderer = (AvatarRenderer) (Object) this;
        renderer.addLayer(new ChinaHatFeatureRenderer(renderer));
        renderer.addLayer(new WheelchairFeatureRenderer(renderer));
        renderer.addLayer(new FpvDroneFeatureRenderer(renderer));
        renderer.addLayer(new SantaHatFeatureRenderer(renderer));
        renderer.addLayer(new CustomCarFeatureRenderer(renderer));
    }
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void onUpdateRenderState(Avatar player, AvatarRenderState state, float tickDelta, CallbackInfo ci) {
        if (player instanceof net.minecraft.world.entity.player.Player p) {
            if ((Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(p))
                    || (CustomCar.getInstance() != null && CustomCar.getInstance().isCarEnabled(p))) {
                Cosmetics.applySittingPose(state);
            }
        }

        NameTag esp = NameTag.get();
        if (esp == null || !esp.isEnabled() || !esp.player.getValue()) return;
        if (esp.ignoreNaked.getValue() && player instanceof net.minecraft.world.entity.player.Player p && !NameTag.hasArmor(p)) return;
        state.scoreText = null;
        state.nameTag = null;
    }

}
