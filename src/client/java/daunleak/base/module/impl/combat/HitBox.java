package daunleak.base.module.impl.combat;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 16);

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!drawBox.getValue() || mc.level == null || mc.player == null || mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f matrix = event.getMatrixStack().last().pose();
        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);
        VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);

        int color = ColorUtil.fade(1);
        int cB = ColorUtil.replAlpha(color, 0.35f);
        int cT = ColorUtil.replAlpha(color, 0.1f);

        float exp = expand.getValue();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            if (onlyPlayers.getValue() && !(entity instanceof Player)) continue;
            if (mc.player.distanceTo(entity) > 40.0F) continue;

            AABB box = entity.getBoundingBox().inflate(exp);
            float x0 = (float) (box.minX - cam.x);
            float y0 = (float) (box.minY - cam.y);
            float z0 = (float) (box.minZ - cam.z);
            float x1 = (float) (box.maxX - cam.x);
            float y1 = (float) (box.maxY - cam.y);
            float z1 = (float) (box.maxZ - cam.z);

            drawGradientBox(buffer, matrix, x0, y0, z0, x1, y1, z1, cB, cT);
        }

        immediate.endBatch();
    }

    private static void drawGradientBox(VertexConsumer b, Matrix4f m,
                                        float x0, float y0, float z0,
                                        float x1, float y1, float z1,
                                        int cB, int cT) {

        b.addVertex(m, x0, y0, z0).setColor(cB);
        b.addVertex(m, x1, y0, z0).setColor(cB);
        b.addVertex(m, x1, y0, z1).setColor(cB);
        b.addVertex(m, x0, y0, z1).setColor(cB);

        b.addVertex(m, x0, y1, z0).setColor(cT);
        b.addVertex(m, x0, y1, z1).setColor(cT);
        b.addVertex(m, x1, y1, z1).setColor(cT);
        b.addVertex(m, x1, y1, z0).setColor(cT);

        b.addVertex(m, x0, y0, z1).setColor(cB);
        b.addVertex(m, x1, y0, z1).setColor(cB);
        b.addVertex(m, x1, y1, z1).setColor(cT);
        b.addVertex(m, x0, y1, z1).setColor(cT);

        b.addVertex(m, x1, y0, z0).setColor(cB);
        b.addVertex(m, x0, y0, z0).setColor(cB);
        b.addVertex(m, x0, y1, z0).setColor(cT);
        b.addVertex(m, x1, y1, z0).setColor(cT);

        b.addVertex(m, x0, y0, z0).setColor(cB);
        b.addVertex(m, x0, y0, z1).setColor(cB);
        b.addVertex(m, x0, y1, z1).setColor(cT);
        b.addVertex(m, x0, y1, z0).setColor(cT);

        b.addVertex(m, x1, y0, z1).setColor(cB);
        b.addVertex(m, x1, y0, z0).setColor(cB);
        b.addVertex(m, x1, y1, z0).setColor(cT);
        b.addVertex(m, x1, y1, z1).setColor(cT);
    }

    private static final RenderPipeline BOX_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "hitbox_box"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType BOX_LAYER = RenderType.create(
            "hitbox_box",
            RenderSetup.builder(BOX_PIPELINE).createRenderSetup()
    );
}
