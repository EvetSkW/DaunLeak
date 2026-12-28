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

public class BurningHandsPipeline {

    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            BlendFactor.ONE, BlendFactor.ZERO,
            BlendFactor.ONE, BlendFactor.ZERO
    );

    private static final BlendFunction ADDITIVE_BLEND = new BlendFunction(
            BlendFactor.ONE, BlendFactor.ONE,
            BlendFactor.ZERO, BlendFactor.ONE
    );

    private static final RenderPipeline GLOW_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/burn_glow"))
                    .withVertexShader(Identifier.fromNamespaceAndPath("client", "core/burn_glow"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/burn_glow"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
                    .withSampler("HandSampler")
                    .withSampler("MaskSampler")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline TRAIL_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/burn_trail"))
                    .withVertexShader(Identifier.fromNamespaceAndPath("client", "core/burn_trail"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/burn_trail"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
                    .withSampler("TrailSampler")
                    .withSampler("GlowSampler")
                    .withSampler("HandSampler")
                    .withSampler("MaskSampler")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline COMPOSITE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/burn_composite"))
                    .withVertexShader(Identifier.fromNamespaceAndPath("client", "core/burn_composite"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/burn_composite"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
                    .withSampler("MaskSampler")
                    .withSampler("GlowSampler")
                    .withSampler("TrailSampler")
                    .withBlend(ADDITIVE_BLEND)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int BUFFER_SIZE = 64;

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private boolean initialized = false;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:burn_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);

        initialized = true;
    }

    public void updateUniforms(int width, int height, boolean fillMode,
                               float radiusPx, float strength, float flameSpeed, float colorMix,
                               float decay, float flameHeightPx, float flowSpeed, float trailStrength,
                               int fireColorRgb, float glowStrength) {
        ensureInitialized();

        dataBuffer.clear();
        float time = (System.currentTimeMillis() % 100000L) / 1000.0f;

        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat(time);
        dataBuffer.putFloat(fillMode ? 1.0f : 0.0f);

        dataBuffer.putFloat(radiusPx);
        dataBuffer.putFloat(strength);
        dataBuffer.putFloat(flameSpeed);
        dataBuffer.putFloat(colorMix);

        dataBuffer.putFloat(decay);
        dataBuffer.putFloat(flameHeightPx);
        dataBuffer.putFloat(flowSpeed);
        dataBuffer.putFloat(trailStrength);

        dataBuffer.putFloat(((fireColorRgb >> 16) & 0xFF) / 255.0f);
        dataBuffer.putFloat(((fireColorRgb >> 8) & 0xFF) / 255.0f);
        dataBuffer.putFloat((fireColorRgb & 0xFF) / 255.0f);
        dataBuffer.putFloat(glowStrength);

        dataBuffer.flip();

        int size = dataBuffer.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < size) {
            if (uniformBuffer != null) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "minecraft:burn_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    size
            );
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);
    }

    public void renderGlow(GpuTextureView targetView, GpuTextureView handView, GpuTextureView maskView) {
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "minecraft:burn_glow_pass", targetView, Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(GLOW_PIPELINE));
            pass.setVertexBuffer(0, dummyVertexBuffer.slice());
            pass.setUniform("HandSampler", handView, sampler);
            pass.setUniform("MaskSampler", maskView, sampler);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", dynamicTransforms);
            pass.setUniform("BurnData", uniformBuffer);
            pass.draw(0, 6, 0, 1);
        }
    }

    public void renderTrail(GpuTextureView targetView, GpuTextureView prevTrailView,
                            GpuTextureView glowView, GpuTextureView handView, GpuTextureView maskView) {
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "minecraft:burn_trail_pass", targetView, Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(TRAIL_PIPELINE));
            pass.setVertexBuffer(0, dummyVertexBuffer.slice());
            pass.setUniform("TrailSampler", prevTrailView, sampler);
            pass.setUniform("GlowSampler", glowView, sampler);
            pass.setUniform("HandSampler", handView, sampler);
            pass.setUniform("MaskSampler", maskView, sampler);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", dynamicTransforms);
            pass.setUniform("BurnData", uniformBuffer);
            pass.draw(0, 6, 0, 1);
        }
    }

    public void composite(GpuTextureView targetView, GpuTextureView maskView,
                          GpuTextureView glowView, GpuTextureView trailView) {
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "minecraft:burn_composite_pass", targetView, Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(COMPOSITE_PIPELINE));
            pass.setVertexBuffer(0, dummyVertexBuffer.slice());
            pass.setUniform("MaskSampler", maskView, sampler);
            pass.setUniform("GlowSampler", glowView, sampler);
            pass.setUniform("TrailSampler", trailView, sampler);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", dynamicTransforms);
            pass.setUniform("BurnData", uniformBuffer);
            pass.draw(0, 6, 0, 1);
        }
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
