package daunleak.base.mixin;

import daunleak.base.module.impl.render.WorldTweaks;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogModifierMixin {

    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void onGetFogColor(ClientLevel world, Camera camera, int viewDistance, float tickProgress, CallbackInfoReturnable<Integer> cir) {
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

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void onApplyStartEnd(FogData fogData, Camera camera, ClientLevel world, float viewDistance, DeltaTracker tickCounter, CallbackInfo ci) {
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
