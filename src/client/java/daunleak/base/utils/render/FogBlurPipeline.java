package daunleak.base.utils.render;

import java.util.Optional;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class FogBlurPipeline {

    private static final int UNIFORM_SIZE = 256;
    private static final float NEAR = 0.05F;

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/fog_blur"))
                    .withVertexShader(Identifier.fromNamespaceAndPath("client", "core/fog_blur"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/fog_blur"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("FogData", UniformType.UNIFORM_BUFFER)
                    .withSampler("DepthTex")
                    .withSampler("MinecraftTex")
                    .withSampler("BlurTex")
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static GpuBuffer dummyVertexBuffer;
    private static GpuBuffer uniformBuffer;
    private static ByteBuffer uniformData;

    private static GpuTexture colorCopy;
    private static GpuTextureView colorCopyView;
    private static TextureTarget depthCopy;
    private static KawaseBlurPipeline kawaseBlur;

    private static int lastWidth = -1;
    private static int lastHeight = -1;

    private FogBlurPipeline() {}

    public static boolean draw(float distance, float saturation, boolean clientColor,
                               int color1, int color2, int color3, int color4) {
        if (!ensureBuffers()) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || daunleak.base.utils.render.RenderTargets.main(mc) == null || daunleak.base.utils.render.RenderTargets.main(mc).getColorTexture() == null) {
            return false;
        }

        RenderTarget fb = daunleak.base.utils.render.RenderTargets.main(mc);
        int fbW = fb.width;
        int fbH = fb.height;
        ensureTextures(fbW, fbH);

        if (colorCopy == null || depthCopy == null || fb.getDepthTexture() == null
                || depthCopy.getDepthTexture() == null) {
            return false;
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorTexture(), colorCopy, 0, 0, 0, 0, 0, fbW, fbH);
        encoder.copyTextureToTexture(fb.getDepthTexture(), depthCopy.getDepthTexture(), 0, 0, 0, 0, 0, fbW, fbH);

        GpuTextureView depthView = depthCopy.getDepthTextureView();
        if (depthView == null) return false;

        GpuTextureView blurredView = kawaseBlur.blur(colorCopy, colorCopyView, fbW, fbH, 3, 2.5f);
        if (blurredView == null) blurredView = colorCopyView;

        float far = mc.options.renderDistance().get() * 16.0F;
        writeUniforms(NEAR, far, distance, saturation, clientColor, color1, color2, color3, color4);

        GpuBufferSlice slice = uniformBuffer.slice(0L, UNIFORM_SIZE);
        encoder.writeToBuffer(slice, uniformData);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "client:fog_blur",
                fb.getColorTextureView(),
                Optional.empty()
        )) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setVertexBuffer(0, dummyVertexBuffer.slice());
            pass.setUniform("DepthTex", depthView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.setUniform("MinecraftTex", colorCopyView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setUniform("BlurTex", blurredView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setUniform("FogData", slice);
            pass.draw(0, 6, 0, 1);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean ensureBuffers() {
        if (dummyVertexBuffer != null && uniformBuffer != null && uniformData != null) {
            if (kawaseBlur == null) kawaseBlur = new KawaseBlurPipeline();
            return true;
        }
        try {
            ByteBuffer dummy = MemoryUtil.memAlloc(4);
            dummy.putInt(0).flip();
            dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "client:fog_blur_dummy_vertex",
                    GpuBuffer.USAGE_VERTEX,
                    dummy
            );
            MemoryUtil.memFree(dummy);

            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "client:fog_blur_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    UNIFORM_SIZE
            );
            uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);
            kawaseBlur = new KawaseBlurPipeline();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void ensureTextures(int width, int height) {
        if (colorCopy != null && width == lastWidth && height == lastHeight) return;

        if (colorCopyView != null) { colorCopyView.close(); colorCopyView = null; }
        if (colorCopy != null) { colorCopy.close(); colorCopy = null; }
        depthCopy = null;

        colorCopy = RenderSystem.getDevice().createTexture(
                () -> "client:fog_blur_color",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM,
                width, height, 1, 1
        );
        colorCopyView = RenderSystem.getDevice().createTextureView(colorCopy);
        depthCopy = new TextureTarget("client_fog_blur_depth", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
        lastWidth = width;
        lastHeight = height;
    }

    private static void writeUniforms(float near, float far, float distance, float saturation,
                                      boolean clientColor, int color1, int color2, int color3, int color4) {
        uniformData.clear();
        uniformData.putFloat(near).putFloat(far).putFloat(distance).putFloat(saturation);
        uniformData.putFloat(clientColor ? 1.0F : 0.0F).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        putColor(uniformData, color1);
        putColor(uniformData, color2);
        putColor(uniformData, color3);
        putColor(uniformData, color4);
        while (uniformData.position() < UNIFORM_SIZE) {
            uniformData.put((byte) 0);
        }
        uniformData.flip();
    }

    private static void putColor(ByteBuffer buf, int argb) {
        buf.putFloat(((argb >> 16) & 0xFF) / 255f);
        buf.putFloat(((argb >> 8) & 0xFF) / 255f);
        buf.putFloat((argb & 0xFF) / 255f);
        buf.putFloat(((argb >>> 24) & 0xFF) / 255f);
    }
}
