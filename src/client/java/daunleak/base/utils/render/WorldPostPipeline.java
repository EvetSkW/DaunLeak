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

public final class WorldPostPipeline {

    private static final Identifier PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/world_post");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/world_post");
    private static final Identifier FRAGMENT_SHADER = Identifier.fromNamespaceAndPath("client", "core/world_post");

    private static final int BUFFER_SIZE = 32;

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("WorldPostData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static GpuBuffer uniformBuffer;
    private static GpuBuffer dummyVertexBuffer;
    private static GpuTexture sceneTexture;
    private static GpuTextureView sceneTextureView;
    private static ByteBuffer dataBuffer;
    private static int lastWidth;
    private static int lastHeight;
    private static boolean initialized;

    private WorldPostPipeline() {}

    private static void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:world_post_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);

        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:world_post_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                BUFFER_SIZE
        );

        initialized = true;
    }

    private static void ensureSceneTexture(int width, int height) {
        if (sceneTexture != null && width == lastWidth && height == lastHeight) return;

        if (sceneTextureView != null) {
            sceneTextureView.close();
            sceneTextureView = null;
        }
        if (sceneTexture != null) {
            sceneTexture.close();
            sceneTexture = null;
        }

        sceneTexture = RenderSystem.getDevice().createTexture(
                () -> "client:world_post_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM,
                width, height, 1, 1
        );
        sceneTextureView = RenderSystem.getDevice().createTextureView(sceneTexture);
        lastWidth = width;
        lastHeight = height;
    }

    public static void draw(float saturation, boolean enableWorldColor, int worldColor) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || daunleak.base.utils.render.RenderTargets.main(client) == null) return;
        if (daunleak.base.utils.render.RenderTargets.main(client).getColorTexture() == null || daunleak.base.utils.render.RenderTargets.main(client).getColorTextureView() == null) return;

        ensureInitialized();

        int width = daunleak.base.utils.render.RenderTargets.main(client).width;
        int height = daunleak.base.utils.render.RenderTargets.main(client).height;
        if (width <= 0 || height <= 0) return;
        ensureSceneTexture(width, height);

        DrawBatcher.flushPending();

        dataBuffer.clear();
        dataBuffer.putFloat(saturation);
        dataBuffer.putFloat(enableWorldColor ? 1.0f : 0.0f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.putFloat(0.0f);

        float r = ((worldColor >> 16) & 0xFF) / 255.0f;
        float g = ((worldColor >> 8) & 0xFF) / 255.0f;
        float b = (worldColor & 0xFF) / 255.0f;
        float a = ((worldColor >> 24) & 0xFF) / 255.0f;
        if (a <= 0.001f && worldColor != 0) a = 1.0f;
        dataBuffer.putFloat(r);
        dataBuffer.putFloat(g);
        dataBuffer.putFloat(b);
        dataBuffer.putFloat(a);
        dataBuffer.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(daunleak.base.utils.render.RenderTargets.main(client).getColorTexture(), sceneTexture, 0, 0, 0, 0, 0, width, height);
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);

        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:world_post_pass",
                daunleak.base.utils.render.RenderTargets.main(client).getColorTextureView(),
                Optional.empty(),
                daunleak.base.utils.render.RenderTargets.main(client).getDepthTextureView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            renderPass.setVertexBuffer(0, dummyVertexBuffer.slice());
            renderPass.setUniform("Sampler0", sceneTextureView, sampler);

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("WorldPostData", uniformBuffer);

            renderPass.draw(0, 6, 0, 1);
        }
    }

    public static void close() {
        if (sceneTextureView != null) {
            sceneTextureView.close();
            sceneTextureView = null;
        }
        if (sceneTexture != null) {
            sceneTexture.close();
            sceneTexture = null;
        }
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
        initialized = false;
    }
}
