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

public class ShaderEspOutlinePipeline {

    private static final int MAX_MIPS = 5;
    private static final int UBO_SIZE = 112;

    private static final Identifier VSH = Identifier.fromNamespaceAndPath("client", "core/shader_esp_glow");

    private static final RenderPipeline DOWN_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/shader_esp_down"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/shader_esp_down"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("EspKawaseData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline UP_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/shader_esp_up"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/shader_esp_up"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("EspKawaseData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline COMBINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/shader_esp_combine"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.fromNamespaceAndPath("client", "core/shader_esp_combine"))
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("EspData", UniformType.UNIFORM_BUFFER)
                    .withSampler("maskTexture")
                    .withSampler("glowTexture")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    public static final class Params {
        public int color = 0xFF00FFFF;
        public int friendColor = 0xFF55FF55;
        public boolean friendEnabled = true;
        public float opacity = 1.0f;
        public float saturation = 1.0f;

        public boolean glowEnabled = true;
        public float glowRadius = 0.5f;
        public float glowStrength = 1.4f;
        public float glowFalloff = 1.2f;

        public boolean fillEnabled = true;
        public float fillOpacity = 0.35f;
        public float innerGlow = 0.5f;

        public boolean outlineEnabled = true;
        public int outlineWidth = 2;
        public int outlineMode = 0;
        public float outlineStrength = 1.5f;
        public float outlineWhite = 0.5f;

        public boolean pulseEnabled = false;
        public float pulseSpeed = 1.0f;
        public float pulseAmount = 0.3f;

        public boolean shimmerEnabled = true;
        public float shimmerWidth = 0.04f;
        public float shimmerPeriodSec = 5.0f;
        public float shimmerBrightness = 0.8f;
    }

    private final GpuTexture[] mipTextures = new GpuTexture[MAX_MIPS];
    private final GpuTextureView[] mipViews = new GpuTextureView[MAX_MIPS];
    private final int[] mipWidths = new int[MAX_MIPS];
    private final int[] mipHeights = new int[MAX_MIPS];

    private GpuBuffer kawaseBuffer;
    private GpuBuffer espBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer kawaseData;
    private ByteBuffer espData;

    private boolean initialized = false;
    private int lastWidth = 0;
    private int lastHeight = 0;

    private void ensureInitialized() {
        if (initialized) return;

        kawaseData = MemoryUtil.memAlloc(16);
        espData = MemoryUtil.memAlloc(UBO_SIZE);

        ByteBuffer dummy = MemoryUtil.memAlloc(4);
        dummy.putInt(0);
        dummy.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:shader_esp_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummy
        );
        MemoryUtil.memFree(dummy);

        kawaseBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:shader_esp_kawase_ubo",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                16
        );
        espBuffer = RenderSystem.getDevice().createBuffer(
                () -> "minecraft:shader_esp_ubo",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                UBO_SIZE
        );

