package daunleak.base.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.Nullable;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.module.impl.render.Chams;
import daunleak.base.module.impl.render.NoRender;
import daunleak.base.module.impl.render.ShaderEsp;
import daunleak.base.module.impl.render.ShaderSky;
import daunleak.base.module.impl.render.WorldTweaks;
import daunleak.base.utils.render.ShaderSkyRenderer;
import daunleak.base.utils.render.WorldPostPipeline;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public class WorldRendererMixin {

    @Shadow private @Nullable RenderTarget entityOutlineTarget;

    @Inject(method = "executeOutline", at = @At("HEAD"), cancellable = true)
    private void espCancelOutlineDraw(FeatureRenderDispatcher.PreparedFrame frame, CallbackInfo ci) {
        ShaderEsp esp = ShaderEsp.getInstance();
        if (esp != null && esp.isEnabled() && !ShaderEsp.getAllTargets().isEmpty()) {
            ci.cancel();
            return;
        }
        Chams chams = Chams.get();
        if (chams != null && chams.shouldHideOutlineFramebuffer()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "lambda$addSkyPass$0",
            at = @At("RETURN")
    )
    private static void renderShaderSkyLayer(GpuBufferSlice fogBuffer, SkyRenderState skyRenderState, CallbackInfo ci) {
        WorldTweaks worldTweaks = WorldTweaks.get();
        if (worldTweaks != null && worldTweaks.usesSky()) {
            ShaderSkyRenderer.getInstance().renderWorldSky(
                    worldTweaks.skyEffect.getValue(),
                    worldTweaks.skyColor1.getValue(),
                    worldTweaks.skyColor2.getValue(),
                    worldTweaks.skySpeed.getValue(),
                    worldTweaks.skyIntensity.getValue()
            );
            return;
        }

        ShaderSky shaderSky = ShaderSky.getInstance();
        if (shaderSky == null || !shaderSky.isEnabled() || shaderSky.mode.is("Blur")) return;

        ShaderSkyRenderer.getInstance().renderCelestialShader();
    }

    @Inject(method = "submitFeatures", at = @At("RETURN"))
    private void publishWorldRenderEvent(LevelRenderState state, SubmitNodeCollector queue, boolean renderBlockOutline, CallbackInfo ci) {
        PoseStack stack = new PoseStack();
        stack.mulPose(new Matrix4f(state.cameraRenderState.viewRotationMatrix));
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        MultiBufferSource.setCurrentQueue(queue);
        try {
            new EventRender3D(stack, camera, state.worldPartialTicks, queue).hook();
        } finally {
            MultiBufferSource.setCurrentQueue(null);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void publishWorldRenderEffects(
            GraphicsResourceAllocator allocator, boolean renderBlockOutline, CameraRenderState cameraState, GpuBufferSlice fogBuffer, Vector4f fogColor, boolean renderSky, boolean renderHand, CallbackInfo ci
    ) {

        ShaderEsp.getInstance().customFboReference = this.entityOutlineTarget;

        if(ShaderEsp.getInstance().isEnabled()) {
            ShaderEsp.getInstance().onRender3D();
        }

        ShaderSky shaderSky = ShaderSky.getInstance();
        if (shaderSky != null && shaderSky.isEnabled()) {
            ShaderSkyRenderer.getInstance().renderSky();
        }

        WorldTweaks worldTweaks = WorldTweaks.get();
        if (worldTweaks != null && worldTweaks.isEnabled()) {
            if (worldTweaks.usesSaturation() || worldTweaks.usesWorldColor()) {
                float sat = worldTweaks.getSaturationFactor();
                boolean hasColor = worldTweaks.usesWorldColor();
                int color = worldTweaks.resolvedWorldColor();
                WorldPostPipeline.draw(sat, hasColor, color);
            }
        }

        daunleak.base.module.impl.render.Atmosphere atmosphere = daunleak.base.module.impl.render.Atmosphere.get();
        if (atmosphere != null && atmosphere.isEnabled()) {
            atmosphere.renderShader();
        }
    }



}
