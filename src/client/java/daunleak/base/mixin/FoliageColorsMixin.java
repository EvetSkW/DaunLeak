package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.world.biome.FoliageColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FoliageColors.class)
public class FoliageColorsMixin {

    @Inject(method = "getDefaultColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetDefaultColor(CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getFoliageColor());
        }
    }

    @Inject(method = "getBirchColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetBirchColor(CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getBirchColor());
        }
    }

    @Inject(method = "getSpruceColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetSpruceColor(CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getSpruceColor());
        }
    }

    @Inject(method = "getMangroveColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetMangroveColor(CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getFoliageColor());
        }
    }
}
