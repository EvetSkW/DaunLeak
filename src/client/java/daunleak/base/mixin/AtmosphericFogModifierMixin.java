package daunleak.base.mixin;

import daunleak.base.module.impl.render.WorldTweaks;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AtmosphericFogModifier.class)
public class AtmosphericFogModifierMixin {

    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
    private void onGetFogColor(ClientWorld world, Camera camera, int viewDistance, float tickProgress, CallbackInfoReturnable<Integer> cir) {
        daunleak.base.module.impl.render.Atmosphere atmosphere = daunleak.base.module.impl.render.Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeFog.getValue()) {
            cir.setReturnValue(atmosphere.getFogColor());
            return;
        }

        WorldTweaks worldTweaks = WorldTweaks.get();
        if (worldTweaks == null || !worldTweaks.isEnabled() || !worldTweaks.changeFog.getValue()) {
            return;
        }

        cir.setReturnValue(worldTweaks.resolvedFogColor());
    }

    @Inject(method = "applyStartEndModifier", at = @At("RETURN"))
    private void onApplyStartEnd(FogData fogData, Camera camera, ClientWorld world, float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        daunleak.base.module.impl.render.Atmosphere atmosphere = daunleak.base.module.impl.render.Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeFog.getValue()) {
            atmosphere.applyFog(fogData);
            return;
        }

        WorldTweaks worldTweaks = WorldTweaks.get();
        if (worldTweaks == null || !worldTweaks.isEnabled() || !worldTweaks.changeFog.getValue()) {
            return;
        }

        worldTweaks.applyFog(fogData);
    }
}
