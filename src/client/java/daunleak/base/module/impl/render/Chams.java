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
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.mixin.LivingEntityRendererAccessor;
import daunleak.base.mixin.ModelAccessor;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import org.joml.Matrix4f;

import java.awt.Color;
import net.minecraft.client.CameraType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Chams",
        desc = "Подсветка сущностей сквозь стены текстурой",
        category = Category.RENDER
)
public class Chams extends Module {

    public static Chams INSTANCE;

    public static Chams get() {
        return Instance.get(Chams.class);
    }

    public static final String TARGET_PLAYERS = "Игроков";
    public static final String TARGET_FRIENDS = "Друзей";
    public static final String TARGET_SELF = "Себя";

    private static final int DEFAULT_FILL_ALPHA = 130;
    private static final float CLIENT_FILL_SATURATION = 1.18f;
    private static final float CLIENT_FILL_BRIGHTNESS = 1.12f;
    private static final float CLIENT_OUTLINE_SATURATION = 1.12f;
    private static final float CLIENT_OUTLINE_BRIGHTNESS = 1.08f;
    private static final float MIN_PULSE_ALPHA = 0.65f;
    private static final float PULSE_SWING = 0.35f;
    private static final int FRIEND_FILL_COLOR = new Color(85, 255, 85, 60).getRGB();
    private static final int FRIEND_OUTLINE_COLOR = new Color(100, 255, 100, 255).getRGB();
    private static final long OUTLINE_RETRY_DELAY_MS = 3000L;

    public final MultiBooleanSetting rendering = new MultiBooleanSetting(this, "Отображать",
            BooleanSetting.of(TARGET_PLAYERS, true),
            BooleanSetting.of(TARGET_FRIENDS, true),
            BooleanSetting.of(TARGET_SELF, false)
    );
    public final BooleanSetting waves = new BooleanSetting(this, "Волны", true);
    public final SliderSetting waveSpeedX = new SliderSetting(this, "Скорость X", 0.22f, 0.0f, 1.5f, 0.01f)
            .setVisible(() -> waves.getValue());
    public final SliderSetting waveSpeedY = new SliderSetting(this, "Скорость Y", 0.15f, 0.0f, 1.5f, 0.01f)
            .setVisible(() -> waves.getValue());
    public final SliderSetting waveScale = new SliderSetting(this, "Размер волн", 1.35f, 0.2f, 4.0f, 0.05f)
            .setVisible(() -> waves.getValue());
    public final SliderSetting waveDensity = new SliderSetting(this, "Плотность волн", 1.15f, 0.5f, 3.0f, 0.05f)
            .setVisible(() -> waves.getValue());
    public final SliderSetting waveGlow = new SliderSetting(this, "Сила волн", 1.0f, 0.2f, 3.0f, 0.05f)
            .setVisible(() -> waves.getValue());
    public final BooleanSetting glow = new BooleanSetting(this, "Свечение", true);
    public final SliderSetting glowIntensity = new SliderSetting(this, "Сила свечения", 2.0f, 1.0f, 5.0f, 0.1f)
            .setVisible(() -> glow.getValue());
    public final SliderSetting glowLayers = new SliderSetting(this, "Слои свечения", 3.0f, 1.0f, 6.0f, 1.0f)
            .setVisible(() -> glow.getValue());
    public final BooleanSetting pulse = new BooleanSetting(this, "Пульсирование", false);
    public final SliderSetting pulseSpeed = new SliderSetting(this, "Скорость пульсации", 2.0f, 0.5f, 5.0f, 0.1f)
            .setVisible(() -> pulse.getValue());
    public final BooleanSetting hideOriginal = new BooleanSetting(this, "Скрыть оригинал", false);
    public final BooleanSetting hideItemsAndCape = new BooleanSetting(this, "Скрывать предметы и плащ", false);

