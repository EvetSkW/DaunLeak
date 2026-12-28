package daunleak.base.module.impl.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ModuleInfo(
        name = "BaseFinder",
        desc = "Поиск баз и сундуков других игроков",
        category = Category.RENDER
)
public class BaseFriend extends Module {

    public SliderSetting radius = new SliderSetting(this, "Радиус", 60, 5, 60, 5);
    public BooleanSetting outline = new BooleanSetting(this, "Обводка", true);
    public BooleanSetting tracers = new BooleanSetting(this, "Трейсеры", true);

    public BooleanSetting showChests = new BooleanSetting(this, "Сундуки и бочки", true);
    public BooleanSetting showHoppers = new BooleanSetting(this, "Воронки", true);
    public BooleanSetting showTorches = new BooleanSetting(this, "Факела", true);
    public BooleanSetting showObsidian = new BooleanSetting(this, "Обсидиан", true);
    public BooleanSetting showRedstone = new BooleanSetting(this, "Раздатчики/Выбрасыватели", true);
    public BooleanSetting showPlanks = new BooleanSetting(this, "Доски", true);

    private final Set<Block> targetBlocks = new HashSet<>();
    private volatile List<BlockPos> foundBlocks = new ArrayList<>();
    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 18);
    private int scanTick = 5;

    private Set<Block> getActiveTargetBlocks() {
        targetBlocks.clear();

        if (showChests.getValue()) {
            targetBlocks.add(Blocks.CHEST);
            targetBlocks.add(Blocks.TRAPPED_CHEST);
            targetBlocks.add(Blocks.ENDER_CHEST);
            targetBlocks.add(Blocks.BARREL);
        }

        if (showHoppers.getValue()) {
            targetBlocks.add(Blocks.HOPPER);
        }

        if (showTorches.getValue()) {
            targetBlocks.add(Blocks.TORCH);
            targetBlocks.add(Blocks.WALL_TORCH);
            targetBlocks.add(Blocks.SOUL_TORCH);
            targetBlocks.add(Blocks.SOUL_WALL_TORCH);
            targetBlocks.add(Blocks.REDSTONE_TORCH);
            targetBlocks.add(Blocks.REDSTONE_WALL_TORCH);
        }

        if (showObsidian.getValue()) {
            targetBlocks.add(Blocks.OBSIDIAN);
            targetBlocks.add(Blocks.CRYING_OBSIDIAN);
        }

        if (showRedstone.getValue()) {
            targetBlocks.add(Blocks.DISPENSER);
            targetBlocks.add(Blocks.DROPPER);
        }

        if (showPlanks.getValue()) {
            targetBlocks.add(Blocks.OAK_PLANKS);
            targetBlocks.add(Blocks.SPRUCE_PLANKS);
            targetBlocks.add(Blocks.BIRCH_PLANKS);
            targetBlocks.add(Blocks.JUNGLE_PLANKS);
            targetBlocks.add(Blocks.ACACIA_PLANKS);
            targetBlocks.add(Blocks.DARK_OAK_PLANKS);
            targetBlocks.add(Blocks.MANGROVE_PLANKS);
            targetBlocks.add(Blocks.CHERRY_PLANKS);
            targetBlocks.add(Blocks.BAMBOO_PLANKS);
            targetBlocks.add(Blocks.CRIMSON_PLANKS);
            targetBlocks.add(Blocks.WARPED_PLANKS);

            try {
                for (Block block : BuiltInRegistries.BLOCK) {
                    if (block == null) continue;
                    Identifier id = BuiltInRegistries.BLOCK.getKey(block);
                    if (id != null) {
                        String path = id.getPath();
                        if (path.endsWith("_planks") || path.contains("planks")) {
                            targetBlocks.add(block);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        return targetBlocks;
    }

    @Override
    protected void onEnable() {
        scanTick = 5;
        foundBlocks = new ArrayList<>();
    }

    @Override
    protected void onDisable() {
        foundBlocks = new ArrayList<>();
        scanTick = 0;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.level == null || mc.player == null) {
            foundBlocks = new ArrayList<>();
            return;
        }

        Set<Block> targets = getActiveTargetBlocks();
        if (targets.isEmpty()) {
            foundBlocks = new ArrayList<>();
            return;
        }

        if (++scanTick < 5) return;
        scanTick = 0;

        List<BlockPos> found = new ArrayList<>();
        int r = radius.getValue().intValue();
        int rSq = r * r;
        int px = mc.player.getBlockX();
        int py = mc.player.getBlockY();
        int pz = mc.player.getBlockZ();
        int minY = mc.level.getMinY();
        int maxY = mc.level.getMaxY();

        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        for (int dx = -r; dx <= r; dx++) {
            int x = px + dx;
            for (int dz = -r; dz <= r; dz++) {
                int z = pz + dz;
                if (!mc.level.hasChunk(x >> 4, z >> 4)) continue;
                for (int dy = -r; dy <= r; dy++) {
                    int y = py + dy;
                    if (y < minY || y > maxY) continue;
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;

                    mutable.set(x, y, z);
                    Block block = mc.level.getBlockState(mutable).getBlock();
                    if (targets.contains(block)) {
                        found.add(mutable.immutable());
                    }
                }
            }
        }

        found.sort((a, b) -> Double.compare(a.distToLowCornerSqr(px, py, pz), b.distToLowCornerSqr(px, py, pz)));

        if (found.size() > 2000) {
            found = found.subList(0, 2000);
        }

        this.foundBlocks = found;
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        List<BlockPos> blocks = this.foundBlocks;
        if (mc.level == null || mc.player == null || blocks == null || blocks.isEmpty()) return;

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);
        Matrix4f matrix = e.getMatrixStack().last().pose();
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        int color = ColorUtil.fade(1);
        int cB = ColorUtil.replAlpha(color, 0.35f);
        int cT = ColorUtil.replAlpha(color, 0.08f);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b1 = color & 0xFF;

        if (outline.getValue()) {
            VertexConsumer boxBuf = immediate.getBuffer(BOX_LAYER);
            VertexConsumer lineBuf = immediate.getBuffer(LINE_LAYER);

            for (BlockPos pos : blocks) {
                float x0 = (float) (pos.getX() - cam.x);
                float y0 = (float) (pos.getY() - cam.y);
                float z0 = (float) (pos.getZ() - cam.z);
                float x1 = x0 + 1f;
                float y1 = y0 + 1f;
                float z1 = z0 + 1f;

                drawGradientBox(boxBuf, matrix, x0, y0, z0, x1, y1, z1, cB, cT);
                drawBoxOutline(lineBuf, matrix, x0, y0, z0, x1, y1, z1, r, g, b1, 220);
            }
        }

        if (tracers.getValue()) {
            VertexConsumer lineBuf = immediate.getBuffer(LINE_LAYER);
            Vec3 lookVec = Vec3.directionFromRotation(mc.player.getXRot(), mc.player.getYRot());
            float startX = (float) (lookVec.x * 0.15);
            float startY = (float) (lookVec.y * 0.15);
            float startZ = (float) (lookVec.z * 0.15);

            for (BlockPos pos : blocks) {
                float targetX = (float) (pos.getX() + 0.5 - cam.x);
                float targetY = (float) (pos.getY() + 0.5 - cam.y);
                float targetZ = (float) (pos.getZ() + 0.5 - cam.z);

                lineBuf.addVertex(matrix, startX, startY, startZ).setColor(r, g, b1, 220);
                lineBuf.addVertex(matrix, targetX, targetY, targetZ).setColor(r, g, b1, 220);
            }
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

    private static void drawBoxOutline(VertexConsumer b, Matrix4f m,
                                       float x0, float y0, float z0,
                                       float x1, float y1, float z1,
                                       int r, int g, int b1, int a) {

        b.addVertex(m, x0, y0, z0).setColor(r, g, b1, a); b.addVertex(m, x1, y0, z0).setColor(r, g, b1, a);
        b.addVertex(m, x1, y0, z0).setColor(r, g, b1, a); b.addVertex(m, x1, y0, z1).setColor(r, g, b1, a);
        b.addVertex(m, x1, y0, z1).setColor(r, g, b1, a); b.addVertex(m, x0, y0, z1).setColor(r, g, b1, a);
        b.addVertex(m, x0, y0, z1).setColor(r, g, b1, a); b.addVertex(m, x0, y0, z0).setColor(r, g, b1, a);

        b.addVertex(m, x0, y1, z0).setColor(r, g, b1, a); b.addVertex(m, x1, y1, z0).setColor(r, g, b1, a);
        b.addVertex(m, x1, y1, z0).setColor(r, g, b1, a); b.addVertex(m, x1, y1, z1).setColor(r, g, b1, a);
        b.addVertex(m, x1, y1, z1).setColor(r, g, b1, a); b.addVertex(m, x0, y1, z1).setColor(r, g, b1, a);
        b.addVertex(m, x0, y1, z1).setColor(r, g, b1, a); b.addVertex(m, x0, y1, z0).setColor(r, g, b1, a);

        b.addVertex(m, x0, y0, z0).setColor(r, g, b1, a); b.addVertex(m, x0, y1, z0).setColor(r, g, b1, a);
        b.addVertex(m, x1, y0, z0).setColor(r, g, b1, a); b.addVertex(m, x1, y1, z0).setColor(r, g, b1, a);
        b.addVertex(m, x1, y0, z1).setColor(r, g, b1, a); b.addVertex(m, x1, y1, z1).setColor(r, g, b1, a);
        b.addVertex(m, x0, y0, z1).setColor(r, g, b1, a); b.addVertex(m, x0, y1, z1).setColor(r, g, b1, a);
    }

    private static final RenderPipeline BOX_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "base_friend_box"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderPipeline LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "base_friend_line"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType BOX_LAYER = RenderType.create(
            "base_friend_box",
            RenderSetup.builder(BOX_PIPELINE).createRenderSetup()
    );

    private static final RenderType LINE_LAYER = RenderType.create(
            "base_friend_line",
            RenderSetup.builder(LINE_PIPELINE).createRenderSetup()
    );
}
