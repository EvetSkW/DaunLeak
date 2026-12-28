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
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class MainMenuShaderRenderer {

    private static final Identifier PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/main_menu_grid");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/main_menu_grid");
    private static final Identifier FRAGMENT_SHADER = Identifier.fromNamespaceAndPath("client", "core/main_menu_grid");

    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final float FIXED_GUI_SCALE = 2.0f;
    private static final int BUFFER_SIZE = 64;

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("MainMenuGridData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final MainMenuShaderRenderer INSTANCE = new MainMenuShaderRenderer();

    public static MainMenuShaderRenderer getInstance() {
        return INSTANCE;
    }

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private boolean initialized;
    private long startTime = System.currentTimeMillis();

    private void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:main_menu_grid_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);

        initialized = true;
    }

    public void draw(float alpha) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getWindow() == null) return;
        double mouseX = client.mouseHandler.xpos() / client.getWindow().getGuiScale();
        double mouseY = client.mouseHandler.ypos() / client.getWindow().getGuiScale();
        draw((float) mouseX, (float) mouseY, alpha);
    }

    public void draw(float mouseX, float mouseY, float alpha) {
        if (alpha <= 0.01f) return;

        Minecraft client = Minecraft.getInstance();
        if (client == null || daunleak.base.utils.render.RenderTargets.main(client) == null || client.getWindow() == null) return;

        ensureInitialized();

        DrawBatcher.flushPending();

        int framebufferWidth = client.getWindow().getWidth();
        int framebufferHeight = client.getWindow().getHeight();
        float fixedScreenWidth = framebufferWidth / FIXED_GUI_SCALE;
        float fixedScreenHeight = framebufferHeight / FIXED_GUI_SCALE;
        float elapsedSeconds = (float) (System.currentTimeMillis() - startTime) / 1000f;

        int accent1 = daunleak.base.theme.ThemeColor.getMenuAccent1();
        int accent2 = daunleak.base.theme.ThemeColor.getMenuAccent2();
        float r1 = ((accent1 >> 16) & 0xFF) / 255.0f;
        float g1 = ((accent1 >> 8) & 0xFF) / 255.0f;
        float b1 = (accent1 & 0xFF) / 255.0f;

        float r2 = ((accent2 >> 16) & 0xFF) / 255.0f;
        float g2 = ((accent2 >> 8) & 0xFF) / 255.0f;
        float b2 = (accent2 & 0xFF) / 255.0f;

        dataBuffer.clear();
        // u_params1: resolution.x, resolution.y, guiScale, alpha
        dataBuffer.putFloat(fixedScreenWidth);
        dataBuffer.putFloat(fixedScreenHeight);
        dataBuffer.putFloat(FIXED_GUI_SCALE);
        dataBuffer.putFloat(alpha);
        // u_params2: time, mouseX, mouseY, extra
        dataBuffer.putFloat(elapsedSeconds);
        dataBuffer.putFloat(mouseX);
        dataBuffer.putFloat(mouseY);
        dataBuffer.putFloat(0f);
        // u_themeColor1: r, g, b, 1.0f
        dataBuffer.putFloat(r1);
        dataBuffer.putFloat(g1);
        dataBuffer.putFloat(b1);
        dataBuffer.putFloat(1.0f);
        // u_themeColor2: r, g, b, 1.0f
        dataBuffer.putFloat(r2);
        dataBuffer.putFloat(g2);
        dataBuffer.putFloat(b2);
        dataBuffer.putFloat(1.0f);
        dataBuffer.flip();

        uploadAndDraw(client);
    }

    private void uploadAndDraw(Minecraft client) {
        int size = dataBuffer.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < size) {
            if (uniformBuffer != null) {
                uniformBuffer.close();
            }
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "client:main_menu_grid_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    size
            );
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:main_menu_grid_pass",
                daunleak.base.utils.render.RenderTargets.main(client).getColorTextureView(),
                Optional.empty(),
                daunleak.base.utils.render.RenderTargets.main(client).getDepthTextureView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            renderPass.setVertexBuffer(0, dummyVertexBuffer.slice());

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("MainMenuGridData", uniformBuffer);

            renderPass.draw(0, 6, 0, 1);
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
