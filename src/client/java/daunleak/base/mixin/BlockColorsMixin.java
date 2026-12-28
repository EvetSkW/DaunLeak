package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.block.BlockState;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockColors.class)
public class BlockColorsMixin {

    @Inject(method = "getColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void onGetColor(BlockState state, BlockRenderView world, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            int customColor = atmosphere.getCustomBlockColor(state, world, pos, tintIndex);
            if (customColor != 0) {
                cir.setReturnValue(customColor);
            }
        }
    }
}
