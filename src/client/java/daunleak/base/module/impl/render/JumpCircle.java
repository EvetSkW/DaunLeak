package daunleak.base.module.impl.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.math.Axis;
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
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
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

    ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 18);

    private static final RenderPipeline TEXTURED_QUADS_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/textured_quads"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    @EventHandler
    public void onJump(EventJump e) {
        if (mc.player != null) {
            circles.add(new Circle(mc.player.position().add(0, 0.05, 0)));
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
        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);
        PoseStack pose = e.getMatrixStack();

        for (Circle c : circles) {
            c.animation.update();
            c.scaleAnim.update();

            float alphaProgress = (float) c.animation.get();
            float scaleProgress = (float) c.scaleAnim.get();

            double posX = c.vector3d.x - mc.gameRenderer.mainCamera().position().x;
            double posY = c.vector3d.y - mc.gameRenderer.mainCamera().position().y;
            double posZ = c.vector3d.z - mc.gameRenderer.mainCamera().position().z;

            float size = size_c.getValue() * scaleProgress;
            int alpha = (int) (255 * alphaProgress);

            pose.pushPose();
            pose.translate(posX, posY, posZ);
            pose.rotate(Axis.XP.rotationDegrees(90));

            PoseStack.Pose entry = pose.last();
            Matrix4f matrix4f = entry.pose();
            Matrix3f normalMatrix = entry.normal();
            VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(Identifier.fromNamespaceAndPath("client",
                    "textures/circle.png")));

            drawTexturedQuad(buffer, matrix4f, normalMatrix, -size / 2f, -size / 2f, size, size, new int[]{
                    ColorUtil.fade(0),
                    ColorUtil.fade(90),
                    ColorUtil.fade(180),
                    ColorUtil.fade(360)
            }, alpha);

            pose.popPose();
        }

        immediate.endBatch();
    }

    public static final Function<Identifier, RenderType> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(TEXTURED_QUADS_PIPELINE)
                        .withTexture("Sampler0", texture)
                        .sortOnUpload()
                        .createRenderSetup();
                return RenderType.create("wtex", setup);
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

        buffer.addVertex(matrix, x1, y1, 0.0f).setColor(ColorUtil.replAlpha(ints[0], alpha)).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(matrix, x2, y1, 0.0f).setColor(ColorUtil.replAlpha(ints[1], alpha)).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(matrix, x2, y2, 0.0f).setColor(ColorUtil.replAlpha(ints[2], alpha)).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(matrix, x1, y2, 0.0f).setColor(ColorUtil.replAlpha(ints[3], alpha)).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(normal.x, normal.y, normal.z);
    }

    private class Circle {
        private final Vec3 vector3d;
        private final long time;
        private final Animation animation = new Animation();
        private final Animation scaleAnim = new Animation();

        public Circle(Vec3 vector3d) {
            this.vector3d = vector3d;
            time = System.currentTimeMillis();
            animation.set(1.0);
            animation.run(0.0, 1.4F, Easings.SINE_OUT);
            scaleAnim.set(0.1);
            scaleAnim.run(1.5, 1.4F, Easings.BACK_OUT);
        }
    }
}