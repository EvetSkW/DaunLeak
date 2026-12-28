package daunleak.base.utils.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.math.Axis;
import daunleak.base.Client;
import daunleak.base.module.impl.render.ChinaHat;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

import static daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET;

public class ChinaHatFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final float PI2 = (float) (Math.PI * 2);

    public ChinaHatFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    @Override
    public void submit(PoseStack matrixStack, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();

        ChinaHat chinaHat = ChinaHat.getInstance();
        if (chinaHat == null || !chinaHat.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) return;

        Player player = null;
        if (mc.level != null) {
            Entity e = mc.level.getEntity(state.id);
            if (e instanceof Player p) {
                player = p;
            }
        }
        if (player == null && local) {
            player = mc.player;
        }

        float width = player != null ? player.getBbWidth() : 0.6f;
        boolean hasHelmet = player != null && !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        float offset = hasHelmet ? 0.5F : 0.42F;

        int multiplier = 2;
        float alpha = 0.55F;

        matrixStack.pushPose();

        this.getParentModel().head.translateAndRotate(matrixStack);
        matrixStack.translate(0, -offset, 0);
        matrixStack.rotate(Axis.ZP.rotationDegrees(180f));
        matrixStack.rotate(Axis.YP.rotationDegrees(90f));

        MultiBufferSource.BufferSource immediate = MultiBufferSource.from(queue);

        VertexConsumer consumer = immediate.getBuffer(CHINA_HAT);
        Matrix4f matrix = matrixStack.last().pose();

        int centerColor = ColorUtil.multAlpha(ThemeColor.getAccent(), alpha);
        consumer.addVertex(matrix, 0, 0.3f, 0).setColor(centerColor);
        for (int i = 0, size = 360; i <= size; i++) {
            int color = ColorUtil.fade(i * multiplier);
            float angle = i * PI2 / size;
            consumer.addVertex(matrix, -Mth.sin(angle) * width, 0, Mth.cos(angle) * width).setColor(ColorUtil.multAlpha(color, alpha));
        }

        VertexConsumer outlineConsumer = immediate.getBuffer(CHINA_HAT_OUTLINE);
        for (int i = 0, size = 360; i <= size; i++) {
            int color = ColorUtil.fade(i * multiplier);
            float angle = i * PI2 / size;
            outlineConsumer.addVertex(matrix, -Mth.sin(angle) * width, 0, Mth.cos(angle) * width).setColor(ColorUtil.multAlpha(color, alpha));
        }

        immediate.endBatch();
        matrixStack.popPose();
    }

    private boolean isFriendPlayer(AvatarRenderState state) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return false;
            Entity entity = mc.level.getEntity(state.id);
            if (entity instanceof Player p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
            }
            if (state.scoreText != null) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(state.scoreText.getString());
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean isLocalPlayer(AvatarRenderState state, Minecraft mc) {
        try {
            if (mc.player != null && state.id == mc.player.getId()) {
                return true;
            }
        } catch (Exception ignored) {}

        try {
            if (state.scoreText != null && mc.player != null && mc.player.getName() != null) {
                return state.scoreText.getString().equals(mc.player.getName().getString());
            }
        } catch (Exception ignored) {}

        return false;
    }

    public static final RenderPipeline CHINA_HAT_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(MATRICES_PROJECTION_SNIPPET)
                    .withLocation("pipeline/china_hat")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.TRIANGLE_FAN)
                    .build()
    );

    public static final RenderType CHINA_HAT = RenderType.create(
            "china_hat",
            RenderSetup.builder(CHINA_HAT_PIPELINE)
                    .sortOnUpload()
                    .createRenderSetup()
    );

    public static final RenderPipeline CHINA_HAT_OUTLINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(MATRICES_PROJECTION_SNIPPET)
                    .withLocation("pipeline/china_hat_outline")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINE_STRIP)
                    .build()
    );

    public static final RenderType CHINA_HAT_OUTLINE = RenderType.create(
            "china_hat_outline",
            RenderSetup.builder(CHINA_HAT_OUTLINE_PIPELINE)
                    .sortOnUpload()
                    .createRenderSetup()
    );
}