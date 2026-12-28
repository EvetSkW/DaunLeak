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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

@ModuleInfo(name = "Block ESP",
        desc = "Подсвечивает блоки в радиусе", category = Category.RENDER)
public class BlockEsp extends Module {

    public SliderSetting radius = new SliderSetting(this, "Радиус", 30, 5, 60, 5);

    private static BlockEsp instance;
    private final List<String> blockIds = new CopyOnWriteArrayList<>();
    private final List<BlockPos> foundBlocks = new CopyOnWriteArrayList<>();
    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 18);
    private int scanTick = 0;

    public BlockEsp() {
        instance = this;
    }

    public static BlockEsp getInstance() {
        return instance;
    }

    public boolean addBlock(Block block) {
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        if (blockIds.contains(id)) return false;
        blockIds.add(id);
        rescan();
        return true;
    }

    public boolean removeBlock(Block block) {
        boolean removed = blockIds.remove(BuiltInRegistries.BLOCK.getKey(block).toString());
        if (removed) rescan();
        return removed;
    }

    public int clearBlocks() {
        int count = blockIds.size();
        blockIds.clear();
        rescan();
        return count;
    }

    public Set<Block> getTargetBlocks() {
        Set<Block> targetBlocks = new HashSet<>();
        for (String id : blockIds) {
            Identifier identifier = Identifier.tryParse(id);
            if (identifier != null) {
                BuiltInRegistries.BLOCK.getOptional(identifier).ifPresent(targetBlocks::add);
            }
        }
        return targetBlocks;
    }

    public List<BlockPos> getFoundBlocks() {
        return foundBlocks;
    }

    @Override
    protected void onDisable() {
        foundBlocks.clear();
        scanTick = 0;
    }

    public void rescan() {
        scanTick = 5;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.level == null || mc.player == null) {
            foundBlocks.clear();
            return;
        }
        Set<Block> targetBlocks = getTargetBlocks();
        if (targetBlocks.isEmpty()) {
            foundBlocks.clear();
            return;
        }
        if (++scanTick < 5) return;
        scanTick = 0;

        List<BlockPos> found = new ArrayList<>();
        int r = radius.getValue().intValue();
        int px = mc.player.getBlockX();
        int py = mc.player.getBlockY();
        int pz = mc.player.getBlockZ();
        int minY = mc.level.getMinY();
        int maxY = mc.level.getMaxY();

        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        outer:
        for (int x = px - r; x <= px + r; x++) {
            for (int z = pz - r; z <= pz + r; z++) {
                if (!mc.level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = Math.max(minY, py - r); y <= Math.min(maxY, py + r); y++) {
                    mutable.set(x, y, z);
                    Block block = mc.level.getBlockState(mutable).getBlock();
                    if (targetBlocks.contains(block)) {
                        found.add(mutable.immutable());
                        if (found.size() >= 2000) break outer;
                    }
                }
            }
        }

        foundBlocks.clear();
        foundBlocks.addAll(found);
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.level == null || mc.player == null || foundBlocks.isEmpty()) return;

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);
        Matrix4f matrix = e.getMatrixStack().last().pose();
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        int color = ColorUtil.fade(1);
        int cB = ColorUtil.replAlpha(color, 0.7f);
        int cT = ColorUtil.replAlpha(color, 0.0f);

        VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);

        for (BlockPos pos : foundBlocks) {
            float x0 = (float) (pos.getX() - cam.x);
            float y0 = (float) (pos.getY() - cam.y);
            float z0 = (float) (pos.getZ() - cam.z);
            drawGradientBox(buffer, matrix, x0, y0, z0, x0 + 1f, y0 + 1f, z0 + 1f, cB, cT);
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
                    .withLocation(Identifier.fromNamespaceAndPath("client", "block_esp"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType BOX_LAYER = RenderType.create(
            "block_esp",
            RenderSetup.builder(BOX_PIPELINE).createRenderSetup()
    );
}
