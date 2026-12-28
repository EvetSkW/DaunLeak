package daunleak.base.mixin;

import daunleak.base.module.impl.render.Atmosphere;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ModelBlockRenderer.class)
public class BlockModelRendererMixin {

    @ModifyVariable(
            method = "putQuadWithTint",
            at = @At("HEAD"),
            argsOnly = true,
            require = 0
    )
    private BakedQuad modifyQuadForAtmosphere(net.minecraft.client.renderer.block.BlockQuadOutput output, float x, float y, float z,
                                                    BlockAndTintGetter world, BlockState state, BlockPos pos, BakedQuad quad) {
        Atmosphere atmosphere = Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled() && atmosphere.changeColors.getValue()) {
            return atmosphere.getAtmosphereQuad(state, world, pos, quad);
        }
        return quad;
    }
}
