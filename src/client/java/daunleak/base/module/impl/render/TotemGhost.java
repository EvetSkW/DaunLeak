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
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@ModuleInfo(
        name = "Totem Ghost",
        desc = "Призрачный тотем при срабатывании",
        category = Category.RENDER
)
public class TotemGhost extends Module implements ModulePreview {

    public ButtonSetting previewButton = PreviewSettings.button(this);

    public ModeSetting typeColor = new ModeSetting(this, "Режим цвета", "Тема", "Свой");
    public ColorSetting tintColor = new ColorSetting(this, "Цвет", 0xFF00FFFF).setVisible(() -> typeColor.is("Свой"));

    public SliderSetting rise = new SliderSetting(this, "Высота подъёма", 2.0F, 0.5F, 4.0F, 0.1F);
    public SliderSetting duration = new SliderSetting(this, "Длительность", 2.0F, 1.0F, 4.0F, 0.1F);

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 4F, 0F, 3F);

    public int getColor() {
        if (typeColor.is("Тема")) {
            return ColorUtil.getClientColor1(1);
        }
        return tintColor.getValue();
    }

    private static final float[][] PARTS = {
            {-0.25F, 1.50F, -0.25F, 0.25F, 2.00F, 0.25F},
            {-0.25F, 0.75F, -0.125F, 0.25F, 1.50F, 0.125F},
            {0.25F, 0.75F, -0.125F, 0.50F, 1.50F, 0.125F},
            {-0.50F, 0.75F, -0.125F, -0.25F, 1.50F, 0.125F},
            {0.00F, 0.00F, -0.125F, 0.25F, 0.75F, 0.125F},
            {-0.25F, 0.00F, -0.125F, 0.00F, 0.75F, 0.125F}
    };

    private static final float[][] PIVOTS = {
            {0.00F, 1.50F, 0.00F},
            {0.00F, 0.75F, 0.00F},
            {0.375F, 1.40F, 0.00F},
            {-0.375F, 1.40F, 0.00F},
            {0.125F, 0.75F, 0.00F},
            {-0.125F, 0.75F, 0.00F}
    };
    private static final int PART_COUNT = PARTS.length;

    private static final int[][] FACES = {
            {0, 1, 3, 2}, {4, 5, 7, 6},
            {0, 1, 5, 4}, {2, 3, 7, 6},
            {0, 2, 6, 4}, {1, 3, 7, 5}
    };
    private static final int[][] EDGES = {
            {0, 1}, {1, 3}, {3, 2}, {2, 0},
            {4, 5}, {5, 7}, {7, 6}, {6, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private final List<Ghost> ghosts = new ArrayList<>();
    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 14);

    @Override
    public void toggle() {
        super.toggle();
        ghosts.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        ghosts.clear();
    }

    @Override
    public PreviewSettings previewSettings() {
        return previewSettings;
    }

    @Override
    public boolean previewNeedsDummy() {
        return true;
    }

    @Override
    public void previewSpawn(PreviewContext ctx) {
        spawnGhost(ctx.dummy());
    }

    @Override
    public void previewStop() {
        ghosts.clear();
    }

    @EventHandler
    public void onPacket(EventPacket e) {
        if (!(e.getPacket() instanceof ClientboundEntityEventPacket packet)) return;
        if (packet.getEventId() != 35) return;
        if (mc.level == null) return;

        Entity entity = packet.getEntity(mc.level);
        if (entity == null) return;

        spawnGhost(entity);
    }

    public void spawnGhost(Entity entity) {
        if (!isEnabled() || entity == null) return;

        Ghost g = new Ghost(entity.position(), entity.getYRot());

        if (entity instanceof LivingEntity le) {
            g.bodyYaw = le.getVisualRotationYInDegrees();
            g.headYawDeg = Mth.clamp(Mth.wrapDegrees(le.getYHeadRot() - le.getVisualRotationYInDegrees()), -75F, 75F);

            float limbAngle = le.walkAnimation.position();
            float limbDist = Math.min(le.walkAnimation.speed(), 1F);

            g.partPitchDeg[0] = le.getXRot();
            g.partPitchDeg[2] = (float) Math.toDegrees(Mth.cos(limbAngle * 0.6662F + (float) Math.PI) * 2.0F * limbDist * 0.5F);
            g.partPitchDeg[3] = (float) Math.toDegrees(Mth.cos(limbAngle * 0.6662F) * 2.0F * limbDist * 0.5F);
            g.partPitchDeg[4] = (float) Math.toDegrees(Mth.cos(limbAngle * 0.6662F) * 1.4F * limbDist);
            g.partPitchDeg[5] = (float) Math.toDegrees(Mth.cos(limbAngle * 0.6662F + (float) Math.PI) * 1.4F * limbDist);
        } else {
            g.bodyYaw = entity.getYRot();
        }

        ghosts.add(g);
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (ghosts.isEmpty() || mc.player == null || mc.level == null) return;

        long now = System.currentTimeMillis();
        long durMs = (long) (duration.getValue() * 1000F);
        float riseH = rise.getValue();

        int baseColor = getColor();
        int cr = (baseColor >> 16) & 0xFF;
        int cg = (baseColor >> 8) & 0xFF;
        int cb = baseColor & 0xFF;

        PoseStack matrices = e.getMatrixStack();
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        Iterator<Ghost> it = ghosts.iterator();
        while (it.hasNext()) {
            Ghost g = it.next();
            float t = (now - g.start) / (float) durMs;
            if (t >= 1F) {
                it.remove();
                continue;
            }

            float ease = 1F - (1F - t) * (1F - t) * (1F - t);
            float fadeIn = Math.min(t * 8F, 1F);
            float fadeOut = t > 0.55F ? 1F - (t - 0.55F) / 0.45F : 1F;
            g.alphaValue = fadeIn * fadeOut;

            double gx = g.x - cam.x;
            double gy = g.y - cam.y + ease * riseH;
            double gz = g.z - cam.z;

            matrices.pushPose();
            matrices.translate(gx, gy, gz);
            matrices.rotate(Axis.YP.rotationDegrees(-g.bodyYaw + t * 40F));

            for (int i = 0; i < PART_COUNT; i++) {
                float pitch = g.partPitchDeg[i];
                float yawOff = i == 0 ? g.headYawDeg : 0F;
                if (pitch == 0F && yawOff == 0F) {
                    g.partMatrices[i].set(matrices.last().pose());
                    continue;
                }
                float[] pv = PIVOTS[i];
                matrices.pushPose();
                matrices.translate(pv[0], pv[1], pv[2]);
                if (yawOff != 0F) matrices.rotate(Axis.YP.rotationDegrees(-yawOff));
                if (pitch != 0F) matrices.rotate(Axis.XP.rotationDegrees(pitch));
                matrices.translate(-pv[0], -pv[1], -pv[2]);
                g.partMatrices[i].set(matrices.last().pose());
                matrices.popPose();
            }
            matrices.popPose();

            matrices.pushPose();
            matrices.translate(gx, gy + 1.1, gz);
            matrices.rotate(mc.gameRenderer.mainCamera().rotation());
            g.glowMatrix.set(matrices.last().pose());
            matrices.popPose();
        }

        if (ghosts.isEmpty()) return;

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);

        VertexConsumer buf = immediate.getBuffer(FILL_LAYER);
        for (Ghost g : ghosts) {
            int alpha = (int) (g.alphaValue * 0.25F * 255);
            if (alpha <= 0) continue;
            for (int i = 0; i < PART_COUNT; i++) {
                drawBoxFill(buf, g.partMatrices[i], PARTS[i], cr, cg, cb, alpha);
            }
        }

        buf = immediate.getBuffer(LINE_LAYER);
        for (Ghost g : ghosts) {
            int alpha = (int) (g.alphaValue * 0.45F * 255);
            if (alpha <= 0) continue;
            for (int i = 0; i < PART_COUNT; i++) {
                drawBoxLines(buf, g.partMatrices[i], PARTS[i], cr, cg, cb, alpha);
            }
        }

        buf = immediate.getBuffer(GLOW_LAYER_BIG);
        for (Ghost g : ghosts) {
            drawGlow(buf, g.glowMatrix, cr, cg, cb, (int) (110 * g.alphaValue), 1.5F);
        }

        buf = immediate.getBuffer(GLOW_LAYER_SMALL);
        for (Ghost g : ghosts) {
            drawGlow(buf, g.glowMatrix, cr, cg, cb, (int) (160 * g.alphaValue), 0.7F);
        }

        immediate.endBatch();
    }

    private static float corner(float[] p, int bit, int axis) {
        return ((bit >> axis) & 1) == 0 ? p[axis] : p[axis + 3];
    }

    private static void drawBoxFill(VertexConsumer buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
        for (int[] face : FACES) {
            for (int idx : face) {
                buf.addVertex(m, corner(p, idx, 0), corner(p, idx, 1), corner(p, idx, 2)).setColor(r, g, b, alpha);
            }
        }
    }

    private static void drawBoxLines(VertexConsumer buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
        for (int[] edge : EDGES) {
            buf.addVertex(m, corner(p, edge[0], 0), corner(p, edge[0], 1), corner(p, edge[0], 2)).setColor(r, g, b, alpha);
            buf.addVertex(m, corner(p, edge[1], 0), corner(p, edge[1], 1), corner(p, edge[1], 2)).setColor(r, g, b, alpha);
        }
    }

    private static void drawGlow(VertexConsumer buf, Matrix4f m, int r, int g, int b, int alpha, float s) {
        if (alpha <= 0) return;
        buf.addVertex(m, -s, -s, 0).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buf.addVertex(m, s, -s, 0).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buf.addVertex(m, s, s, 0).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buf.addVertex(m, -s, s, 0).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
    }

    private static class Ghost {
        final double x, y, z;
        final long start;
        float bodyYaw;
        float headYawDeg;
        final float[] partPitchDeg = new float[PART_COUNT];
        float alphaValue;
        final Matrix4f[] partMatrices = new Matrix4f[PART_COUNT];
        final Matrix4f glowMatrix = new Matrix4f();

        Ghost(Vec3 pos, float yaw) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.bodyYaw = yaw;
            this.start = System.currentTimeMillis();
            for (int i = 0; i < PART_COUNT; i++) {
                partMatrices[i] = new Matrix4f();
            }
        }
    }

    private static final Identifier GLOW_TEXTURE_BIG = Identifier.fromNamespaceAndPath("client", "textures/visuals/particles_1.png");
    private static final Identifier GLOW_TEXTURE_SMALL = Identifier.fromNamespaceAndPath("client", "textures/visuals/particles_2.png");

    private static final RenderPipeline FILL_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "totem_ghost_fill"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType FILL_LAYER = RenderType.create(
            "totem_ghost_fill",
            RenderSetup.builder(FILL_PIPELINE).sortOnUpload().createRenderSetup()
    );

    private static final RenderPipeline LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "totem_ghost_lines"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType LINE_LAYER = RenderType.create(
            "totem_ghost_lines",
            RenderSetup.builder(LINE_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline GLOW_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "totem_ghost_glow"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType GLOW_LAYER_BIG = RenderType.create(
            "totem_ghost_glow_big",
            RenderSetup.builder(GLOW_PIPELINE)
                    .withTexture("Sampler0", GLOW_TEXTURE_BIG)
                    .sortOnUpload()
                    .createRenderSetup()
    );

    private static final RenderType GLOW_LAYER_SMALL = RenderType.create(
            "totem_ghost_glow_small",
            RenderSetup.builder(GLOW_PIPELINE)
                    .withTexture("Sampler0", GLOW_TEXTURE_SMALL)
                    .sortOnUpload()
                    .createRenderSetup()
    );
}
