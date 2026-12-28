package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeColors.class)
public class BiomeColorsMixin {

    @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetGrassColor(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getGrassColor());
        }
    }

    @Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetFoliageColor(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getFoliageColor());
        }
    }

    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void onGetWaterColor(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            cir.setReturnValue(atmosphere.getWaterColor());
        }
    }
}
