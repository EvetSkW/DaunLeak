package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockModelRenderer.class)
public class BlockModelRendererMixin {

    @ModifyVariable(
            method = "renderQuad",
            at = @At("HEAD"),
            argsOnly = true,
            require = 0
    )
    private BakedQuad modifyQuadForAtmosphere(BakedQuad quad, BlockRenderView world, BlockState state, BlockPos pos) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            return atmosphere.getAtmosphereQuad(state, world, pos, quad);
        }
        return quad;
    }
}
