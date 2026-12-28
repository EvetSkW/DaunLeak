package daunleak.base.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventJump;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@ModuleInfo(
        name = "Jump Circle",
        desc = "Красивые круги на земле при прыжках",
        category = Category.RENDER
)
public class JumpCircle extends Module implements ModulePreview {
    private final List<Circle> circles = new ArrayList<>();

    public ButtonSetting previewButton = PreviewSettings.button(this);
    public SliderSetting size_c = new SliderSetting(this, "Размер", 1, 0.2F, 3, 0.1F);

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 3.5F, 0F, 2F);

    BufferAllocator allocator = new BufferAllocator(1 << 18);

    private static final RenderPipeline TEXTURED_QUADS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/world/textured_quads"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    @EventHandler
    public void onJump(EventJump e) {
        if (mc.player != null) {
            circles.add(new Circle(mc.player.getEntityPos().add(0, 0.05, 0)));
        }
    }

    @Override
    public PreviewSettings previewSettings() {
        return previewSettings;
    }

    @Override
    public void previewSpawn(PreviewContext ctx) {
        circles.add(new Circle(ctx.anchor().add(0, 0.05, 0)));
    }

    @Override
    public void previewStop() {
        circles.clear();
    }

    @EventHandler
    public void onRender(EventRender3D e) {
        if (circles.isEmpty()) {
            return;
        }

        circles.removeIf(c -> System.currentTimeMillis() - c.time > 1500);

        if (circles.isEmpty()) {
            return;
        }
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        MatrixStack pose = e.getMatrixStack();

        for (Circle c : circles) {
            c.animation.update();
            c.scaleAnim.update();

            float alphaProgress = (float) c.animation.get();
            float scaleProgress = (float) c.scaleAnim.get();

            double posX = c.vector3d.x - mc.gameRenderer.getCamera().getCameraPos().x;
            double posY = c.vector3d.y - mc.gameRenderer.getCamera().getCameraPos().y;
            double posZ = c.vector3d.z - mc.gameRenderer.getCamera().getCameraPos().z;

            float size = size_c.getValue() * scaleProgress;
            int alpha = (int) (255 * alphaProgress);

            pose.push();
            pose.translate(posX, posY, posZ);
            pose.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));

            MatrixStack.Entry entry = pose.peek();
            Matrix4f matrix4f = entry.getPositionMatrix();
            Matrix3f normalMatrix = entry.getNormalMatrix();
            VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client",
                    "textures/circle.png")));

            drawTexturedQuad(buffer, matrix4f, normalMatrix, -size / 2f, -size / 2f, size, size, new int[]{
                    ColorUtil.fade(0),
                    ColorUtil.fade(90),
                    ColorUtil.fade(180),
                    ColorUtil.fade(360)
            }, alpha);

            pose.pop();
        }

        immediate.draw();
    }

    public static final Function<Identifier, RenderLayer> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(TEXTURED_QUADS_PIPELINE)
                        .texture("Sampler0", texture)
                        .translucent()
                        .expectedBufferSize(1536)
                        .build();
                return RenderLayer.of("wtex", setup);
            });

    private void drawTexturedQuad(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float y,
                                  float width, float height, int[] ints, int alpha) {

        Vector3f normal = new Vector3f(0, 0, 1);
        normalMatrix.transform(normal);
        normal.normalize();

        float x1 = x;
        float y1 = y;
        float x2 = x + width;
        float y2 = y + height;

        buffer.vertex(matrix, x1, y1, 0.0f).color(ColorUtil.replAlpha(ints[0], alpha)).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(normal.x, normal.y, normal.z);
        buffer.vertex(matrix, x2, y1, 0.0f).color(ColorUtil.replAlpha(ints[1], alpha)).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(normal.x, normal.y, normal.z);
        buffer.vertex(matrix, x2, y2, 0.0f).color(ColorUtil.replAlpha(ints[2], alpha)).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(normal.x, normal.y, normal.z);
        buffer.vertex(matrix, x1, y2, 0.0f).color(ColorUtil.replAlpha(ints[3], alpha)).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(normal.x, normal.y, normal.z);
    }

    private class Circle {
        private final Vec3d vector3d;
        private final long time;
        private final Animation animation = new Animation();
        private final Animation scaleAnim = new Animation();

        public Circle(Vec3d vector3d) {
            this.vector3d = vector3d;
            time = System.currentTimeMillis();
            animation.set(1.0);
            animation.run(0.0, 1.4F, Easings.SINE_OUT);
            scaleAnim.set(0.1);
            scaleAnim.run(1.5, 1.4F, Easings.BACK_OUT);
        }
    }
}