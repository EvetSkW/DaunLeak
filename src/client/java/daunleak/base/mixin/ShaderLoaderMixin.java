package daunleak.base.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import daunleak.base.utils.render.shader.ShaderStore;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;

@Mixin(ShaderManager.Configs.class)
public class ShaderLoaderMixin {

    @Inject(method = "getShader", at = @At("HEAD"), cancellable = true)
    private void white$provideEmbeddedSource(Identifier id, ShaderType type,
                                             CallbackInfoReturnable<String> cir) {
        String source = ShaderStore.getSource(id, type);
        if (source != null) {
            cir.setReturnValue(source);
        }
    }
}
