package daunleak.base.module.impl.combat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

@ModuleInfo(
        name = "HitBox",
        desc = "Увеличивает хитбоксы противников",
        category = Category.COMBAT
)
public class HitBox extends Module {

    public static HitBox get() {
        return Instance.get(HitBox.class);
    }

    public SliderSetting expand = new SliderSetting(this, "Размер", 0.3F, 0.05F, 1.5F, 0.05F);
    public BooleanSetting onlyPlayers = new BooleanSetting(this, "Только игроки", true);
    public BooleanSetting drawBox = new BooleanSetting(this, "Отрисовка бокса", true);

    private final BufferAllocator allocator = new BufferAllocator(1 << 16);

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!drawBox.getValue() || mc.world == null || mc.player == null || mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);

        int color = ColorUtil.fade(1);
        int cB = ColorUtil.replAlpha(color, 0.35f);
        int cT = ColorUtil.replAlpha(color, 0.1f);

        float exp = expand.getValue();

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            if (onlyPlayers.getValue() && !(entity instanceof PlayerEntity)) continue;
            if (mc.player.distanceTo(entity) > 40.0F) continue;

            Box box = entity.getBoundingBox().expand(exp);
            float x0 = (float) (box.minX - cam.x);
            float y0 = (float) (box.minY - cam.y);
            float z0 = (float) (box.minZ - cam.z);
            float x1 = (float) (box.maxX - cam.x);
            float y1 = (float) (box.maxY - cam.y);
            float z1 = (float) (box.maxZ - cam.z);

            drawGradientBox(buffer, matrix, x0, y0, z0, x1, y1, z1, cB, cT);
        }

        immediate.draw();
    }

    private static void drawGradientBox(VertexConsumer b, Matrix4f m,
                                        float x0, float y0, float z0,
                                        float x1, float y1, float z1,
                                        int cB, int cT) {

        b.vertex(m, x0, y0, z0).color(cB);
        b.vertex(m, x1, y0, z0).color(cB);
        b.vertex(m, x1, y0, z1).color(cB);
        b.vertex(m, x0, y0, z1).color(cB);

        b.vertex(m, x0, y1, z0).color(cT);
        b.vertex(m, x0, y1, z1).color(cT);
        b.vertex(m, x1, y1, z1).color(cT);
        b.vertex(m, x1, y1, z0).color(cT);

        b.vertex(m, x0, y0, z1).color(cB);
        b.vertex(m, x1, y0, z1).color(cB);
        b.vertex(m, x1, y1, z1).color(cT);
        b.vertex(m, x0, y1, z1).color(cT);

        b.vertex(m, x1, y0, z0).color(cB);
        b.vertex(m, x0, y0, z0).color(cB);
        b.vertex(m, x0, y1, z0).color(cT);
        b.vertex(m, x1, y1, z0).color(cT);

        b.vertex(m, x0, y0, z0).color(cB);
        b.vertex(m, x0, y0, z1).color(cB);
        b.vertex(m, x0, y1, z1).color(cT);
        b.vertex(m, x0, y1, z0).color(cT);

        b.vertex(m, x1, y0, z1).color(cB);
        b.vertex(m, x1, y0, z0).color(cB);
        b.vertex(m, x1, y1, z0).color(cT);
        b.vertex(m, x1, y1, z1).color(cT);
    }

    private static final RenderPipeline BOX_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "hitbox_box"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer BOX_LAYER = RenderLayer.of(
            "hitbox_box",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(1 << 12).build()
    );
}
