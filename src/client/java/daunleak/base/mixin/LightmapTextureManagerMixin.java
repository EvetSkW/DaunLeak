package daunleak.base.mixin;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Gamma;
import daunleak.base.module.impl.render.NoRender;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightmapRenderStateExtractor.class)
public class LightmapTextureManagerMixin {

    @Redirect(method = "extract", at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 0))
    private float night$getGammaValue(Double instance) {
        if (Client.get() != null) {
            Gamma module = Client.get().moduleManager().get(Gamma.class);
            if (module != null && module.isEnabled()) {
                return 200F;
            }
        }
        return instance.floatValue();
    }

    @Inject(method = "calculateDarknessScale", at = @At("HEAD"), cancellable = true)
    private void removeDarknessEffect(LivingEntity entity, float darknessScale, float tickDelta,
                                      CallbackInfoReturnable<Float> cir) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            cir.setReturnValue(0.0F);
        }
    }
}
