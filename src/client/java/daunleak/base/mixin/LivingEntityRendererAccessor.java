package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererAccessor {

    @Invoker("setupRotations")
    void daunleak$setupTransforms(LivingEntityRenderState state, PoseStack matrices, float bodyYaw, float baseScale);

    @Invoker("scale")
    void daunleak$scale(LivingEntityRenderState state, PoseStack matrices);
}
