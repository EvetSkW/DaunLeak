package daunleak.base.utils.render;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class PipelineBuilder {
    private final RenderPipeline.Builder delegate;
    private final Map<String, UniformType> customUniforms = new LinkedHashMap<>();
    private final Set<String> existingUniforms = new HashSet<>();
    private BlendFunction blend;
    private CompareOp depthTest;
    private Boolean depthWrite;
    private DepthStencilState snippetDepth;

    private PipelineBuilder(RenderPipeline.Snippet... snippets) {
        this.delegate = RenderPipeline.builder(snippets);
        for (RenderPipeline.Snippet snippet : snippets) {
            snippet.bindGroupLayouts().ifPresent(layouts -> layouts.forEach(this::recordLayout));
            snippet.depthStencilState().ifPresent(state -> this.snippetDepth = state);
        }
    }

    public static PipelineBuilder builder(RenderPipeline.Snippet... snippets) {
        return new PipelineBuilder(snippets);
    }

    public static RenderPipeline register(RenderPipeline pipeline) {
        return pipeline;
    }

    public PipelineBuilder withLocation(String location) {
        delegate.withLocation(location);
        return this;
    }

    public PipelineBuilder withLocation(Identifier location) {
        delegate.withLocation(location);
        return this;
    }

    public PipelineBuilder withVertexShader(String shader) {
        delegate.withVertexShader(shader);
        return this;
    }

    public PipelineBuilder withVertexShader(Identifier shader) {
        delegate.withVertexShader(shader);
        return this;
    }

    public PipelineBuilder withFragmentShader(String shader) {
        delegate.withFragmentShader(shader);
        return this;
    }

    public PipelineBuilder withFragmentShader(Identifier shader) {
        delegate.withFragmentShader(shader);
        return this;
    }

    public PipelineBuilder withShaderDefine(String name) {
        delegate.withShaderDefine(name);
        return this;
    }

    public PipelineBuilder withShaderDefine(String name, int value) {
        delegate.withShaderDefine(name, value);
        return this;
    }

    public PipelineBuilder withShaderDefine(String name, float value) {
        delegate.withShaderDefine(name, value);
        return this;
    }

    public PipelineBuilder withBindGroupLayout(BindGroupLayout layout) {
        delegate.withBindGroupLayout(layout);
        recordLayout(layout);
        return this;
    }

    public PipelineBuilder withVertexFormat(VertexFormat format, PrimitiveTopology topology) {
        delegate.withVertexBinding(0, format);
        delegate.withPrimitiveTopology(topology);
        return this;
    }

    public PipelineBuilder withVertexBinding(int binding, VertexFormat format) {
        delegate.withVertexBinding(binding, format);
        return this;
    }

    public PipelineBuilder withPrimitiveTopology(PrimitiveTopology topology) {
        delegate.withPrimitiveTopology(topology);
        return this;
    }

    public PipelineBuilder withUniform(String name, UniformType type) {
        if (!existingUniforms.contains(name)) {
            customUniforms.put(name, type);
        }
        return this;
    }

    public PipelineBuilder withSampler(String name) {
        return withUniform(name, UniformType.COMBINED_IMAGE_SAMPLER);
    }

    public PipelineBuilder withBlend(BlendFunction blend) {
        this.blend = blend;
        return this;
    }

    public PipelineBuilder withColorTargetState(ColorTargetState state) {
        delegate.withColorTargetState(state);
        return this;
    }

    public PipelineBuilder withDepthTestFunction(CompareOp depthTest) {
        this.depthTest = depthTest;
        return this;
    }

    public PipelineBuilder withDepthWrite(boolean depthWrite) {
        this.depthWrite = depthWrite;
        return this;
    }

    public PipelineBuilder withDepthStencilState(DepthStencilState state) {
        delegate.withDepthStencilState(state);
        return this;
    }

    public PipelineBuilder withCull(boolean cull) {
        delegate.withCull(cull);
        return this;
    }

    public PipelineBuilder withPolygonMode(PolygonMode mode) {
        delegate.withPolygonMode(mode);
        return this;
    }

    public PipelineBuilder withPushConstantSize(int size) {
        delegate.withPushConstantSize(size);
        return this;
    }

    public RenderPipeline build() {
        return apply().build();
    }

    public RenderPipeline.Snippet buildSnippet() {
        return apply().buildSnippet();
    }

    private RenderPipeline.Builder apply() {
        if (!customUniforms.isEmpty()) {
            BindGroupLayout.Builder layout = BindGroupLayout.builder();
            customUniforms.forEach(layout::withUniform);
            delegate.withBindGroupLayout(layout.build());
            customUniforms.clear();
        }
        if (blend != null) {
            delegate.withColorTargetState(new ColorTargetState(blend));
        }
        if (depthTest != null || depthWrite != null) {
            DepthStencilState base = snippetDepth != null ? snippetDepth : DepthStencilState.DEFAULT;
            delegate.withDepthStencilState(new DepthStencilState(
                    depthTest != null ? depthTest : base.depthTest(),
                    depthWrite != null ? depthWrite : base.writeDepth()
            ));
        }
        return delegate;
    }

    private void recordLayout(BindGroupLayout layout) {
        layout.uniforms().forEach(uniform -> existingUniforms.add(uniform.name()));
    }
}
