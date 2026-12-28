package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public class FoliageColorsMixin {
    @Inject(method = "getFoliageColor", at = @At("RETURN"), cancellable = true)
    private void onGetFoliageColor(CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere == null || !atmosphere.isEnabled() || !atmosphere.changeColors.getValue()) {
            return;
        }

        int original = cir.getReturnValue();
        if (original == FoliageColor.FOLIAGE_BIRCH) {
            cir.setReturnValue(atmosphere.getBirchColor());
        } else if (original == FoliageColor.FOLIAGE_EVERGREEN) {
            cir.setReturnValue(atmosphere.getSpruceColor());
        } else {
            cir.setReturnValue(atmosphere.getFoliageColor());
        }
    }
}
