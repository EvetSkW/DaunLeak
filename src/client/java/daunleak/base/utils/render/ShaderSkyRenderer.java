package daunleak.base.utils.render;

import java.util.Optional;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import daunleak.base.module.impl.render.ShaderSky;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.awt.Color;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class ShaderSkyRenderer {

    private static final Identifier SHADER_PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/shader_sky");
    private static final Identifier BLUR_PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/shader_sky_blur");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/shader_sky");
    private static final Identifier FULLSCREEN_VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/shader_sky_fullscreen");
    private static final Identifier SHADER_FRAGMENT = Identifier.fromNamespaceAndPath("client", "core/shader_sky");
    private static final Identifier BLUR_FRAGMENT = Identifier.fromNamespaceAndPath("client", "core/shader_sky_blur");

    private static final RenderPipeline SHADER_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(SHADER_PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(SHADER_FRAGMENT)
                    .withVertexFormat(DefaultVertexFormat.POSITION, PrimitiveTopology.TRIANGLES)
                    .withUniform("ShaderSkyData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline BLUR_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(BLUR_PIPELINE_ID)
                    .withVertexShader(FULLSCREEN_VERTEX_SHADER)
                    .withFragmentShader(BLUR_FRAGMENT)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("ShaderSkyData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int BUFFER_SIZE = 96;

    private static ShaderSkyRenderer instance;

    private final Minecraft client;
    private final KawaseBlurPipeline blurPipeline = new KawaseBlurPipeline();
    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private GpuBuffer celestialVertexBuffer;
    private ByteBuffer dataBuffer;
    private boolean initialized = false;
    private boolean enabled = false;
    private long startTime = System.currentTimeMillis();

    public ShaderSkyRenderer() {
        client = Minecraft.getInstance();
        instance = this;
    }

    public static ShaderSkyRenderer getInstance() {
        if (instance == null) {
            instance = new ShaderSkyRenderer();
        }
        return instance;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            ensureInitialized();
            startTime = System.currentTimeMillis();
        }
    }

    private void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummy = MemoryUtil.memAlloc(4);
        dummy.putInt(0);
        dummy.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:shader_sky_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummy
        );
        MemoryUtil.memFree(dummy);

        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:shader_sky_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                BUFFER_SIZE
        );

        ByteBuffer celestialVertices = createCelestialQuad();
        celestialVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:shader_sky_celestial_vertex",
                GpuBuffer.USAGE_VERTEX,
                celestialVertices
        );
        MemoryUtil.memFree(celestialVertices);

        initialized = true;
    }

    public void renderSky() {
        ShaderSky module = ShaderSky.getInstance();
        if (!enabled || module == null || !module.isEnabled()) return;
        if (!module.mode.is("Blur")) return;

        RenderTarget framebuffer = daunleak.base.utils.render.RenderTargets.main(client);
        if (framebuffer == null || framebuffer.getColorTextureView() == null) return;

        ensureInitialized();

        renderBlur(framebuffer, module);
    }

    public void renderWorldSky(String effect, int color1, int color2, float speed, float intensity) {
        RenderTarget framebuffer = daunleak.base.utils.render.RenderTargets.main(client);
        if (framebuffer == null || framebuffer.getColorTextureView() == null) return;

        ensureInitialized();
        writeWorldSkyUniforms(framebuffer.width, framebuffer.height, effect, color1, color2, speed, intensity);
        drawSkybox(framebuffer);
    }

    public void renderCelestialShader() {
        ShaderSky module = ShaderSky.getInstance();
        if (!enabled || module == null || !module.isEnabled() || module.mode.is("Blur")) return;

        RenderTarget framebuffer = daunleak.base.utils.render.RenderTargets.main(client);
        if (framebuffer == null || framebuffer.getColorTextureView() == null) return;

        ensureInitialized();
        writeUniforms(framebuffer.width, framebuffer.height, module);
        drawSkybox(framebuffer);
    }

    private void writeWorldSkyUniforms(int width, int height, String effect, int color1, int color2, float speed, float intensity) {
        float alpha = 1.0f;
        Color c1 = new Color(color1, true);
        Color c2 = new Color(color2, true);
        Color accentColor = Color.WHITE;

        dataBuffer.clear();
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat((System.currentTimeMillis() - startTime) / 1000.0f);
        dataBuffer.putFloat(alpha);
        putColor(dataBuffer, c1, alpha);
        putColor(dataBuffer, c2, alpha);
        putColor(dataBuffer, accentColor, alpha);
        dataBuffer.putFloat(getModeId(effect));
        dataBuffer.putFloat(speed);
        dataBuffer.putFloat(1.1f);
        dataBuffer.putFloat(intensity);
        dataBuffer.putFloat(0.85f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.flip();

        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(), dataBuffer);
    }

    private void renderBlur(RenderTarget framebuffer, ShaderSky module) {
        if (framebuffer.getColorTexture() == null || framebuffer.getColorTextureView() == null) return;

        GpuTextureView blurred = blurPipeline.blur(
                framebuffer.getColorTexture(),
                framebuffer.getColorTextureView(),
                framebuffer.width,
                framebuffer.height,
                3,
              3
        );
        if (blurred == null) return;

        writeUniforms(framebuffer.width, framebuffer.height, module);
        drawFullscreen(framebuffer, BLUR_PIPELINE, blurred);
    }

    private void writeUniforms(int width, int height, ShaderSky module) {
        float alpha = getShaderAlpha(module);
        Color color1 = new Color(ShaderSky.geteColor1(), true);
        Color color2 = new Color(ShaderSky.geteColor2(), true);
        Color accentColor = Color.WHITE;

        dataBuffer.clear();
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat((System.currentTimeMillis() - startTime) / 1000.0f);
        dataBuffer.putFloat(alpha);
        putColor(dataBuffer, color1, alpha);
        putColor(dataBuffer, color2, alpha);
        putColor(dataBuffer, accentColor, alpha);
        dataBuffer.putFloat(getModeId(module.mode.getValue()));
        dataBuffer.putFloat(module.speed.getValue());
        dataBuffer.putFloat(module.scale.getValue());
        dataBuffer.putFloat(module.intensity.getValue());
        dataBuffer.putFloat(module.stars.getValue());
        dataBuffer.putFloat(module.vanillaSky.getValue() ? 1.0f : 0.0f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.putFloat(0.0f);
        dataBuffer.flip();

        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(), dataBuffer);
    }

    private void drawSkybox(RenderTarget framebuffer) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:shader_sky_pass",
                framebuffer.getColorTextureView(),
                Optional.empty(),
                framebuffer.getDepthTextureView(),
                java.util.OptionalDouble.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(SHADER_PIPELINE));
            renderPass.setVertexBuffer(0, celestialVertexBuffer.slice());
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", transforms);
            renderPass.setUniform("ShaderSkyData", uniformBuffer);
            renderPass.draw(0, 36, 0, 1);
        }
    }

    private static void putColor(ByteBuffer buffer, Color color, float opacity) {
        buffer.putFloat(color.getRed() / 255.0f);
        buffer.putFloat(color.getGreen() / 255.0f);
        buffer.putFloat(color.getBlue() / 255.0f);
        buffer.putFloat(color.getAlpha() / 255.0f * opacity);
    }

    private static int getModeId(String mode) {
        if (mode == null) return 0;
        return switch (mode) {
            case "Deep Space", "Night" -> 1;
            case "Snow" -> 2;
            case "Nebula", "Sky" -> 3;
            case "Plasma", "Star" -> 4;
            case "Glow" -> 5;
            default -> 0;
        };
    }

    private static float getShaderAlpha(ShaderSky module) {
        if (module.mode.is("Blur")) {
            return module.intensity.getValue();
        }
        if (module.vanillaSky.getValue()) {
            return 0.78f;
        }
        return 1.0f;
    }

    private void drawFullscreen(RenderTarget framebuffer, RenderPipeline pipeline, GpuTextureView texture) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:shader_sky_pass",
                framebuffer.getColorTextureView(),
                Optional.empty(),
                framebuffer.getDepthTextureView(),
                java.util.OptionalDouble.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            renderPass.setVertexBuffer(0, dummyVertexBuffer.slice());
            if (texture != null) {
                GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                renderPass.setUniform("Sampler0", texture, sampler);
            }

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", transforms);
            renderPass.setUniform("ShaderSkyData", uniformBuffer);
            renderPass.draw(0, 6, 0, 1);
        }
    }

    private static ByteBuffer createCelestialQuad() {
        float s = 512.0f;
        float[] vertices = new float[] {
                -s, -s, -s,  s, -s, -s,  s,  s, -s,
                -s, -s, -s,  s,  s, -s, -s,  s, -s,

                s, -s,  s, -s, -s,  s, -s,  s,  s,
                s, -s,  s, -s,  s,  s,  s,  s,  s,

                -s, -s,  s, -s, -s, -s, -s,  s, -s,
                -s, -s,  s, -s,  s, -s, -s,  s,  s,

                s, -s, -s,  s, -s,  s,  s,  s,  s,
                s, -s, -s,  s,  s,  s,  s,  s, -s,

                -s,  s, -s,  s,  s, -s,  s,  s,  s,
                -s,  s, -s,  s,  s,  s, -s,  s,  s,

                -s, -s,  s,  s, -s,  s,  s, -s, -s,
                -s, -s,  s,  s, -s, -s, -s, -s, -s
        };
        ByteBuffer buffer = MemoryUtil.memAlloc(vertices.length * Float.BYTES);
        for (float vertex : vertices) {
            buffer.putFloat(vertex);
        }
        buffer.flip();
        return buffer;
    }

    public void invalidate() {
        enabled = false;
        close();
    }

    public void close() {
        if (uniformBuffer != null) { uniformBuffer.close(); uniformBuffer = null; }
        if (dummyVertexBuffer != null) { dummyVertexBuffer.close(); dummyVertexBuffer = null; }
        if (celestialVertexBuffer != null) { celestialVertexBuffer.close(); celestialVertexBuffer = null; }
        if (dataBuffer != null) { MemoryUtil.memFree(dataBuffer); dataBuffer = null; }
        blurPipeline.close();
        initialized = false;
    }
}
