package daunleak.base.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.Client;
import daunleak.base.module.impl.render.ChinaHat;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import static net.minecraft.client.gl.RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET;

public class ChinaHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private static final float PI2 = (float) (Math.PI * 2);

    public ChinaHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();

        ChinaHat chinaHat = ChinaHat.getInstance();
        if (chinaHat == null || !chinaHat.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) return;

        PlayerEntity player = null;
        if (mc.world != null) {
            Entity e = mc.world.getEntityById(state.id);
            if (e instanceof PlayerEntity p) {
                player = p;
            }
        }
        if (player == null && local) {
            player = mc.player;
        }

        float width = player != null ? player.getWidth() : 0.6f;
        boolean hasHelmet = player != null && !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        float offset = hasHelmet ? 0.5F : 0.42F;

        int multiplier = 2;
        float alpha = 0.55F;

        matrixStack.push();

        this.getContextModel().head.applyTransform(matrixStack);
        matrixStack.translate(0, -offset, 0);
        matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f));
        matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90f));

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();

        VertexConsumer consumer = immediate.getBuffer(CHINA_HAT);
        Matrix4f matrix = matrixStack.peek().getPositionMatrix();

        int centerColor = ColorUtil.multAlpha(ThemeColor.getAccent(), alpha);
        consumer.vertex(matrix, 0, 0.3f, 0).color(centerColor);
        for (int i = 0, size = 360; i <= size; i++) {
            int color = ColorUtil.fade(i * multiplier);
            float angle = i * PI2 / size;
            consumer.vertex(matrix, -MathHelper.sin(angle) * width, 0, MathHelper.cos(angle) * width).color(ColorUtil.multAlpha(color, alpha));
        }

        VertexConsumer outlineConsumer = immediate.getBuffer(CHINA_HAT_OUTLINE);
        for (int i = 0, size = 360; i <= size; i++) {
            int color = ColorUtil.fade(i * multiplier);
            float angle = i * PI2 / size;
            outlineConsumer.vertex(matrix, -MathHelper.sin(angle) * width, 0, MathHelper.cos(angle) * width).color(ColorUtil.multAlpha(color, alpha));
        }

        immediate.draw();
        matrixStack.pop();
    }

    private boolean isFriendPlayer(PlayerEntityRenderState state) {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null) return false;
            Entity entity = mc.world.getEntityById(state.id);
            if (entity instanceof PlayerEntity p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
            }
            if (state.playerName != null) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(state.playerName.getString());
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean isLocalPlayer(PlayerEntityRenderState state, MinecraftClient mc) {
        try {
            if (mc.player != null && state.id == mc.player.getId()) {
                return true;
            }
        } catch (Exception ignored) {}

        try {
            if (state.playerName != null && mc.player != null && mc.player.getName() != null) {
                return state.playerName.getString().equals(mc.player.getName().getString());
            }
        } catch (Exception ignored) {}

        return false;
    }

    public static final RenderPipeline CHINA_HAT_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/china_hat")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLE_FAN)
                    .build()
    );

    public static final RenderLayer CHINA_HAT = RenderLayer.of(
            "china_hat",
            RenderSetup.builder(CHINA_HAT_PIPELINE)
                    .translucent()
                    .expectedBufferSize(16384)
                    .build()
    );

    public static final RenderPipeline CHINA_HAT_OUTLINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/china_hat_outline")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINE_STRIP)
                    .build()
    );

    public static final RenderLayer CHINA_HAT_OUTLINE = RenderLayer.of(
            "china_hat_outline",
            RenderSetup.builder(CHINA_HAT_OUTLINE_PIPELINE)
                    .translucent()
                    .expectedBufferSize(16384)
                    .build()
    );
}