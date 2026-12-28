package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.world.level.GrassColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GrassColor.class)
public class GrassColorsMixin {

    @Inject(method = "get", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetColor(double temperature, double humidity, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getGrassColor());
        }
    }
}
