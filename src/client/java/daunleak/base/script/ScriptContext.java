package daunleak.base.script;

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
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.ChinaHatFeatureRenderer;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public class ScriptContext {
    private final Minecraft mc = Minecraft.getInstance();

    private static final RenderPipeline SCRIPT_LINES_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "script_lines"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderType SCRIPT_LINES_LAYER = RenderType.create(
            "script_lines",
            RenderSetup.builder(SCRIPT_LINES_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline SCRIPT_QUADS_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "script_quads"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderType SCRIPT_QUADS_LAYER = RenderType.create(
            "script_quads",
            RenderSetup.builder(SCRIPT_QUADS_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline SCRIPT_TEX_QUADS_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "script_tex_quads"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final Function<Identifier, RenderType> SCRIPT_TEX_LAYER = Util.memoize(tex ->
            RenderType.create("script_tex_quads",
                    RenderSetup.builder(SCRIPT_TEX_QUADS_PIPELINE)
                            .withTexture("Sampler0", tex)
                            .sortOnUpload()
                            .createRenderSetup())
    );

    private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/particles/glow.png");

    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 18);
    private final MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);

    private EventRender3D render3DEvent;
    private EventDisplay render2DEvent;

    public void setRender3DEvent(EventRender3D event) {
        this.render3DEvent = event;
    }

    public void setRender2DEvent(EventDisplay event) {
        this.render2DEvent = event;
    }

    public void flush() {
        try {
            immediate.endBatch();
        } catch (Throwable ignored) {
        }
    }

    public LocalPlayer player() {
        return mc.player;
    }

    public ClientLevel world() {
        return mc.level;
    }

    public boolean isIngame() {
        return mc.player != null && mc.level != null;
    }

    public boolean isLeftClicking() {
        return mc.options != null && mc.options.keyAttack.isDown();
    }

    public boolean isRightClicking() {
        return mc.options != null && mc.options.keyUse.isDown();
    }

    public void tell(String message) {
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("§8[§bScript§8] §f" + message.replace("&", "§")));
        }
    }

    public void chat(String message) {
        if (mc.player != null && mc.player.connection != null) {
            if (message.startsWith("/")) {
                mc.player.connection.sendCommand(message.substring(1));
            } else {
                mc.player.connection.sendChat(message);
            }
        }
    }

    public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        float fx1 = (float) (x1 - cam.x);
        float fy1 = (float) (y1 - cam.y);
        float fz1 = (float) (z1 - cam.z);

        float fx2 = (float) (x2 - cam.x);
        float fy2 = (float) (y2 - cam.y);
        float fz2 = (float) (z2 - cam.z);

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_LINES_LAYER);
        buffer.addVertex(mat, fx1, fy1, fz1).setColor(r, g, b, a);
        buffer.addVertex(mat, fx2, fy2, fz2).setColor(r, g, b, a);
    }

    public void drawSolidLine(double x1, double y1, double z1, double x2, double y2, double z2, int r, int g, int b, int a) {
        drawLine(x1, y1, z1, x2, y2, z2, r, g, b, a);
    }

    public void drawGlow(double x, double y, double z, double size, int r, int g, int b, int a) {
        drawTexture(GLOW_TEXTURE, x, y, z, size, r, g, b, a);
    }

    public void drawTexture(String texPath, double x, double y, double z, double size, int r, int g, int b, int a) {
        Identifier id = texPath.contains(":") ?
                Identifier.fromNamespaceAndPath(texPath.split(":")[0], texPath.split(":")[1]) :
                Identifier.fromNamespaceAndPath("client", texPath);
        drawTexture(id, x, y, z, size, r, g, b, a);
    }

    public void drawTexture(Identifier tex, double x, double y, double z, double size, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        PoseStack matrices = render3DEvent.getMatrixStack();

        float wx = (float) (x - cam.x);
        float wy = (float) (y - cam.y);
        float wz = (float) (z - cam.z);
        float fSize = (float) size;

        matrices.pushPose();
        matrices.translate(wx, wy, wz);
        matrices.rotate(Axis.YP.rotationDegrees(-mc.gameRenderer.mainCamera().yRot()));
        matrices.rotate(Axis.XP.rotationDegrees(mc.gameRenderer.mainCamera().xRot()));
        Matrix4f mat = matrices.last().pose();

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_TEX_LAYER.apply(tex));
        buffer.addVertex(mat, -fSize, -fSize, 0.0f).setUv(0.0f, 1.0f).setColor(r, g, b, a);
        buffer.addVertex(mat,  fSize, -fSize, 0.0f).setUv(1.0f, 1.0f).setColor(r, g, b, a);
        buffer.addVertex(mat,  fSize,  fSize, 0.0f).setUv(1.0f, 0.0f).setColor(r, g, b, a);
        buffer.addVertex(mat, -fSize,  fSize, 0.0f).setUv(0.0f, 0.0f).setColor(r, g, b, a);

        matrices.popPose();
    }

    public void drawBall(double x, double y, double z, double radius, int r, int g, int b, int a) {

        drawGlow(x, y, z, radius * 1.5, r, g, b, (int) (a * 0.45));

        drawGlow(x, y, z, radius, r, g, b, a);

        drawGlow(x, y, z, radius * 0.4, 255, 255, 255, Math.min(255, a + 40));
    }

    public void drawCircle(double x, double y, double z, double radius, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        float cx = (float) (x - cam.x);
        float cy = (float) (y - cam.y);
        float cz = (float) (z - cam.z);

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_LINES_LAYER);
        int segments = 48;
        for (int i = 0; i < segments; i++) {
            double a1 = i * (Math.PI * 2.0 / segments);
            double a2 = (i + 1) * (Math.PI * 2.0 / segments);

            float px1 = cx + (float) (Math.cos(a1) * radius);
            float pz1 = cz + (float) (Math.sin(a1) * radius);
            float px2 = cx + (float) (Math.cos(a2) * radius);
            float pz2 = cz + (float) (Math.sin(a2) * radius);

            buffer.addVertex(mat, px1, cy, pz1).setColor(r, g, b, a);
            buffer.addVertex(mat, px2, cy, pz2).setColor(r, g, b, a);
        }
    }

    public void drawCircleFilled(double x, double y, double z, double radius, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        float cx = (float) (x - cam.x);
        float cy = (float) (y - cam.y);
        float cz = (float) (z - cam.z);

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_QUADS_LAYER);
        int segments = 36;
        for (int i = 0; i < segments; i++) {
            double a1 = i * (Math.PI * 2.0 / segments);
            double a2 = (i + 1) * (Math.PI * 2.0 / segments);

            float px1 = cx + (float) (Math.cos(a1) * radius);
            float pz1 = cz + (float) (Math.sin(a1) * radius);
            float px2 = cx + (float) (Math.cos(a2) * radius);
            float pz2 = cz + (float) (Math.sin(a2) * radius);

            buffer.addVertex(mat, cx, cy, cz).setColor(r, g, b, a);
            buffer.addVertex(mat, px1, cy, pz1).setColor(r, g, b, a);
            buffer.addVertex(mat, px2, cy, pz2).setColor(r, g, b, a);
            buffer.addVertex(mat, cx, cy, cz).setColor(r, g, b, a);
        }
    }

    public void drawBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        float x1 = (float) (minX - cam.x), y1 = (float) (minY - cam.y), z1 = (float) (minZ - cam.z);
        float x2 = (float) (maxX - cam.x), y2 = (float) (maxY - cam.y), z2 = (float) (maxZ - cam.z);

        VertexConsumer buf = immediate.getBuffer(SCRIPT_LINES_LAYER);

        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);
    }

    public void drawBoxFilled(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        float x1 = (float) (minX - cam.x), y1 = (float) (minY - cam.y), z1 = (float) (minZ - cam.z);
        float x2 = (float) (maxX - cam.x), y2 = (float) (maxY - cam.y), z2 = (float) (maxZ - cam.z);

        VertexConsumer buf = immediate.getBuffer(SCRIPT_QUADS_LAYER);

        buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);

        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);

        buf.addVertex(mat, x2, y1, z1).setColor(r, g, b, a); buf.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a); buf.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
    }

    public void drawQuad(double x1, double y1, double z1,
                         double x2, double y2, double z2,
                         double x3, double y3, double z3,
                         double x4, double y4, double z4,
                         int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f mat = render3DEvent.getMatrixStack().last().pose();

        VertexConsumer buf = immediate.getBuffer(SCRIPT_QUADS_LAYER);
        buf.addVertex(mat, (float) (x1 - cam.x), (float) (y1 - cam.y), (float) (z1 - cam.z)).setColor(r, g, b, a);
        buf.addVertex(mat, (float) (x2 - cam.x), (float) (y2 - cam.y), (float) (z2 - cam.z)).setColor(r, g, b, a);
        buf.addVertex(mat, (float) (x3 - cam.x), (float) (y3 - cam.y), (float) (z3 - cam.z)).setColor(r, g, b, a);
        buf.addVertex(mat, (float) (x4 - cam.x), (float) (y4 - cam.y), (float) (z4 - cam.z)).setColor(r, g, b, a);
    }

    public void drawText(String text, double x, double y, double z, double scale, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null || mc.font == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        PoseStack matrices = render3DEvent.getMatrixStack();

        float wx = (float) (x - cam.x);
        float wy = (float) (y - cam.y);
        float wz = (float) (z - cam.z);

        matrices.pushPose();
        matrices.translate(wx, wy, wz);
        matrices.rotate(Axis.YP.rotationDegrees(-mc.gameRenderer.mainCamera().yRot()));
        matrices.rotate(Axis.XP.rotationDegrees(mc.gameRenderer.mainCamera().xRot()));
        float fScale = (float) scale * 0.025f;
        matrices.scale(-fScale, -fScale, fScale);

        int color = ColorUtil.getColor(r, g, b, a);
        float width = mc.font.width(text);
        mc.font.prepareText(text, -width / 2.0f, 0.0f, color, false, 0).visit(new net.minecraft.client.gui.Font.GlyphVisitor() {
            @Override
            public void acceptRenderable(net.minecraft.client.gui.font.TextRenderable renderable) {
                renderable.render(matrices.last().pose(),
                        immediate.getBuffer(renderable.renderType(net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH)),
                        0xF000F0, false);
            }
        });

        matrices.popPose();
    }

    public void drawHat(double radius, double height, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.player == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        float tickDelta = render3DEvent.getTickDelta();
        Vec3 pPos = mc.player.getPosition(tickDelta);
        float lerpedYaw = mc.player.yBodyRot;

        double x = pPos.x - cam.x;
        double y = pPos.y + (mc.player.isShiftKeyDown() ? 1.85 : 2.05) - cam.y;
        double z = pPos.z - cam.z;

        VertexConsumer consumer = immediate.getBuffer(ChinaHatFeatureRenderer.CHINA_HAT_OUTLINE);
        PoseStack matrices = render3DEvent.getMatrixStack();

        matrices.pushPose();
        matrices.translate(x, y, z);
        matrices.rotate(Axis.YP.rotationDegrees(-lerpedYaw));
        Matrix4f matrix = matrices.last().pose();

        float rad = (float) radius;
        float coneH = (float) height;
        int color = ColorUtil.getColor(r, g, b, a);
        int segments = 32;

        for (int i = 0; i <= segments; i++) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -Mth.sin(angle) * rad;
            float pz = Mth.cos(angle) * rad;
            consumer.addVertex(matrix, px, 0, pz).setColor(color);
        }

        for (int i = 0; i < segments; i += 4) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -Mth.sin(angle) * rad;
            float pz = Mth.cos(angle) * rad;
            consumer.addVertex(matrix, 0, coneH, 0).setColor(color);
            consumer.addVertex(matrix, px, 0, pz).setColor(color);
        }

        matrices.popPose();
    }

    public void drawHatGradient(double radius, double height, double speed) {
        if (render3DEvent == null || mc.player == null || mc.gameRenderer == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        float tickDelta = render3DEvent.getTickDelta();
        Vec3 pPos = mc.player.getPosition(tickDelta);
        float lerpedYaw = mc.player.yBodyRot;

        double x = pPos.x - cam.x;
        double y = pPos.y + (mc.player.isShiftKeyDown() ? 1.85 : 2.05) - cam.y;
        double z = pPos.z - cam.z;

        VertexConsumer consumer = immediate.getBuffer(ChinaHatFeatureRenderer.CHINA_HAT_OUTLINE);
        PoseStack matrices = render3DEvent.getMatrixStack();

        matrices.pushPose();
        matrices.translate(x, y, z);
        matrices.rotate(Axis.YP.rotationDegrees(-lerpedYaw));
        Matrix4f matrix = matrices.last().pose();

        float rad = (float) radius;
        float coneH = (float) height;
        int segments = 32;
        double anim = (System.currentTimeMillis() * 0.005 * speed);

        for (int i = 0; i <= segments; i++) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -Mth.sin(angle) * rad;
            float pz = Mth.cos(angle) * rad;
            int r = (int) (Math.sin(angle + anim) * 127 + 128);
            int g = (int) (Math.sin(angle + anim + 2.0) * 127 + 128);
            int b = (int) (Math.sin(angle + anim + 4.0) * 127 + 128);
            int color = ColorUtil.getColor(r, g, b, 255);
            consumer.addVertex(matrix, px, 0, pz).setColor(color);
        }

        for (int i = 0; i < segments; i += 2) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -Mth.sin(angle) * rad;
            float pz = Mth.cos(angle) * rad;
            int r = (int) (Math.sin(angle + anim) * 127 + 128);
            int g = (int) (Math.sin(angle + anim + 2.0) * 127 + 128);
            int b = (int) (Math.sin(angle + anim + 4.0) * 127 + 128);
            int color = ColorUtil.getColor(r, g, b, 255);

            consumer.addVertex(matrix, 0, coneH, 0).setColor(color);
            consumer.addVertex(matrix, px, 0, pz).setColor(color);
        }

        matrices.popPose();
    }

    public void drawRect2D(float x, float y, float w, float h, int r, int g, int b, int a) {
        int color = ColorUtil.getColor(r, g, b, a);
        Draw.rect(x, y, w, h, color, 0);
    }

    public void drawRoundedRect2D(float x, float y, float w, float h, float radius, int r, int g, int b, int a) {
        int color = ColorUtil.getColor(r, g, b, a);
        Draw.rect(x, y, w, h, color, radius);
    }

    public void drawOutline2D(float x, float y, float w, float h, float thickness, int r, int g, int b, int a) {
        int color = ColorUtil.getColor(r, g, b, a);
        Draw.outline(x, y, w, h, thickness, color);
    }

    public void drawText2D(String text, float x, float y, float size, int r, int g, int b, int a) {
        int color = ColorUtil.getColor(r, g, b, a);
        Fonts.gt_regular.draw(text, x, y, size, color);
    }

    public int getScreenWidth() {
        return mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 960;
    }

    public int getScreenHeight() {
        return mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 540;
    }

    public double getLookX() {
        if (mc.player == null) return 0;
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        return -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
    }

    public double getLookY() {
        if (mc.player == null) return 0;
        float pitch = mc.player.getXRot();
        return -Math.sin(Math.toRadians(pitch));
    }

    public double getLookZ() {
        if (mc.player == null) return 0;
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        return Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
    }

    public double getPlayerX() { return mc.player != null ? mc.player.getX() : 0; }
    public double getPlayerY() { return mc.player != null ? mc.player.getY() : 0; }
    public double getPlayerZ() { return mc.player != null ? mc.player.getZ() : 0; }

    public void giveItem(String itemId, String customName, int count) {
        if (mc.player == null) return;
        String rawId = itemId.toLowerCase().trim();
        Identifier id = Identifier.tryParse(rawId.contains(":") ? rawId : "minecraft:" + rawId);
        Item item = id != null && BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.getValue(id) : Items.NETHERITE_SWORD;

        ItemStack stack = new ItemStack(item, Math.max(1, count));
        if (customName != null && !customName.isEmpty()) {
            String formatted = customName.replace("&", "§");
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(formatted));
        }
        mc.player.getInventory().add(stack);
        chat(String.format("/give @p %s %d", id != null ? id.getPath() : "netherite_sword", count));
        spawnParticle("crit", 0.0, 1.0, 0.0);
        tell("Выдан предмет §a" + (customName != null ? customName : new net.minecraft.world.item.ItemStack(item).getHoverName().getString()) + " §7x" + count + " §fв инвентарь!");
    }

    public void giveCustomSword(String name, double damage) {
        if (mc.player == null) return;
        String formattedName = name.replace("&", "§");
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal(formattedName));
        mc.player.getInventory().add(sword);
        chat(String.format("/give @p netherite_sword[custom_name='\"%s\"',attribute_modifiers=[{type:\"generic.attack_damage\",amount:%.1f,slot:\"mainhand\",id:\"sword_dmg\",operation:\"add_value\"}]] 1", formattedName, damage));
        spawnParticle("crit", 0.0, 1.0, 0.0);
        tell("Выдан легендарный меч §c" + formattedName + " §fс уроном §e" + damage + " DMG §fв инвентарь!");
    }

    public void giveGodSword() {
        giveCustomSword("&c&lЭкскалибур &7[100 DMG]", 100.0);
    }

    public void printPlayerRadar() {
        if (mc.player == null || mc.level == null) return;
        tell("§e=== РАДАР ИГРОКОВ РЯДОМ ===");
        int count = 0;
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            double dist = mc.player.distanceTo(p);
            float hp = p.getHealth() + p.getAbsorptionAmount();
            tell(String.format("§8• §f%s §7— Здоровье: §a%.1f HP §7| Дистанция: §e%.1f м", p.getName().getString(), hp, dist));
            count++;
        }
        if (count == 0) {
            tell("§7Поблизости нет других игроков.");
        }
    }

    public void printCoordinates() {
        if (mc.player == null) return;
        tell(String.format("§bКоординаты: §fX: %.1f, Y: %.1f, Z: %.1f §7| Направление: §e%s",
                mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getDirection().getSerializedName()));
    }

    public void healPlayer() {
        chat("/heal");
        chat("/effect give @p instant_health 1 255 true");
        tell("§aЗдоровье полностью восстановлено!");
    }

    public void feedPlayer() {
        chat("/feed");
        chat("/effect give @p saturation 1 255 true");
        tell("§eГолод устранён!");
    }

    public void setGameMode(String mode) {
        chat("/gamemode " + mode);
        tell("§bРежим игры изменён на §e" + mode);
    }

    public void spawnEntityNear(String entityName, double relX, double relY, double relZ) {
        if (mc.player == null || mc.level == null) return;

        double x = mc.player.getX() + relX;
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + relZ;

        Entity entity;
        String name = entityName.toLowerCase().trim();

        if (name.contains("zombie")) {
            entity = new Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE, mc.level);
        } else if (name.contains("skeleton")) {
            entity = new Skeleton(net.minecraft.world.entity.EntityTypes.SKELETON, mc.level);
        } else if (name.contains("creeper")) {
            entity = new Creeper(net.minecraft.world.entity.EntityTypes.CREEPER, mc.level);
        } else if (name.contains("tnt")) {
            entity = new PrimedTnt(mc.level, x, y, z, mc.player);
        } else if (name.contains("pig")) {
            entity = new Pig(net.minecraft.world.entity.EntityTypes.PIG, mc.level);
        } else if (name.contains("armor") || name.contains("stand")) {
            entity = new ArmorStand(net.minecraft.world.entity.EntityTypes.ARMOR_STAND, mc.level);
        } else {
            entity = new Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE, mc.level);
        }

        entity.setPos(x, y, z);
        entity.setId((int) (System.currentTimeMillis() % 1000000 + (int)(Math.random() * 50000)));
        mc.level.addEntity(entity);

        spawnParticle("flame", relX, relY + 1.0, relZ);
        tell("Создана сущность §e" + name + " §fна (" + String.format("%.1f, %.1f, %.1f", relX, relY, relZ) + ")");
    }

    public int getTntCount() {
        if (mc.level == null) return 0;
        int count = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt) count++;
        }
        return count;
    }

    public double getTntRelX(int index) {
        if (mc.player == null || mc.level == null) return 0;
        int i = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt) {
                if (i == index) return e.getX() - mc.player.getX();
                i++;
            }
        }
        return 0;
    }

    public double getTntRelY(int index) {
        if (mc.player == null || mc.level == null) return 0;
        int i = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt) {
                if (i == index) return e.getY() - mc.player.getY();
                i++;
            }
        }
        return 0;
    }

    public double getTntRelZ(int index) {
        if (mc.player == null || mc.level == null) return 0;
        int i = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt) {
                if (i == index) return e.getZ() - mc.player.getZ();
                i++;
            }
        }
        return 0;
    }

    public int getTntFuse(int index) {
        if (mc.level == null) return 80;
        int i = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt tnt) {
                if (i == index) return tnt.getFuse();
                i++;
            }
        }
        return 80;
    }

    public void spawnParticle(String particleName, double relX, double relY, double relZ) {
        if (mc.player == null || mc.particleEngine == null) return;

        double yaw = Math.toRadians(mc.player.getYRot());
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);

        double x = mc.player.getX() + (rx * relX + fx * relZ);
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + (rz * relX + fz * relZ);

        if (particleName.equalsIgnoreCase("heart")) {
            mc.particleEngine.createParticle(ParticleTypes.HEART, x, y, z, 0, 0, 0);
        } else if (particleName.equalsIgnoreCase("crit")) {
            mc.particleEngine.createParticle(ParticleTypes.CRIT, x, y, z, 0, 0, 0);
        } else if (particleName.equalsIgnoreCase("explosion") || particleName.equalsIgnoreCase("firework")) {
            mc.particleEngine.createParticle(ParticleTypes.EXPLOSION, x, y, z, 0, 0, 0);
        } else {
            mc.particleEngine.createParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
        }
    }

    public void spawnAngelWings() {
        if (mc.player == null || mc.particleEngine == null) return;

        double yaw = Math.toRadians(mc.player.getYRot());
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();

        for (double t = 0.2; t <= 1.6; t += 0.12) {
            double wingSpan = t * 0.75;
            double wingHeight = 0.8 + Math.sin(t * 1.5) * 0.65;
            double backOffset = -0.25;

            double rpx = px + rx * wingSpan + fx * backOffset;
            double rpy = py + wingHeight;
            double rpz = pz + rz * wingSpan + fz * backOffset;
            mc.particleEngine.createParticle(ParticleTypes.CRIT, rpx, rpy, rpz, 0, 0, 0);

            double lpx = px - rx * wingSpan + fx * backOffset;
            double lpy = py + wingHeight;
            double lpz = pz - rz * wingSpan + fz * backOffset;
            mc.particleEngine.createParticle(ParticleTypes.CRIT, lpx, lpy, lpz, 0, 0, 0);

            if (t > 0.4) {
                mc.particleEngine.createParticle(ParticleTypes.CRIT, rpx, rpy - 0.3, rpz, 0, 0, 0);
                mc.particleEngine.createParticle(ParticleTypes.CRIT, lpx, lpy - 0.3, lpz, 0, 0, 0);
            }
        }
    }

    public void explodeNear(double relX, double relY, double relZ, float power) {
        if (mc.player == null || mc.level == null || mc.particleEngine == null) return;
        double x = mc.player.getX() + relX;
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + relZ;

        mc.player.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 1.0F);
        for (int i = 0; i < 30; i++) {
            mc.particleEngine.createParticle(ParticleTypes.EXPLOSION, x + (Math.random() - 0.5) * power, y + (Math.random() - 0.5) * power, z + (Math.random() - 0.5) * power, 0, 0, 0);
        }
    }

    public void swingHand() {
        if (mc.player != null) {
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        }
    }

    public void dropItem() {
        if (mc.player != null) {
            mc.player.drop(mc.player.getMainHandItem(), false, net.minecraft.util.Prediction.PREDICTED);
        }
    }

    public void playSound(String soundName) {
        if (mc.player != null && mc.level != null) {
            mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }
    }

    public void attackNearest(double radius) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;

        AABB searchBox = mc.player.getBoundingBox().inflate(radius);
        List<Entity> entities = mc.level.getEntities(mc.player, searchBox, e -> e instanceof LivingEntity && e.isAlive());

        if (!entities.isEmpty()) {
            entities.sort(Comparator.comparingDouble(e -> e.distanceTo(mc.player)));
            Entity target = entities.get(0);
            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            spawnParticle("crit", target.getX() - mc.player.getX(), target.getY() - mc.player.getY(), target.getZ() - mc.player.getZ());
        }
    }
}
