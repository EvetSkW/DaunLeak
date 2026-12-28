package daunleak.base.utils.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class CircleProgressPipeline extends UniformArrayPipeline {

    private static final Identifier PIPELINE_ID = Identifier.fromNamespaceAndPath("client", "pipeline/circle_progress");
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("client", "core/circle_progress");
    private static final Identifier FRAGMENT_SHADER = Identifier.fromNamespaceAndPath("client", "core/circle_progress");

    private static final RenderPipeline PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(daunleak.base.utils.render.PipelineSnippets.EMPTY_VERTEX_FORMAT, PrimitiveTopology.TRIANGLES)
                    .withUniform("CircleData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int MAX_CIRCLES = 64;
    private static final int CIRCLE_SIZE = 4 * 16;
    private static final int UNIFORM_RING = 32;

    public CircleProgressPipeline() {
        super("circle_progress", PIPELINE, "CircleData", MAX_CIRCLES, CIRCLE_SIZE, UNIFORM_RING);
    }

    @Override
    public int batchLayer() {
        return 0;
    }

    public void draw(float centerX, float centerY, float radius, float thickness, float progress, int color) {
        if (radius <= 0F || thickness <= 0F) return;

        Minecraft client = Minecraft.getInstance();
        if (daunleak.base.utils.render.RenderTargets.main(client) == null) return;

        ByteBuffer dataBuffer = beginItem();

        float padding = thickness * 0.75F + 1F;
        float size = (radius + padding) * 2F;
        float drawX = centerX - size / 2F;
        float drawY = centerY - size / 2F;

        dataBuffer.putFloat(drawX);
        dataBuffer.putFloat(drawY);
        dataBuffer.putFloat(size);
        dataBuffer.putFloat(size);

        dataBuffer.putFloat(radius + padding);
        dataBuffer.putFloat(radius);
        dataBuffer.putFloat(thickness);
        dataBuffer.putFloat(Math.max(0F, Math.min(1F, progress)));

        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255F);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255F);
        dataBuffer.putFloat((color & 0xFF) / 255F);
        dataBuffer.putFloat(((color >> 24) & 0xFF) / 255F);

        dataBuffer.putFloat(0F);
        dataBuffer.putFloat(0F);
        dataBuffer.putFloat(0F);
        dataBuffer.putFloat(0F);

        endItem();
    }
}
