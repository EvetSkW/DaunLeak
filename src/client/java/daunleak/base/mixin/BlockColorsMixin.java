package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ModelBlockRenderer.class)
public class BlockColorsMixin {

    @Inject(method = "getTintColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void onGetColor(BlockAndTintGetter world, BlockState state, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            int customColor = atmosphere.getCustomBlockColor(state, world, pos, tintIndex);
            if (customColor != 0) {
                cir.setReturnValue(customColor);
            }
        }
    }
}