        initialized = true;
    }

    private void ensureMips(int width, int height) {
        if (width == lastWidth && height == lastHeight && mipTextures[0] != null) return;

        cleanupMips();

        int w = width;
        int h = height;
        for (int i = 0; i < MAX_MIPS; i++) {
            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);
            mipWidths[i] = w;
            mipHeights[i] = h;
            final int fw = w, fh = h, idx = i;
            mipTextures[i] = RenderSystem.getDevice().createTexture(
                    () -> "minecraft:shader_esp_mip_" + idx,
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
        for (int i = 0; i < MAX_MIPS; i++) {
            if (mipViews[i] != null) { mipViews[i].close(); mipViews[i] = null; }
            if (mipTextures[i] != null) { mipTextures[i].close(); mipTextures[i] = null; }
        }
    }

    private void writeKawaseUbo(CommandEncoder encoder, float halfPixelX, float halfPixelY, float offset) {
        kawaseData.clear();
        kawaseData.putFloat(halfPixelX);
        kawaseData.putFloat(halfPixelY);
        kawaseData.putFloat(offset);
        kawaseData.putFloat(0);
        kawaseData.flip();
        encoder.writeToBuffer(kawaseBuffer.slice(), kawaseData);
    }

    private void writeEspUbo(CommandEncoder encoder, int width, int height, Params p) {
        espData.clear();

        putRgb(p.color);
        espData.putFloat(clamp(p.opacity, 0f, 1f));

        putRgb(p.friendColor);
        espData.putFloat(p.friendEnabled ? 1f : 0f);

        espData.putFloat(1f / width);
        espData.putFloat(1f / height);
        espData.putFloat(Math.max(0, Math.min(5, p.outlineWidth)));
        espData.putFloat(p.outlineMode);

        espData.putFloat(Math.max(0f, p.glowStrength));
        espData.putFloat(Math.max(0.05f, p.glowFalloff));
        espData.putFloat(Math.max(0f, p.fillOpacity));
        espData.putFloat(Math.max(0f, p.innerGlow));

        espData.putFloat(Math.max(0f, p.outlineStrength));
        espData.putFloat(clamp(p.outlineWhite, 0f, 1f));
        espData.putFloat(p.glowEnabled ? 1f : 0f);
        espData.putFloat(p.fillEnabled ? 1f : 0f);

        espData.putFloat(phase(p.shimmerPeriodSec));
        espData.putFloat(p.shimmerEnabled ? 1f : 0f);
        espData.putFloat(Math.max(0.005f, p.shimmerWidth));
        espData.putFloat(Math.max(0f, p.shimmerBrightness));

        espData.putFloat(p.pulseEnabled ? clamp(p.pulseAmount, 0f, 1f) : 0f);
        espData.putFloat(phase(1f / Math.max(0.05f, p.pulseSpeed)));
        espData.putFloat(Math.max(0f, p.saturation));
        espData.putFloat(p.outlineEnabled ? 1f : 0f);

        espData.flip();
        encoder.writeToBuffer(espBuffer.slice(), espData);
    }

    private void putRgb(int argb) {
        espData.putFloat(((argb >> 16) & 0xFF) / 255f);
        espData.putFloat(((argb >> 8) & 0xFF) / 255f);
        espData.putFloat((argb & 0xFF) / 255f);
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }

    private static float phase(float periodSec) {
        long periodMs = Math.max(1L, (long) (periodSec * 1000f));
        return (System.currentTimeMillis() % periodMs) / (float) periodMs;
    }

    public void render(GpuTextureView maskView, GpuTextureView targetView, int width, int height, Params p) {
        ensureInitialized();
        ensureMips(width, height);

        float radius = clamp(p.glowRadius, 0f, 1f);
        int levels = Math.max(1, Math.min(MAX_MIPS, 1 + Math.round(radius * (MAX_MIPS - 1))));
        float upOffset = 0.5f + radius * 3.5f;

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        GpuTextureView currentInput = maskView;
        int inputW = width, inputH = height;

        for (int i = 0; i < levels; i++) {
            writeKawaseUbo(encoder, 0.5f / inputW, 0.5f / inputH, 1.0f);

            GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

            final GpuTextureView src = currentInput;
            final int fi = i;
            try (RenderPass rp = encoder.createRenderPass(
                    () -> "minecraft:shader_esp_down_" + fi,
                    mipViews[fi], Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
                rp.setPipeline(RenderSystem.getCompiledPipeline(DOWN_PIPELINE));
                rp.setVertexBuffer(0, dummyVertexBuffer.slice());
                rp.setUniform("Sampler0", src, linearSampler);
                RenderSystem.bindDefaultUniforms(rp);
                rp.setUniform("DynamicTransforms", dt);
                rp.setUniform("EspKawaseData", kawaseBuffer);
                rp.draw(0, 6, 0, 1);
            }

            currentInput = mipViews[i];
            inputW = mipWidths[i];
            inputH = mipHeights[i];
        }

        for (int i = levels - 1; i > 0; i--) {
            writeKawaseUbo(encoder, 0.5f / mipWidths[i], 0.5f / mipHeights[i], upOffset);

            GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

            final int fi = i;
            try (RenderPass rp = encoder.createRenderPass(
                    () -> "minecraft:shader_esp_up_" + (fi - 1),
                    mipViews[fi - 1], Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
                rp.setPipeline(RenderSystem.getCompiledPipeline(UP_PIPELINE));
                rp.setVertexBuffer(0, dummyVertexBuffer.slice());
                rp.setUniform("Sampler0", mipViews[fi], linearSampler);
                RenderSystem.bindDefaultUniforms(rp);
                rp.setUniform("DynamicTransforms", dt);
                rp.setUniform("EspKawaseData", kawaseBuffer);
                rp.draw(0, 6, 0, 1);
            }
        }

        writeEspUbo(encoder, width, height, p);

        GpuBufferSlice dt = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass rp = encoder.createRenderPass(
                () -> "minecraft:shader_esp_combine",
                targetView, Optional.empty())) {
            rp.setPipeline(RenderSystem.getCompiledPipeline(COMBINE_PIPELINE));
            rp.setVertexBuffer(0, dummyVertexBuffer.slice());
            rp.setUniform("maskTexture", maskView, linearSampler);
            rp.setUniform("glowTexture", mipViews[0], linearSampler);
            RenderSystem.bindDefaultUniforms(rp);
            rp.setUniform("DynamicTransforms", dt);
            rp.setUniform("EspData", espBuffer);
            rp.draw(0, 6, 0, 1);
        }
    }

    public void close() {
        cleanupMips();
        if (kawaseBuffer != null) { kawaseBuffer.close(); kawaseBuffer = null; }
        if (espBuffer != null) { espBuffer.close(); espBuffer = null; }
        if (dummyVertexBuffer != null) { dummyVertexBuffer.close(); dummyVertexBuffer = null; }
        if (kawaseData != null) { MemoryUtil.memFree(kawaseData); kawaseData = null; }
        if (espData != null) { MemoryUtil.memFree(espData); espData = null; }
        initialized = false;
        lastWidth = 0;
        lastHeight = 0;
    }
}