    private final long startTime = System.currentTimeMillis();
    private boolean outlineAssistReady;
    private long nextOutlineRetryAt;
    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 16);

    private static final RenderPipeline CHAMS_FILL_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/chams_fill"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType CHAMS_FILL_LAYER = RenderType.create(
            "chams_fill",
            RenderSetup.builder(CHAMS_FILL_PIPELINE).sortOnUpload().createRenderSetup()
    );

    private static final RenderPipeline CHAMS_LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/chams_lines"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType CHAMS_LINE_LAYER = RenderType.create(
            "chams_lines",
            RenderSetup.builder(CHAMS_LINE_PIPELINE).sortOnUpload().createRenderSetup()
    );

    private static final RenderPipeline CHAMS_GLOW_LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/chams_glow_lines"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType CHAMS_GLOW_LINE_LAYER = RenderType.create(
            "chams_glow_lines",
            RenderSetup.builder(CHAMS_GLOW_LINE_PIPELINE).sortOnUpload().createRenderSetup()
    );

    public Chams() {
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        outlineAssistReady = false;
        nextOutlineRetryAt = 0L;
        tryEnsureOutlineProcessor();
    }

    @Override
    public void onDisable() {
        outlineAssistReady = false;
        nextOutlineRetryAt = 0L;
        super.onDisable();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!isEnabled() || mc.level == null || mc.player == null) {
            return;
        }

        if (hasOutlineAssistTargets() && !outlineAssistReady && System.currentTimeMillis() >= nextOutlineRetryAt) {
            tryEnsureOutlineProcessor();
        }

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);

        for (Player player : mc.level.players()) {
            if (!affects(player)) {
                continue;
            }
            if (player == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                continue;
            }
            renderManualPlayer(event, player, immediate);
        }

        immediate.endBatch();
    }

    private void renderManualPlayer(EventRender3D event, Player player, MultiBufferSource.BufferSource immediate) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) {
            return;
        }

        EntityRenderer<?, ?> rawRenderer = mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(rawRenderer instanceof AvatarRenderer renderer)) {
            return;
        }

        AvatarRenderState state = renderer.createRenderState();
        renderer.extractRenderState(clientPlayer, state, event.getTickDelta());
        PlayerModel model = (PlayerModel) renderer.getModel();
        model.setupAnim(state);

        PoseStack matrices = event.getMatrixStack();
        matrices.pushPose();
        setupModelMatrix(matrices, state, renderer, mc.gameRenderer.mainCamera().position(), player, event.getTickDelta());

        int fillColor = resolveFillColor(player);
        int outlineColor = resolveOutlineColor(player);

        VertexConsumer fillBuf = immediate.getBuffer(CHAMS_FILL_LAYER);
        if (waves.getValue()) {
            renderWaveFillModel(matrices, fillBuf, model, 0.0f, fillColor);
        } else {
            renderSolidFillModel(matrices, fillBuf, model, 0.0f, fillColor);
        }

        renderOutlineModel(matrices, immediate, model, 0.0f, outlineColor);

        matrices.popPose();
    }

    private void setupModelMatrix(PoseStack matrices, AvatarRenderState state, AvatarRenderer renderer, Vec3 cameraPos, Player player, float tickDelta) {
        Vec3 pos = player.getPosition(tickDelta);
        double x = pos.x - cameraPos.x;
        double y = pos.y - cameraPos.y;
        double z = pos.z - cameraPos.z;
        matrices.translate(x, y, z);

        if (state.bedOrientation != null) {
            float eyeOffset = state.eyeHeight - 0.1f;
            matrices.translate(-state.bedOrientation.getStepX() * eyeOffset, 0.0f, -state.bedOrientation.getStepZ() * eyeOffset);
        }

        float baseScale = state.scale;
        matrices.scale(baseScale, baseScale, baseScale);
        LivingEntityRendererAccessor accessor = (LivingEntityRendererAccessor) renderer;
        accessor.daunleak$setupTransforms(state, matrices, state.bodyRot, baseScale);
        matrices.scale(-1.0f, -1.0f, 1.0f);
        accessor.daunleak$scale(state, matrices);
        matrices.translate(0.0f, -1.501f, 0.0f);
    }

    private void renderWaveFillModel(PoseStack matrices, VertexConsumer buffer, HumanoidModel<?> model, float expand, int color) {
        var root = ((ModelAccessor) model).daunleak$getRoot();
        float time = (System.currentTimeMillis() - startTime) / 1000.0f;
        renderWaveFillPart(matrices, buffer, root, model.head, -4, -8, -4, 8, 8, 8, expand, color, time);
        renderWaveFillPart(matrices, buffer, root, model.body, -4, 0, -2, 8, 12, 4, expand, color, time);
        renderWaveFillPart(matrices, buffer, root, model.rightArm, -3, -2, -2, 4, 12, 4, expand, color, time);
        renderWaveFillPart(matrices, buffer, root, model.leftArm, -1, -2, -2, 4, 12, 4, expand, color, time);
        renderWaveFillPart(matrices, buffer, root, model.rightLeg, -2, 0, -2, 4, 12, 4, expand, color, time);
        renderWaveFillPart(matrices, buffer, root, model.leftLeg, -2, 0, -2, 4, 12, 4, expand, color, time);
    }

    private void renderWaveFillPart(PoseStack baseStack, VertexConsumer buffer, net.minecraft.client.model.geom.ModelPart root, net.minecraft.client.model.geom.ModelPart part,
                                    float offX, float offY, float offZ, float width, float height, float depth, float expand, int color, float time) {
        baseStack.pushPose();
        root.translateAndRotate(baseStack);
        part.translateAndRotate(baseStack);

        Matrix4f matrix = baseStack.last().pose();
        float scale = 1f / 16f;
        float expandScale = expand * scale;

        float minX = offX * scale - expandScale;
        float minY = offY * scale - expandScale;
        float minZ = offZ * scale - expandScale;
        float maxX = (offX + width) * scale + expandScale;
        float maxY = (offY + height) * scale + expandScale;
        float maxZ = (offZ + depth) * scale + expandScale;

        addWaveQuad(buffer, matrix, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, color, time);
        addWaveQuad(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, color, time);
        addWaveQuad(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, color, time);
        addWaveQuad(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, minX, minY, maxZ, color, time);
        addWaveQuad(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, minX, minY, minZ, color, time);
        addWaveQuad(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, color, time);

        baseStack.popPose();
    }

    private void addWaveQuad(VertexConsumer buffer, Matrix4f matrix,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float x4, float y4, float z4,
                             int color, float time) {
        int c1 = computeWaveColor(x1, y1, z1, color, time);
        int c2 = computeWaveColor(x2, y2, z2, color, time);
        int c3 = computeWaveColor(x3, y3, z3, color, time);
        int c4 = computeWaveColor(x4, y4, z4, color, time);

        buffer.addVertex(matrix, x1, y1, z1).setColor(ColorUtil.red(c1), ColorUtil.green(c1), ColorUtil.blue(c1), ColorUtil.alpha(c1));
        buffer.addVertex(matrix, x2, y2, z2).setColor(ColorUtil.red(c2), ColorUtil.green(c2), ColorUtil.blue(c2), ColorUtil.alpha(c2));
        buffer.addVertex(matrix, x3, y3, z3).setColor(ColorUtil.red(c3), ColorUtil.green(c3), ColorUtil.blue(c3), ColorUtil.alpha(c3));
        buffer.addVertex(matrix, x4, y4, z4).setColor(ColorUtil.red(c4), ColorUtil.green(c4), ColorUtil.blue(c4), ColorUtil.alpha(c4));
    }

    private int computeWaveColor(float x, float y, float z, int baseColor, float time) {
        float u = waveU(x, y, z);
        float v = waveV(x, y, z);
        float phase = (u * waveSpeedX.getValue() + v * waveSpeedY.getValue() + time) * waveDensity.getValue() * waveScale.getValue();
        float wave = (float) ((Math.sin(phase * Math.PI * 2.0) + 1.0) * 0.5);
        float glowFactor = 1.0f + (wave - 0.5f) * waveGlow.getValue() * 0.5f;

        int r = Mth.clamp(Math.round(ColorUtil.red(baseColor) * glowFactor), 0, 255);
        int g = Mth.clamp(Math.round(ColorUtil.green(baseColor) * glowFactor), 0, 255);
        int b = Mth.clamp(Math.round(ColorUtil.blue(baseColor) * glowFactor), 0, 255);
        int a = Mth.clamp(Math.round(ColorUtil.alpha(baseColor) * Mth.clamp(glowFactor, 0.5f, 1.5f)), 0, 255);
        return ColorUtil.getColor2(r, g, b, a);
    }

    private void renderSolidFillModel(PoseStack matrices, VertexConsumer buffer, HumanoidModel<?> model, float expand, int color) {
        var root = ((ModelAccessor) model).daunleak$getRoot();
        renderSolidFillPart(matrices, buffer, root, model.head, -4, -8, -4, 8, 8, 8, expand, color);
        renderSolidFillPart(matrices, buffer, root, model.body, -4, 0, -2, 8, 12, 4, expand, color);
        renderSolidFillPart(matrices, buffer, root, model.rightArm, -3, -2, -2, 4, 12, 4, expand, color);
        renderSolidFillPart(matrices, buffer, root, model.leftArm, -1, -2, -2, 4, 12, 4, expand, color);
        renderSolidFillPart(matrices, buffer, root, model.rightLeg, -2, 0, -2, 4, 12, 4, expand, color);
        renderSolidFillPart(matrices, buffer, root, model.leftLeg, -2, 0, -2, 4, 12, 4, expand, color);
    }

    private void renderSolidFillPart(PoseStack baseStack, VertexConsumer buffer, net.minecraft.client.model.geom.ModelPart root, net.minecraft.client.model.geom.ModelPart part,
                                     float offX, float offY, float offZ, float width, float height, float depth, float expand, int color) {
        baseStack.pushPose();
        root.translateAndRotate(baseStack);
        part.translateAndRotate(baseStack);

        Matrix4f matrix = baseStack.last().pose();
        float scale = 1f / 16f;
        float expandScale = expand * scale;

        float minX = offX * scale - expandScale;
        float minY = offY * scale - expandScale;
        float minZ = offZ * scale - expandScale;
        float maxX = (offX + width) * scale + expandScale;
        float maxY = (offY + height) * scale + expandScale;
        float maxZ = (offZ + depth) * scale + expandScale;

        addSolidQuad(buffer, matrix, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, color);
        addSolidQuad(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, color);
        addSolidQuad(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, color);
        addSolidQuad(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, minX, minY, maxZ, color);
        addSolidQuad(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, minX, minY, minZ, color);
        addSolidQuad(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, color);

        baseStack.popPose();
    }

    private void addSolidQuad(VertexConsumer buffer, Matrix4f matrix,
                              float x1, float y1, float z1,
                              float x2, float y2, float z2,
                              float x3, float y3, float z3,
                              float x4, float y4, float z4,
                              int color) {
        int r = ColorUtil.red(color);
        int g = ColorUtil.green(color);
        int b = ColorUtil.blue(color);
        int a = ColorUtil.alpha(color);

        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2, y2, z2).setColor(r, g, b, a);
        buffer.addVertex(matrix, x3, y3, z3).setColor(r, g, b, a);
        buffer.addVertex(matrix, x4, y4, z4).setColor(r, g, b, a);
    }

    private float waveU(float x, float y, float z) {
        return x * 1.15f + z * 0.72f;
    }

    private float waveV(float x, float y, float z) {
        return y * 1.05f - z * 0.38f + x * 0.18f;
    }

    private void renderOutlineModel(PoseStack matrices, MultiBufferSource.BufferSource immediate, HumanoidModel<?> model, float expand, int color) {
        if (glow.getValue()) {
            VertexConsumer glowBuf = immediate.getBuffer(CHAMS_GLOW_LINE_LAYER);
            int layers = Math.max(1, Math.round(glowLayers.getValue()));
            float intensity = Math.max(1.0f, glowIntensity.getValue());
            for (int index = layers; index >= 1; index--) {
                float layerExpand = expand + index * 0.5f * intensity;
                float alphaMul = (1.0f / (index + 1)) * 0.7f;
                int alpha = Math.max(1, Math.min(255, Math.round(ColorUtil.alpha(color) * alphaMul)));
                drawOutlineParts(matrices, glowBuf, model, layerExpand, withAlpha(color, alpha));
            }
        }

        VertexConsumer lineBuf = immediate.getBuffer(CHAMS_LINE_LAYER);
        drawOutlineParts(matrices, lineBuf, model, expand, color);
    }

    private void drawOutlineParts(PoseStack matrices, VertexConsumer buffer, HumanoidModel<?> model, float expand, int color) {
        var root = ((ModelAccessor) model).daunleak$getRoot();
        renderPartOutlineLines(matrices, buffer, root, model.head, -4, -8, -4, 8, 8, 8, expand, color);
        renderPartOutlineLines(matrices, buffer, root, model.body, -4, 0, -2, 8, 12, 4, expand, color);
        renderPartOutlineLines(matrices, buffer, root, model.rightArm, -3, -2, -2, 4, 12, 4, expand, color);
        renderPartOutlineLines(matrices, buffer, root, model.leftArm, -1, -2, -2, 4, 12, 4, expand, color);
        renderPartOutlineLines(matrices, buffer, root, model.rightLeg, -2, 0, -2, 4, 12, 4, expand, color);
        renderPartOutlineLines(matrices, buffer, root, model.leftLeg, -2, 0, -2, 4, 12, 4, expand, color);
    }

    private void renderPartOutlineLines(PoseStack baseStack, VertexConsumer buffer, net.minecraft.client.model.geom.ModelPart root, net.minecraft.client.model.geom.ModelPart part,
                                        float offX, float offY, float offZ, float width, float height, float depth, float expand, int color) {
        baseStack.pushPose();
        root.translateAndRotate(baseStack);
        part.translateAndRotate(baseStack);

        float scale = 1f / 16f;
        float expandScale = expand * scale;
        float minX = offX * scale - expandScale;
        float minY = offY * scale - expandScale;
        float minZ = offZ * scale - expandScale;
        float maxX = (offX + width) * scale + expandScale;
        float maxY = (offY + height) * scale + expandScale;
        float maxZ = (offZ + depth) * scale + expandScale;
        Matrix4f matrix = baseStack.last().pose();

        addLine(buffer, matrix, minX, minY, minZ, maxX, minY, minZ, color);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, minY, maxZ, color);
        addLine(buffer, matrix, maxX, minY, maxZ, minX, minY, maxZ, color);
        addLine(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, color);

        addLine(buffer, matrix, minX, maxY, minZ, maxX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, color);
        addLine(buffer, matrix, maxX, maxY, maxZ, minX, maxY, maxZ, color);
        addLine(buffer, matrix, minX, maxY, maxZ, minX, maxY, minZ, color);

        addLine(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, color);
        addLine(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, color);

        baseStack.popPose();
    }

    private void addLine(VertexConsumer buffer, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        int r = ColorUtil.red(color);
        int g = ColorUtil.green(color);
        int b = ColorUtil.blue(color);
        int a = ColorUtil.alpha(color);

        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2, y2, z2).setColor(r, g, b, a);
    }

    public boolean affects(Player player) {
        if (!isEnabled() || player == null || !player.isAlive()) {
            return false;
        }
        if (player == mc.player) {
            return rendering.getValue(TARGET_SELF) && mc.options.getCameraType() != CameraType.FIRST_PERSON;
        }
        if (isFriend(player)) {
            return rendering.getValue(TARGET_FRIENDS);
        }
        return rendering.getValue(TARGET_PLAYERS);
    }

    public boolean shouldHideBaseModel(Player player) {
        return hideOriginal.getValue() && affects(player);
    }

    public boolean shouldHideItemsAndCape(Player player) {
        return hideItemsAndCape.getValue() && affects(player);
    }

    public boolean shouldUseOutlineAssist(Player player) {
        return affects(player);
    }

    public boolean shouldHideOutlineFramebuffer() {
        return isEnabled() && hasOutlineAssistTargets();
    }

    public int resolveFillColor(Player player) {
        return applyPulse(baseFillColor(player));
    }

    public int resolveOutlineColor(Player player) {
        return applyPulse(baseOutlineColor(player));
    }

    private int baseFillColor(Player player) {
        if (isFriend(player)) {
            return FRIEND_FILL_COLOR;
        }
        return vividWithAlpha(ThemeColor.getAccent(), CLIENT_FILL_SATURATION, CLIENT_FILL_BRIGHTNESS, DEFAULT_FILL_ALPHA);
    }

    private int baseOutlineColor(Player player) {
        if (isFriend(player)) {
            return FRIEND_OUTLINE_COLOR;
        }
        return vividWithAlpha(ThemeColor.getAccent(), CLIENT_OUTLINE_SATURATION, CLIENT_OUTLINE_BRIGHTNESS, 255);
    }

    private int applyPulse(int color) {
        if (!pulse.getValue()) {
            return color;
        }
        float elapsedSeconds = (System.currentTimeMillis() - startTime) / 1000.0f;
        float pulseValue = (float) ((Math.sin(elapsedSeconds * pulseSpeed.getValue() * Math.PI) + 1.0) * 0.5);
        float alphaMul = MIN_PULSE_ALPHA + PULSE_SWING * pulseValue;
        return ColorUtil.applyOpacity(color, alphaMul);
    }

    private int vividWithAlpha(int color, float saturationBoost, float brightnessBoost, int alpha) {
        float[] hsb = Color.RGBtoHSB(ColorUtil.red(color), ColorUtil.green(color), ColorUtil.blue(color), null);
        float saturation = Mth.clamp(hsb[1] * saturationBoost, 0.0f, 1.0f);
        float brightness = Mth.clamp(Math.max(hsb[2], 0.8f) * brightnessBoost, 0.0f, 1.0f);
        int rgb = Color.HSBtoRGB(hsb[0], saturation, brightness);
        return ColorUtil.getColor2((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha);
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private boolean isFriend(Player player) {
        return Client.get() != null
                && Client.get().friendManager() != null
                && Client.get().friendManager().isFriend(player.getName().getString());
    }

    private boolean hasOutlineAssistTargets() {
        if (!isEnabled() || mc.level == null || mc.player == null) {
            return false;
        }

        for (Player player : mc.level.players()) {
            if (shouldUseOutlineAssist(player)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryEnsureOutlineProcessor() {
        if (mc.levelRenderer == null) {
            outlineAssistReady = false;
            return false;
        }

        outlineAssistReady = daunleak.base.utils.render.RenderTargets.entityOutline(mc) != null;
        if (!outlineAssistReady) {
            nextOutlineRetryAt = System.currentTimeMillis() + OUTLINE_RETRY_DELAY_MS;
        }
        return outlineAssistReady;
    }
}
