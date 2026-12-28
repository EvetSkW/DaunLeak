package daunleak.base.utils.render;

import java.util.Optional;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class MotionBlurPipeline {

    private static final Identifier PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/motion_blur");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/motion_blur");
    private static final Identifier FRAGMENT_SHADER = Identifier.fromNamespaceAndPath("client", "core/motion_blur");

    private static final int BUFFER_SIZE = 16;

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("MotionBlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("CurrentSampler")
                    .withSampler("HistorySampler")
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static GpuBuffer uniformBuffer;
    private static GpuBuffer dummyVertexBuffer;
    private static GpuTexture currentTexture;
    private static GpuTextureView currentTextureView;
    private static GpuTexture historyTexture;
    private static GpuTextureView historyTextureView;
    private static ByteBuffer dataBuffer;
    private static int lastWidth = 0;
    private static int lastHeight = 0;
    private static boolean hasHistory = false;
    private static boolean initialized = false;

    private MotionBlurPipeline() {}

    private static void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:motion_blur_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);

        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:motion_blur_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                BUFFER_SIZE
        );

        initialized = true;
    }

    private static void ensureTextures(int width, int height) {
        if (currentTexture != null && historyTexture != null && width == lastWidth && height == lastHeight) return;

        cleanupTextures();

        currentTexture = RenderSystem.getDevice().createTexture(
                () -> "client:motion_blur_current",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM,
                width, height, 1, 1
        );
        currentTextureView = RenderSystem.getDevice().createTextureView(currentTexture);

        historyTexture = RenderSystem.getDevice().createTexture(
                () -> "client:motion_blur_history",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM,
                width, height, 1, 1
        );
        historyTextureView = RenderSystem.getDevice().createTextureView(historyTexture);

        lastWidth = width;
        lastHeight = height;
        hasHistory = false;
    }

    public static void draw(float blurFactor, int mode) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || daunleak.base.utils.render.RenderTargets.main(client) == null) return;
        if (daunleak.base.utils.render.RenderTargets.main(client).getColorTexture() == null || daunleak.base.utils.render.RenderTargets.main(client).getColorTextureView() == null) return;

        ensureInitialized();

        int width = daunleak.base.utils.render.RenderTargets.main(client).width;
        int height = daunleak.base.utils.render.RenderTargets.main(client).height;
        if (width <= 0 || height <= 0) return;
        ensureTextures(width, height);

        DrawBatcher.flushPending();

        dataBuffer.clear();
        dataBuffer.putFloat(blurFactor);
        dataBuffer.putFloat(hasHistory ? 1.0f : 0.0f);
        dataBuffer.putFloat((float) mode);
        dataBuffer.putFloat(0.0f);
        dataBuffer.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(daunleak.base.utils.render.RenderTargets.main(client).getColorTexture(), currentTexture, 0, 0, 0, 0, 0, width, height);
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);

        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:motion_blur_pass",
                daunleak.base.utils.render.RenderTargets.main(client).getColorTextureView(),
                Optional.empty(),
                daunleak.base.utils.render.RenderTargets.main(client).getDepthTextureView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            renderPass.setVertexBuffer(0, dummyVertexBuffer.slice());
            renderPass.setUniform("CurrentSampler", currentTextureView, sampler);
            renderPass.setUniform("HistorySampler", historyTextureView, sampler);

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("MotionBlurData", uniformBuffer);

            renderPass.draw(0, 6, 0, 1);
        }

        encoder.copyTextureToTexture(daunleak.base.utils.render.RenderTargets.main(client).getColorTexture(), historyTexture, 0, 0, 0, 0, 0, width, height);
        hasHistory = true;
    }

    public static void reset() {
        hasHistory = false;
    }

    private static void cleanupTextures() {
        if (currentTextureView != null) {
            currentTextureView.close();
            currentTextureView = null;
        }
        if (currentTexture != null) {
            currentTexture.close();
            currentTexture = null;
        }
        if (historyTextureView != null) {
            historyTextureView.close();
            historyTextureView = null;
        }
        if (historyTexture != null) {
            historyTexture.close();
            historyTexture = null;
        }
        hasHistory = false;
    }

    public static void close() {
        cleanupTextures();
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        lastWidth = 0;
        lastHeight = 0;
        hasHistory = false;
        initialized = false;
    }
}
