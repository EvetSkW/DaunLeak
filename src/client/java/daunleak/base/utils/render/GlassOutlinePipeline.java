package daunleak.base.utils.render;

import java.util.Optional;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class GlassOutlinePipeline {

    private static final int MIP_LEVELS = 3;

    private static final Identifier DOWN_PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/glass_outline_down");
    private static final Identifier DOWN_VSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline");
    private static final Identifier DOWN_FSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline_down");

    private static final Identifier UP_PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/glass_outline_up");
    private static final Identifier UP_VSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline");
    private static final Identifier UP_FSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline_up");

    private static final Identifier COMBINE_PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/glass_outline_combine");
    private static final Identifier COMBINE_VSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline");
    private static final Identifier COMBINE_FSH = Identifier.fromNamespaceAndPath("client", "core/glass_outline_combine");

    private static final RenderPipeline DOWN_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(DOWN_PIPELINE_ID)
                    .withVertexShader(DOWN_VSH)
                    .withFragmentShader(DOWN_FSH)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("KawaseOutlineData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline UP_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(UP_PIPELINE_ID)
                    .withVertexShader(UP_VSH)
                    .withFragmentShader(UP_FSH)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("KawaseOutlineData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline COMBINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(COMBINE_PIPELINE_ID)
                    .withVertexShader(COMBINE_VSH)
                    .withFragmentShader(COMBINE_FSH)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
                    .withSampler("maskTexture")
                    .withSampler("glowTexture")
                    .withSampler("sceneTexture")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private final GpuTexture[] mipTextures = new GpuTexture[MIP_LEVELS];
    private final GpuTextureView[] mipViews = new GpuTextureView[MIP_LEVELS];
    private final int[] mipWidths = new int[MIP_LEVELS];
    private final int[] mipHeights = new int[MIP_LEVELS];

    private static final int MAX_FRIEND_RECTS = 8;

    private static final int PASS_COUNT = MIP_LEVELS + (MIP_LEVELS - 1);

    private GpuBuffer[] kawaseBuffers;
    private GpuBuffer combineBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer kawaseData;
    private ByteBuffer combineData;

    private boolean initialized = false;
    private int lastWidth = 0;
    private int lastHeight = 0;
    private boolean shimmerEnabled = true;
    private float shimmerWidth = 0.04f;
    private float shimmerPeriodSec = 5.0f;

    private final float[] friendRects = new float[MAX_FRIEND_RECTS * 4];
    private int friendCount = 0;

    public void setShimmerEnabled(boolean enabled) { this.shimmerEnabled = enabled; }
    public void setShimmerWidth(float width) { this.shimmerWidth = Math.max(0.005f, width); }
    public void setShimmerPeriodSec(float sec) { this.shimmerPeriodSec = Math.max(0.5f, sec); }
    public void setFriendRects(float[] rects, int count) {
        this.friendCount = Math.min(count, MAX_FRIEND_RECTS);
        System.arraycopy(rects, 0, this.friendRects, 0, this.friendCount * 4);
    }

    public GlassOutlinePipeline() {
    }

    private void ensureInitialized() {
        if (initialized) return;

        kawaseData = MemoryUtil.memAlloc(16);
        combineData = MemoryUtil.memAlloc(208);

        ByteBuffer dummy = MemoryUtil.memAlloc(4);
        dummy.putInt(0);
        dummy.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:glass_outline_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummy
        );
        MemoryUtil.memFree(dummy);

        kawaseBuffers = new GpuBuffer[PASS_COUNT];
        for (int i = 0; i < PASS_COUNT; i++) {
            final int idx = i;
            kawaseBuffers[i] = RenderSystem.getDevice().createBuffer(
                    () -> "minecraft:glass_outline_kawase_ubo_" + idx,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    16
            );
        }

        combineBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:glass_outline_combine_ubo",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                208
        );

        initialized = true;
    }

    private void ensureMips(int width, int height) {
        if (width == lastWidth && height == lastHeight && mipTextures[0] != null) return;

        cleanupMips();

        int w = width;
        int h = height;
        for (int i = 0; i < MIP_LEVELS; i++) {
            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);
            mipWidths[i] = w;
            mipHeights[i] = h;
            final int fw = w, fh = h, idx = i;
            mipTextures[i] = RenderSystem.getDevice().createTexture(
                    () -> "minecraft:glass_outline_mip_" + idx,
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    GpuFormat.RGBA8_UNORM,
                    fw, fh, 1, 1
            );
            mipViews[i] = RenderSystem.getDevice().createTextureView(mipTextures[i]);
        }

        lastWidth = width;
        lastHeight = height;
    }

    private void cleanupMips() {
        for (int i = 0; i < MIP_LEVELS; i++) {
            if (mipViews[i] != null) { mipViews[i].close(); mipViews[i] = null; }
            if (mipTextures[i] != null) { mipTextures[i].close(); mipTextures[i] = null; }
        }
    }

    private void writeKawaseUbo(CommandEncoder encoder, GpuBuffer buffer, float halfPixelX, float halfPixelY, float offset) {
        kawaseData.clear();
        kawaseData.putFloat(halfPixelX);
        kawaseData.putFloat(halfPixelY);
        kawaseData.putFloat(offset);
        kawaseData.putFloat(0);
        kawaseData.flip();
        encoder.writeToBuffer(buffer.slice(), kawaseData);
    }

    private void writeCombineUbo(CommandEncoder encoder, int width, int height,
                                 int fillColor, int outlineColor, int outlineWidth, int glowMode,
                                 float shimmerT, boolean useItemColor, float itemColorReach) {
        combineData.clear();
        putColor(fillColor);
        putColor(outlineColor);
        combineData.putFloat(1.0f / width); combineData.putFloat(1.0f / height);
        combineData.putFloat(outlineWidth); combineData.putFloat(friendCount);
        combineData.putFloat(glowMode); combineData.putFloat(0);
        combineData.putFloat(shimmerT); combineData.putFloat(shimmerEnabled ? 1.0f : 0.0f);
        combineData.putFloat(shimmerWidth); combineData.putFloat(useItemColor ? 1.0f : 0.0f); combineData.putFloat(itemColorReach); combineData.putFloat(0);

        for (int i = 0; i < MAX_FRIEND_RECTS; i++) {
            int base = i * 4;
            if (i < friendCount) {
                combineData.putFloat(friendRects[base]);
                combineData.putFloat(friendRects[base + 1]);
                combineData.putFloat(friendRects[base + 2]);
                combineData.putFloat(friendRects[base + 3]);
            } else {
                combineData.putFloat(0); combineData.putFloat(0);
                combineData.putFloat(0); combineData.putFloat(0);
            }
        }
        combineData.flip();
        encoder.writeToBuffer(combineBuffer.slice(), combineData);
    }

    private void putColor(int argb) {
        combineData.putFloat(((argb >> 16) & 0xFF) / 255f);
        combineData.putFloat(((argb >>  8) & 0xFF) / 255f);
        combineData.putFloat(( argb        & 0xFF) / 255f);
        combineData.putFloat(((argb >> 24) & 0xFF) / 255f);
    }

    public void renderOutline(GpuTextureView maskView, GpuTextureView targetView,
                              int width, int height, float glowStrength, int outlineWidth,
                              int glowMode, int fillColor, int outlineColor) {

        renderOutline(maskView, targetView, width, height, glowStrength, outlineWidth,
                glowMode, fillColor, outlineColor, maskView, false);
    }

    public void renderOutline(GpuTextureView maskView, GpuTextureView targetView,
                              int width, int height, float glowStrength, int outlineWidth,
                              int glowMode, int fillColor, int outlineColor,
                              GpuTextureView sceneView, boolean useItemColor) {
        ensureInitialized();
        ensureMips(width, height);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        GpuTextureView currentInput = maskView;
        int inputW = width, inputH = height;
        int uboIdx = 0;

        for (int i = 0; i < MIP_LEVELS; i++) {
            GpuBuffer ubo = kawaseBuffers[uboIdx++];
            writeKawaseUbo(encoder, ubo, 0.5f / inputW, 0.5f / inputH, 1.0f);

            GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

            final GpuTextureView src = currentInput;
            final int fi = i;
            try (RenderPass rp = encoder.createRenderPass(
                    () -> "minecraft:glass_outline_down_" + fi,
                    mipViews[fi], Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
                rp.setPipeline(RenderSystem.getCompiledPipeline(DOWN_PIPELINE));
                rp.setVertexBuffer(0, dummyVertexBuffer.slice());
                rp.setUniform("Sampler0", src, linearSampler);
                RenderSystem.bindDefaultUniforms(rp);
                rp.setUniform("DynamicTransforms", dt);
                rp.setUniform("KawaseOutlineData", ubo);
                rp.draw(0, 6, 0, 1);
            }

            currentInput = mipViews[i];
            inputW = mipWidths[i];
            inputH = mipHeights[i];
        }

        for (int i = MIP_LEVELS - 1; i > 0; i--) {
            float rawOffset = Math.max(0.5f, glowStrength / 4.0f);
            float offset = Math.min(rawOffset, 4.0f);

            GpuBuffer ubo = kawaseBuffers[uboIdx++];
            writeKawaseUbo(encoder, ubo, 0.5f / mipWidths[i], 0.5f / mipHeights[i], offset);

            GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

            final int fi = i;
            try (RenderPass rp = encoder.createRenderPass(
                    () -> "minecraft:glass_outline_up_" + (fi - 1),
                    mipViews[fi - 1], Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
                rp.setPipeline(RenderSystem.getCompiledPipeline(UP_PIPELINE));
                rp.setVertexBuffer(0, dummyVertexBuffer.slice());
                rp.setUniform("Sampler0", mipViews[fi], linearSampler);
                RenderSystem.bindDefaultUniforms(rp);
                rp.setUniform("DynamicTransforms", dt);
                rp.setUniform("KawaseOutlineData", ubo);
                rp.draw(0, 6, 0, 1);
            }
        }

        long periodMs = (long)(shimmerPeriodSec * 1000f);
        float shimmerT = (System.currentTimeMillis() % periodMs) / (float) periodMs;

        float itemColorReach = Math.max(8.0f, glowStrength + (float) outlineWidth + 6.0f);
        writeCombineUbo(encoder, width, height, fillColor, outlineColor, outlineWidth, glowMode, shimmerT, useItemColor, itemColorReach);

        GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass rp = encoder.createRenderPass(
                () -> "minecraft:glass_outline_combine",
                targetView, Optional.empty())) {
            rp.setPipeline(RenderSystem.getCompiledPipeline(COMBINE_PIPELINE));
            rp.setVertexBuffer(0, dummyVertexBuffer.slice());
            rp.setUniform("maskTexture", maskView, linearSampler);
            rp.setUniform("glowTexture", mipViews[0], linearSampler);
            rp.setUniform("sceneTexture", sceneView, linearSampler);
            RenderSystem.bindDefaultUniforms(rp);
            rp.setUniform("DynamicTransforms", dt);
            rp.setUniform("OutlineData", combineBuffer);
            rp.draw(0, 6, 0, 1);
        }
    }

    public void close() {
        cleanupMips();
        if (kawaseBuffers != null) {
            for (GpuBuffer buf : kawaseBuffers) {
                if (buf != null) buf.close();
            }
            kawaseBuffers = null;
        }
        if (combineBuffer != null) { combineBuffer.close(); combineBuffer = null; }
        if (dummyVertexBuffer != null) { dummyVertexBuffer.close(); dummyVertexBuffer = null; }
        if (kawaseData != null) { MemoryUtil.memFree(kawaseData); kawaseData = null; }
        if (combineData != null) { MemoryUtil.memFree(combineData); combineData = null; }
        initialized = false;
        lastWidth = 0;
        lastHeight = 0;
    }
}
