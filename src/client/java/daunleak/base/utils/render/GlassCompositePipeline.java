package daunleak.base.utils.render;

import java.util.Optional;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class GlassCompositePipeline {

    private static final Identifier PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/glass_composite");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/glass_composite");
    private static final Identifier FRAGMENT_SHADER = Identifier.fromNamespaceAndPath("client", "core/glass_composite");

    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            BlendFactor.ONE, BlendFactor.ZERO,
            BlendFactor.ONE, BlendFactor.ZERO
    );

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("GlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("BlurSampler")
                    .withSampler("MaskSampler")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int BUFFER_SIZE = 80;

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private boolean initialized = false;

    public GlassCompositePipeline() {
    }

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:glass_composite_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);

        this.uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:glass_composite_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                BUFFER_SIZE
        );

        initialized = true;
    }

    public void composite(GpuTextureView targetView, GpuTextureView sceneView,
                          GpuTextureView blurView, GpuTextureView maskView,
                          int width, int height, float saturation,
                          boolean reflect, int tintColor, float tintIntensity,
                          float edgeGlowIntensity, float edgeSoftness,
                          float iceIntensity, float frostScale, float crackIntensity,
                          float smokeAmount, float smokeScale, float smokeSpeed, float smokeReach) {

        ensureInitialized();

        prepareUniformData(width, height, saturation, reflect, tintColor, tintIntensity, edgeGlowIntensity,
                edgeSoftness, iceIntensity, frostScale, crackIntensity,
                smokeAmount, smokeScale, smokeSpeed, smokeReach);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "minecraft:glass_composite_pass",
                targetView,
                Optional.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            renderPass.setVertexBuffer(0, dummyVertexBuffer.slice());
            renderPass.setUniform("SceneSampler", sceneView, linearSampler);
            renderPass.setUniform("BlurSampler", blurView, linearSampler);
            renderPass.setUniform("MaskSampler", maskView, linearSampler);

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("GlassData", uniformBuffer);

            renderPass.draw(0, 6, 0, 1);
        }
    }

    private void prepareUniformData(int width, int height, float saturation,
                                    boolean reflect, int tintColor, float tintIntensity,
                                    float edgeGlowIntensity, float edgeSoftness,
                                    float iceIntensity, float frostScale, float crackIntensity,
                                    float smokeAmount, float smokeScale, float smokeSpeed, float smokeReach) {
        dataBuffer.clear();

        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat(saturation);
        dataBuffer.putFloat(reflect ? 1.0f : 0.0f);

        float a = ((tintColor >> 24) & 0xFF) / 255.0f;
        float r = ((tintColor >> 16) & 0xFF) / 255.0f;
        float g = ((tintColor >> 8) & 0xFF) / 255.0f;
        float b = (tintColor & 0xFF) / 255.0f;

        dataBuffer.putFloat(r);
        dataBuffer.putFloat(g);
        dataBuffer.putFloat(b);
        dataBuffer.putFloat(a);

        dataBuffer.putFloat(tintIntensity);
        dataBuffer.putFloat(edgeGlowIntensity);
        dataBuffer.putFloat(edgeSoftness);
        dataBuffer.putFloat(0);

        float time = (System.currentTimeMillis() % 100000L) / 1000.0f;
        dataBuffer.putFloat(time);
        dataBuffer.putFloat(iceIntensity);
        dataBuffer.putFloat(frostScale);
        dataBuffer.putFloat(crackIntensity);

        dataBuffer.putFloat(smokeAmount);
        dataBuffer.putFloat(smokeScale);
        dataBuffer.putFloat(smokeSpeed);
        dataBuffer.putFloat(smokeReach);

        dataBuffer.flip();
    }

    public void close() {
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
        initialized = false;
    }
}
