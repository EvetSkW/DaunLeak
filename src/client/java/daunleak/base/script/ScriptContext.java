package daunleak.base.script;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.ChinaHatFeatureRenderer;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public class ScriptContext {
    private final MinecraftClient mc = MinecraftClient.getInstance();

    private static final RenderPipeline SCRIPT_LINES_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "script_lines"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer SCRIPT_LINES_LAYER = RenderLayer.of(
            "script_lines",
            RenderSetup.builder(SCRIPT_LINES_PIPELINE).expectedBufferSize(1 << 16).build()
    );

    private static final RenderPipeline SCRIPT_QUADS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "script_quads"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer SCRIPT_QUADS_LAYER = RenderLayer.of(
            "script_quads",
            RenderSetup.builder(SCRIPT_QUADS_PIPELINE).expectedBufferSize(1 << 16).build()
    );

    private static final RenderPipeline SCRIPT_TEX_QUADS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "script_tex_quads"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final Function<Identifier, RenderLayer> SCRIPT_TEX_LAYER = Util.memoize(tex ->
            RenderLayer.of("script_tex_quads",
                    RenderSetup.builder(SCRIPT_TEX_QUADS_PIPELINE)
                            .texture("Sampler0", tex)
                            .translucent()
                            .expectedBufferSize(1 << 16)
                            .build())
    );

    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");

    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private final VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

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
            immediate.draw();
        } catch (Throwable ignored) {
        }
    }

    public ClientPlayerEntity player() {
        return mc.player;
    }

    public ClientWorld world() {
        return mc.world;
    }

    public boolean isIngame() {
        return mc.player != null && mc.world != null;
    }

    public boolean isLeftClicking() {
        return mc.options != null && mc.options.attackKey.isPressed();
    }

    public boolean isRightClicking() {
        return mc.options != null && mc.options.useKey.isPressed();
    }

    public void tell(String message) {
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§8[§bScript§8] §f" + message.replace("&", "§")), false);
        }
    }

    public void chat(String message) {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (message.startsWith("/")) {
                mc.player.networkHandler.sendChatCommand(message.substring(1));
            } else {
                mc.player.networkHandler.sendChatMessage(message);
            }
        }
    }

    public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

        float fx1 = (float) (x1 - cam.x);
        float fy1 = (float) (y1 - cam.y);
        float fz1 = (float) (z1 - cam.z);

        float fx2 = (float) (x2 - cam.x);
        float fy2 = (float) (y2 - cam.y);
        float fz2 = (float) (z2 - cam.z);

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_LINES_LAYER);
        buffer.vertex(mat, fx1, fy1, fz1).color(r, g, b, a);
        buffer.vertex(mat, fx2, fy2, fz2).color(r, g, b, a);
    }

    public void drawSolidLine(double x1, double y1, double z1, double x2, double y2, double z2, int r, int g, int b, int a) {
        drawLine(x1, y1, z1, x2, y2, z2, r, g, b, a);
    }

    public void drawGlow(double x, double y, double z, double size, int r, int g, int b, int a) {
        drawTexture(GLOW_TEXTURE, x, y, z, size, r, g, b, a);
    }

    public void drawTexture(String texPath, double x, double y, double z, double size, int r, int g, int b, int a) {
        Identifier id = texPath.contains(":") ?
                Identifier.of(texPath.split(":")[0], texPath.split(":")[1]) :
                Identifier.of("client", texPath);
        drawTexture(id, x, y, z, size, r, g, b, a);
    }

    public void drawTexture(Identifier tex, double x, double y, double z, double size, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = render3DEvent.getMatrixStack();

        float wx = (float) (x - cam.x);
        float wy = (float) (y - cam.y);
        float wz = (float) (z - cam.z);
        float fSize = (float) size;

        matrices.push();
        matrices.translate(wx, wy, wz);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
        Matrix4f mat = matrices.peek().getPositionMatrix();

        VertexConsumer buffer = immediate.getBuffer(SCRIPT_TEX_LAYER.apply(tex));
        buffer.vertex(mat, -fSize, -fSize, 0.0f).texture(0.0f, 1.0f).color(r, g, b, a);
        buffer.vertex(mat,  fSize, -fSize, 0.0f).texture(1.0f, 1.0f).color(r, g, b, a);
        buffer.vertex(mat,  fSize,  fSize, 0.0f).texture(1.0f, 0.0f).color(r, g, b, a);
        buffer.vertex(mat, -fSize,  fSize, 0.0f).texture(0.0f, 0.0f).color(r, g, b, a);

        matrices.pop();
    }

    public void drawBall(double x, double y, double z, double radius, int r, int g, int b, int a) {

        drawGlow(x, y, z, radius * 1.5, r, g, b, (int) (a * 0.45));

        drawGlow(x, y, z, radius, r, g, b, a);

        drawGlow(x, y, z, radius * 0.4, 255, 255, 255, Math.min(255, a + 40));
    }

    public void drawCircle(double x, double y, double z, double radius, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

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

            buffer.vertex(mat, px1, cy, pz1).color(r, g, b, a);
            buffer.vertex(mat, px2, cy, pz2).color(r, g, b, a);
        }
    }

    public void drawCircleFilled(double x, double y, double z, double radius, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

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

            buffer.vertex(mat, cx, cy, cz).color(r, g, b, a);
            buffer.vertex(mat, px1, cy, pz1).color(r, g, b, a);
            buffer.vertex(mat, px2, cy, pz2).color(r, g, b, a);
            buffer.vertex(mat, cx, cy, cz).color(r, g, b, a);
        }
    }

    public void drawBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

        float x1 = (float) (minX - cam.x), y1 = (float) (minY - cam.y), z1 = (float) (minZ - cam.z);
        float x2 = (float) (maxX - cam.x), y2 = (float) (maxY - cam.y), z2 = (float) (maxZ - cam.z);

        VertexConsumer buf = immediate.getBuffer(SCRIPT_LINES_LAYER);

        buf.vertex(mat, x1, y1, z1).color(r, g, b, a); buf.vertex(mat, x2, y1, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y1, z1).color(r, g, b, a); buf.vertex(mat, x2, y1, z2).color(r, g, b, a);
        buf.vertex(mat, x2, y1, z2).color(r, g, b, a); buf.vertex(mat, x1, y1, z2).color(r, g, b, a);
        buf.vertex(mat, x1, y1, z2).color(r, g, b, a); buf.vertex(mat, x1, y1, z1).color(r, g, b, a);

        buf.vertex(mat, x1, y2, z1).color(r, g, b, a); buf.vertex(mat, x2, y2, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z1).color(r, g, b, a); buf.vertex(mat, x2, y2, z2).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z2).color(r, g, b, a); buf.vertex(mat, x1, y2, z2).color(r, g, b, a);
        buf.vertex(mat, x1, y2, z2).color(r, g, b, a); buf.vertex(mat, x1, y2, z1).color(r, g, b, a);

        buf.vertex(mat, x1, y1, z1).color(r, g, b, a); buf.vertex(mat, x1, y2, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y1, z1).color(r, g, b, a); buf.vertex(mat, x2, y2, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y1, z2).color(r, g, b, a); buf.vertex(mat, x2, y2, z2).color(r, g, b, a);
        buf.vertex(mat, x1, y1, z2).color(r, g, b, a); buf.vertex(mat, x1, y2, z2).color(r, g, b, a);
    }

    public void drawBoxFilled(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

        float x1 = (float) (minX - cam.x), y1 = (float) (minY - cam.y), z1 = (float) (minZ - cam.z);
        float x2 = (float) (maxX - cam.x), y2 = (float) (maxY - cam.y), z2 = (float) (maxZ - cam.z);

        VertexConsumer buf = immediate.getBuffer(SCRIPT_QUADS_LAYER);

        buf.vertex(mat, x1, y2, z1).color(r, g, b, a); buf.vertex(mat, x1, y2, z2).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z2).color(r, g, b, a); buf.vertex(mat, x2, y2, z1).color(r, g, b, a);

        buf.vertex(mat, x1, y1, z1).color(r, g, b, a); buf.vertex(mat, x2, y1, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y1, z2).color(r, g, b, a); buf.vertex(mat, x1, y1, z2).color(r, g, b, a);

        buf.vertex(mat, x1, y1, z1).color(r, g, b, a); buf.vertex(mat, x1, y2, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z1).color(r, g, b, a); buf.vertex(mat, x2, y1, z1).color(r, g, b, a);

        buf.vertex(mat, x1, y1, z2).color(r, g, b, a); buf.vertex(mat, x2, y1, z2).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z2).color(r, g, b, a); buf.vertex(mat, x1, y2, z2).color(r, g, b, a);

        buf.vertex(mat, x1, y1, z1).color(r, g, b, a); buf.vertex(mat, x1, y1, z2).color(r, g, b, a);
        buf.vertex(mat, x1, y2, z2).color(r, g, b, a); buf.vertex(mat, x1, y2, z1).color(r, g, b, a);

        buf.vertex(mat, x2, y1, z1).color(r, g, b, a); buf.vertex(mat, x2, y2, z1).color(r, g, b, a);
        buf.vertex(mat, x2, y2, z2).color(r, g, b, a); buf.vertex(mat, x2, y1, z2).color(r, g, b, a);
    }

    public void drawQuad(double x1, double y1, double z1,
                         double x2, double y2, double z2,
                         double x3, double y3, double z3,
                         double x4, double y4, double z4,
                         int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f mat = render3DEvent.getMatrixStack().peek().getPositionMatrix();

        VertexConsumer buf = immediate.getBuffer(SCRIPT_QUADS_LAYER);
        buf.vertex(mat, (float) (x1 - cam.x), (float) (y1 - cam.y), (float) (z1 - cam.z)).color(r, g, b, a);
        buf.vertex(mat, (float) (x2 - cam.x), (float) (y2 - cam.y), (float) (z2 - cam.z)).color(r, g, b, a);
        buf.vertex(mat, (float) (x3 - cam.x), (float) (y3 - cam.y), (float) (z3 - cam.z)).color(r, g, b, a);
        buf.vertex(mat, (float) (x4 - cam.x), (float) (y4 - cam.y), (float) (z4 - cam.z)).color(r, g, b, a);
    }

    public void drawText(String text, double x, double y, double z, double scale, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.gameRenderer == null || mc.textRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = render3DEvent.getMatrixStack();

        float wx = (float) (x - cam.x);
        float wy = (float) (y - cam.y);
        float wz = (float) (z - cam.z);

        matrices.push();
        matrices.translate(wx, wy, wz);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
        float fScale = (float) scale * 0.025f;
        matrices.scale(-fScale, -fScale, fScale);

        int color = ColorUtil.getColor(r, g, b, a);
        float width = mc.textRenderer.getWidth(text);
        mc.textRenderer.draw(Text.literal(text), -width / 2.0f, 0.0f, color, false,
                matrices.peek().getPositionMatrix(), immediate, TextRenderer.TextLayerType.SEE_THROUGH, 0, 0xF000F0);

        matrices.pop();
    }

    public void drawHat(double radius, double height, int r, int g, int b, int a) {
        if (render3DEvent == null || mc.player == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float tickDelta = render3DEvent.getTickDelta();
        Vec3d pPos = mc.player.getLerpedPos(tickDelta);
        float lerpedYaw = mc.player.bodyYaw;

        double x = pPos.x - cam.x;
        double y = pPos.y + (mc.player.isSneaking() ? 1.85 : 2.05) - cam.y;
        double z = pPos.z - cam.z;

        VertexConsumer consumer = immediate.getBuffer(ChinaHatFeatureRenderer.CHINA_HAT_OUTLINE);
        MatrixStack matrices = render3DEvent.getMatrixStack();

        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-lerpedYaw));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        float rad = (float) radius;
        float coneH = (float) height;
        int color = ColorUtil.getColor(r, g, b, a);
        int segments = 32;

        for (int i = 0; i <= segments; i++) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -MathHelper.sin(angle) * rad;
            float pz = MathHelper.cos(angle) * rad;
            consumer.vertex(matrix, px, 0, pz).color(color);
        }

        for (int i = 0; i < segments; i += 4) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -MathHelper.sin(angle) * rad;
            float pz = MathHelper.cos(angle) * rad;
            consumer.vertex(matrix, 0, coneH, 0).color(color);
            consumer.vertex(matrix, px, 0, pz).color(color);
        }

        matrices.pop();
    }

    public void drawHatGradient(double radius, double height, double speed) {
        if (render3DEvent == null || mc.player == null || mc.gameRenderer == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float tickDelta = render3DEvent.getTickDelta();
        Vec3d pPos = mc.player.getLerpedPos(tickDelta);
        float lerpedYaw = mc.player.bodyYaw;

        double x = pPos.x - cam.x;
        double y = pPos.y + (mc.player.isSneaking() ? 1.85 : 2.05) - cam.y;
        double z = pPos.z - cam.z;

        VertexConsumer consumer = immediate.getBuffer(ChinaHatFeatureRenderer.CHINA_HAT_OUTLINE);
        MatrixStack matrices = render3DEvent.getMatrixStack();

        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-lerpedYaw));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        float rad = (float) radius;
        float coneH = (float) height;
        int segments = 32;
        double anim = (System.currentTimeMillis() * 0.005 * speed);

        for (int i = 0; i <= segments; i++) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -MathHelper.sin(angle) * rad;
            float pz = MathHelper.cos(angle) * rad;
            int r = (int) (Math.sin(angle + anim) * 127 + 128);
            int g = (int) (Math.sin(angle + anim + 2.0) * 127 + 128);
            int b = (int) (Math.sin(angle + anim + 4.0) * 127 + 128);
            int color = ColorUtil.getColor(r, g, b, 255);
            consumer.vertex(matrix, px, 0, pz).color(color);
        }

        for (int i = 0; i < segments; i += 2) {
            float angle = (float) (i * Math.PI * 2 / segments);
            float px = -MathHelper.sin(angle) * rad;
            float pz = MathHelper.cos(angle) * rad;
            int r = (int) (Math.sin(angle + anim) * 127 + 128);
            int g = (int) (Math.sin(angle + anim + 2.0) * 127 + 128);
            int b = (int) (Math.sin(angle + anim + 4.0) * 127 + 128);
            int color = ColorUtil.getColor(r, g, b, 255);

            consumer.vertex(matrix, 0, coneH, 0).color(color);
            consumer.vertex(matrix, px, 0, pz).color(color);
        }

        matrices.pop();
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
        return mc.getWindow() != null ? mc.getWindow().getScaledWidth() : 960;
    }

    public int getScreenHeight() {
        return mc.getWindow() != null ? mc.getWindow().getScaledHeight() : 540;
    }

    public double getLookX() {
        if (mc.player == null) return 0;
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        return -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
    }

    public double getLookY() {
        if (mc.player == null) return 0;
        float pitch = mc.player.getPitch();
        return -Math.sin(Math.toRadians(pitch));
    }

    public double getLookZ() {
        if (mc.player == null) return 0;
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        return Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch));
    }

    public double getPlayerX() { return mc.player != null ? mc.player.getX() : 0; }
    public double getPlayerY() { return mc.player != null ? mc.player.getY() : 0; }
    public double getPlayerZ() { return mc.player != null ? mc.player.getZ() : 0; }

    public void giveItem(String itemId, String customName, int count) {
        if (mc.player == null) return;
        String rawId = itemId.toLowerCase().trim();
        Identifier id = Identifier.tryParse(rawId.contains(":") ? rawId : "minecraft:" + rawId);
        Item item = id != null && Registries.ITEM.containsId(id) ? Registries.ITEM.get(id) : Items.NETHERITE_SWORD;

        ItemStack stack = new ItemStack(item, Math.max(1, count));
        if (customName != null && !customName.isEmpty()) {
            String formatted = customName.replace("&", "§");
            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(formatted));
        }
        mc.player.getInventory().insertStack(stack);
        chat(String.format("/give @p %s %d", id != null ? id.getPath() : "netherite_sword", count));
        spawnParticle("crit", 0.0, 1.0, 0.0);
        tell("Выдан предмет §a" + (customName != null ? customName : item.getName().getString()) + " §7x" + count + " §fв инвентарь!");
    }

    public void giveCustomSword(String name, double damage) {
        if (mc.player == null) return;
        String formattedName = name.replace("&", "§");
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        sword.set(DataComponentTypes.CUSTOM_NAME, Text.literal(formattedName));
        mc.player.getInventory().insertStack(sword);
        chat(String.format("/give @p netherite_sword[custom_name='\"%s\"',attribute_modifiers=[{type:\"generic.attack_damage\",amount:%.1f,slot:\"mainhand\",id:\"sword_dmg\",operation:\"add_value\"}]] 1", formattedName, damage));
        spawnParticle("crit", 0.0, 1.0, 0.0);
        tell("Выдан легендарный меч §c" + formattedName + " §fс уроном §e" + damage + " DMG §fв инвентарь!");
    }

    public void giveGodSword() {
        giveCustomSword("&c&lЭкскалибур &7[100 DMG]", 100.0);
    }

    public void printPlayerRadar() {
        if (mc.player == null || mc.world == null) return;
        tell("§e=== РАДАР ИГРОКОВ РЯДОМ ===");
        int count = 0;
        for (PlayerEntity p : mc.world.getPlayers()) {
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
                mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getHorizontalFacing().asString()));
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
        if (mc.player == null || mc.world == null) return;

        double x = mc.player.getX() + relX;
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + relZ;

        Entity entity;
        String name = entityName.toLowerCase().trim();

        if (name.contains("zombie")) {
            entity = new ZombieEntity(EntityType.ZOMBIE, mc.world);
        } else if (name.contains("skeleton")) {
            entity = new SkeletonEntity(EntityType.SKELETON, mc.world);
        } else if (name.contains("creeper")) {
            entity = new CreeperEntity(EntityType.CREEPER, mc.world);
        } else if (name.contains("tnt")) {
            entity = new TntEntity(mc.world, x, y, z, mc.player);
        } else if (name.contains("pig")) {
            entity = new PigEntity(EntityType.PIG, mc.world);
        } else if (name.contains("armor") || name.contains("stand")) {
            entity = new ArmorStandEntity(EntityType.ARMOR_STAND, mc.world);
        } else {
            entity = new ZombieEntity(EntityType.ZOMBIE, mc.world);
        }

        entity.setPosition(x, y, z);
        entity.setId((int) (System.currentTimeMillis() % 1000000 + (int)(Math.random() * 50000)));
        mc.world.addEntity(entity);

        spawnParticle("flame", relX, relY + 1.0, relZ);
        tell("Создана сущность §e" + name + " §fна (" + String.format("%.1f, %.1f, %.1f", relX, relY, relZ) + ")");
    }

    public int getTntCount() {
        if (mc.world == null) return 0;
        int count = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity) count++;
        }
        return count;
    }

    public double getTntRelX(int index) {
        if (mc.player == null || mc.world == null) return 0;
        int i = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity) {
                if (i == index) return e.getX() - mc.player.getX();
                i++;
            }
        }
        return 0;
    }

    public double getTntRelY(int index) {
        if (mc.player == null || mc.world == null) return 0;
        int i = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity) {
                if (i == index) return e.getY() - mc.player.getY();
                i++;
            }
        }
        return 0;
    }

    public double getTntRelZ(int index) {
        if (mc.player == null || mc.world == null) return 0;
        int i = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity) {
                if (i == index) return e.getZ() - mc.player.getZ();
                i++;
            }
        }
        return 0;
    }

    public int getTntFuse(int index) {
        if (mc.world == null) return 80;
        int i = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity tnt) {
                if (i == index) return tnt.getFuse();
                i++;
            }
        }
        return 80;
    }

    public void spawnParticle(String particleName, double relX, double relY, double relZ) {
        if (mc.player == null || mc.particleManager == null) return;

        double yaw = Math.toRadians(mc.player.getYaw());
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);

        double x = mc.player.getX() + (rx * relX + fx * relZ);
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + (rz * relX + fz * relZ);

        if (particleName.equalsIgnoreCase("heart")) {
            mc.particleManager.addParticle(ParticleTypes.HEART, x, y, z, 0, 0, 0);
        } else if (particleName.equalsIgnoreCase("crit")) {
            mc.particleManager.addParticle(ParticleTypes.CRIT, x, y, z, 0, 0, 0);
        } else if (particleName.equalsIgnoreCase("explosion") || particleName.equalsIgnoreCase("firework")) {
            mc.particleManager.addParticle(ParticleTypes.EXPLOSION, x, y, z, 0, 0, 0);
        } else {
            mc.particleManager.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
        }
    }

    public void spawnAngelWings() {
        if (mc.player == null || mc.particleManager == null) return;

        double yaw = Math.toRadians(mc.player.getYaw());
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
            mc.particleManager.addParticle(ParticleTypes.CRIT, rpx, rpy, rpz, 0, 0, 0);

            double lpx = px - rx * wingSpan + fx * backOffset;
            double lpy = py + wingHeight;
            double lpz = pz - rz * wingSpan + fz * backOffset;
            mc.particleManager.addParticle(ParticleTypes.CRIT, lpx, lpy, lpz, 0, 0, 0);

            if (t > 0.4) {
                mc.particleManager.addParticle(ParticleTypes.CRIT, rpx, rpy - 0.3, rpz, 0, 0, 0);
                mc.particleManager.addParticle(ParticleTypes.CRIT, lpx, lpy - 0.3, lpz, 0, 0, 0);
            }
        }
    }

    public void explodeNear(double relX, double relY, double relZ, float power) {
        if (mc.player == null || mc.world == null || mc.particleManager == null) return;
        double x = mc.player.getX() + relX;
        double y = mc.player.getY() + relY;
        double z = mc.player.getZ() + relZ;

        mc.player.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.0F);
        for (int i = 0; i < 30; i++) {
            mc.particleManager.addParticle(ParticleTypes.EXPLOSION, x + (Math.random() - 0.5) * power, y + (Math.random() - 0.5) * power, z + (Math.random() - 0.5) * power, 0, 0, 0);
        }
    }

    public void swingHand() {
        if (mc.player != null) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    public void dropItem() {
        if (mc.player != null) {
            mc.player.dropSelectedItem(false);
        }
    }

    public void playSound(String soundName) {
        if (mc.player != null && mc.world != null) {
            mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }
    }

    public void attackNearest(double radius) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        Box searchBox = mc.player.getBoundingBox().expand(radius);
        List<Entity> entities = mc.world.getOtherEntities(mc.player, searchBox, e -> e instanceof LivingEntity && e.isAlive());

        if (!entities.isEmpty()) {
            entities.sort(Comparator.comparingDouble(e -> e.distanceTo(mc.player)));
            Entity target = entities.get(0);
            mc.interactionManager.attackEntity(mc.player, target);
            mc.player.swingHand(Hand.MAIN_HAND);
            spawnParticle("crit", target.getX() - mc.player.getX(), target.getY() - mc.player.getY(), target.getZ() - mc.player.getZ());
        }
    }
}
