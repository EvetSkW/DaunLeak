package daunleak.base.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;

public class ShaderEspRenderer {

    private ShaderEspOutlinePipeline outlinePipeline;

    public final ShaderEspOutlinePipeline.Params params = new ShaderEspOutlinePipeline.Params();

    private static ShaderEspRenderer instance;

    public ShaderEspRenderer() {
        instance = this;
    }

    public static ShaderEspRenderer getInstance() {
        if (instance == null) instance = new ShaderEspRenderer();
        return instance;
    }

    private void ensureInitialized() {
        if (outlinePipeline == null) outlinePipeline = new ShaderEspOutlinePipeline();
    }

    public void renderFromFbo(RenderTarget maskFbo, int width, int height) {
        if (maskFbo == null) return;
        ensureInitialized();

        var maskView = maskFbo.getColorTextureView();
        if (maskView == null) return;

        RenderTarget fb = daunleak.base.utils.render.RenderTargets.main(Minecraft.getInstance());
        if (fb == null || fb.getColorTextureView() == null) return;

        outlinePipeline.render(maskView, fb.getColorTextureView(), width, height, params);
    }

    public void invalidate() {
        if (outlinePipeline != null) {
            outlinePipeline.close();
            outlinePipeline = null;
        }
    }

    public void close() {
        invalidate();
    }
}
