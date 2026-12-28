package daunleak.base.module.impl.utils;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.notification.NotificationManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "DanjHelper",
        desc = "Помощник для прохождения данжей",
        category = Category.OTHER
)
public class DanjHelper extends Module {

    private final Map<BlockPos, DanjBlockData> trackedBlocks = new ConcurrentHashMap<>();
    private final Set<BlockPos> gpsNotified = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<BlockPos> chatNotified = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(с|s|сек|sec)");

    private static final int COLOR_RED = ColorUtil.getColor(255, 60, 60, 180);
    private static final int COLOR_YELLOW = ColorUtil.getColor(255, 220, 50, 180);
    private static final int COLOR_GREEN = ColorUtil.getColor(60, 255, 60, 180);
    private static final int COLOR_UNKNOWN = ColorUtil.getColor(180, 180, 180, 120);

    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 18);

    private static final RenderPipeline BOX_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "danj_helper_esp"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType BOX_LAYER = RenderType.create(
            "danj_helper_esp",
            RenderSetup.builder(BOX_PIPELINE).createRenderSetup()
    );

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.level == null) return;
        if (!isInDanjZone()) return;

        scanBarrelsAndHolograms();
        checkNotifications();
    }

    private boolean isInDanjZone() {
        if (mc.player == null) return false;
        double x = mc.player.getX();
        double z = mc.player.getZ();
        return Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
    }

    private boolean isBlockInZone(BlockPos pos) {
        if (mc.player == null) return false;
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        boolean inXZ = Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
        boolean inY = Math.abs(y - mc.player.getY()) <= 30.0;
        return inXZ && inY;
    }

    private void scanBarrelsAndHolograms() {
        AABB box = mc.player.getBoundingBox().inflate(32.0);
        List<Entity> entities = mc.level.getEntities(mc.player, box);

        for (Entity entity : entities) {
            if (!(entity instanceof ArmorStand armorStand)) continue;

            if (!armorStand.hasCustomName() || armorStand.getCustomName() == null) continue;

            String name = armorStand.getCustomName().getString();
            String clean = ColorUtil.removeFormatting(name);
            if (clean == null) continue;

            long seconds = parseTimeToSeconds(clean);
            if (seconds >= 0) {
                BlockPos pos = armorStand.blockPosition().below();
                trackedBlocks.computeIfAbsent(pos, DanjBlockData::new).updateFromHologram(seconds);
            }
        }
    }

    private long parseTimeToSeconds(String text) {
        Matcher timeMatcher = TIME_PATTERN.matcher(text);
        if (timeMatcher.find()) {
            if (timeMatcher.group(3) != null) {
                int hours = Integer.parseInt(timeMatcher.group(1));
                int minutes = Integer.parseInt(timeMatcher.group(2));
                int seconds = Integer.parseInt(timeMatcher.group(3));
                return hours * 3600L + minutes * 60L + seconds;
            } else {
                int minutes = Integer.parseInt(timeMatcher.group(1));
                int seconds = Integer.parseInt(timeMatcher.group(2));
                return minutes * 60L + seconds;
            }
        }

        Matcher secMatcher = SECONDS_PATTERN.matcher(text);
        if (secMatcher.find()) {
            return Long.parseLong(secMatcher.group(1));
        }

        String stripped = text.replaceAll("[^0-9:]", "").trim();
        if (!stripped.isEmpty() && stripped.matches("\\d+")) {
            long val = Long.parseLong(stripped);
            if (val > 0 && val < 36000) {
                return val;
            }
        }

        return -1;
    }

    private void checkNotifications() {
        for (Map.Entry<BlockPos, DanjBlockData> entry : trackedBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            DanjBlockData data = entry.getValue();

            if (!data.hasTimer()) continue;

            float remaining = data.getRemainingSeconds();
            if (remaining <= 30.0f && remaining > 0.0f) {
                if (!gpsNotified.contains(pos)) {
                    mc.player.connection.sendChat(".gps set " + pos.getX() + " " + pos.getZ());
                    gpsNotified.add(pos);
                }

                if (!chatNotified.contains(pos)) {
                    String msg = "Бочка откроется через " + (int) remaining + " сек! [" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]";

                    NotificationManager.send(msg, NotificationManager.Type.WARNING);
                    chatNotified.add(pos);
                }
            }
        }
    }

    @EventHandler(priority = -500)
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.level == null) return;
        if (!isInDanjZone()) return;

        Matrix4f matrix = event.getMatrixStack().last().pose();
        Vec3 camPos = mc.gameRenderer.mainCamera().position();

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);
        VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);

        ChunkPos playerChunkPos = mc.player.chunkPosition();
        int renderDistance = mc.options.renderDistance().get();

        for (int chunkX = playerChunkPos.x() - renderDistance; chunkX <= playerChunkPos.x() + renderDistance; chunkX++) {
            for (int chunkZ = playerChunkPos.z() - renderDistance; chunkZ <= playerChunkPos.z() + renderDistance; chunkZ++) {
                LevelChunk chunk = mc.level.getChunk(chunkX, chunkZ);
                if (chunk == null) continue;

                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof BarrelBlockEntity) {
                        BlockPos pos = blockEntity.getBlockPos();
                        if (!isBlockInZone(pos)) continue;

                        if (!trackedBlocks.containsKey(pos)) {
                            trackedBlocks.put(pos, new DanjBlockData(pos));
                        }

                        DanjBlockData data = trackedBlocks.get(pos);
                        int color = getTimerColor(data);

                        float x1 = (float) (pos.getX() - camPos.x);
                        float y1 = (float) (pos.getY() - camPos.y);
                        float z1 = (float) (pos.getZ() - camPos.z);

                        int cB = ColorUtil.replAlpha(color, 0.8f);
                        int cT = ColorUtil.replAlpha(color, 0.0f);

                        drawGradientBox(buffer, matrix, x1, y1, z1, x1 + 1f, y1 + 1f, z1 + 1f, cB, cT);
                    }
                }
            }
        }

        immediate.endBatch();
    }

    private int getTimerColor(DanjBlockData data) {
        if (!data.hasTimer()) {
            return COLOR_UNKNOWN;
        }

        float remaining = data.getRemainingSeconds();

        if (remaining <= 0) {
            float pulse = (float) (Math.sin(System.currentTimeMillis() / 200.0) * 0.3 + 0.7);
            int g = (int) (255 * pulse);
            return ColorUtil.getColor(0, g, (int) (128 * pulse), 220);
        }

        if (remaining > 120) {
            return COLOR_RED;
        } else if (remaining > 20) {
            float factor = 1.0f - (remaining - 20f) / 100f;
            return ColorUtil.interpolateColor(COLOR_RED, COLOR_YELLOW, factor);
        } else {
            float factor = 1.0f - remaining / 20f;
            return ColorUtil.interpolateColor(COLOR_YELLOW, COLOR_GREEN, factor);
        }
    }

    private void drawGradientBox(VertexConsumer b, Matrix4f m,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 int cB, int cT) {
        b.addVertex(m, x1, y1, z1).setColor(cB);
        b.addVertex(m, x2, y1, z1).setColor(cB);
        b.addVertex(m, x2, y1, z2).setColor(cB);
        b.addVertex(m, x1, y1, z2).setColor(cB);

        b.addVertex(m, x1, y2, z1).setColor(cT);
        b.addVertex(m, x1, y2, z2).setColor(cT);
        b.addVertex(m, x2, y2, z2).setColor(cT);
        b.addVertex(m, x2, y2, z1).setColor(cT);

        b.addVertex(m, x1, y1, z1).setColor(cB);
        b.addVertex(m, x1, y2, z1).setColor(cT);
        b.addVertex(m, x2, y2, z1).setColor(cT);
        b.addVertex(m, x2, y1, z1).setColor(cB);

        b.addVertex(m, x1, y1, z2).setColor(cB);
        b.addVertex(m, x2, y1, z2).setColor(cB);
        b.addVertex(m, x2, y2, z2).setColor(cT);
        b.addVertex(m, x1, y2, z2).setColor(cT);

        b.addVertex(m, x1, y1, z1).setColor(cB);
        b.addVertex(m, x1, y1, z2).setColor(cB);
        b.addVertex(m, x1, y2, z2).setColor(cT);
        b.addVertex(m, x1, y2, z1).setColor(cT);

        b.addVertex(m, x2, y1, z1).setColor(cB);
        b.addVertex(m, x2, y2, z1).setColor(cT);
        b.addVertex(m, x2, y2, z2).setColor(cT);
        b.addVertex(m, x2, y1, z2).setColor(cB);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetState();
    }

    @Override
    public void onDisable() {
        resetState();
        super.onDisable();
    }

    private void resetState() {
        trackedBlocks.clear();
        gpsNotified.clear();
        chatNotified.clear();
    }

    private static class DanjBlockData {
        final BlockPos pos;
        long readyAtMs = -1L;

        DanjBlockData(BlockPos pos) {
            this.pos = pos;
        }

        void updateFromHologram(long remainingSeconds) {
            this.readyAtMs = System.currentTimeMillis() + remainingSeconds * 1000L;
        }

        boolean hasTimer() {
            return readyAtMs > 0L;
        }

        float getRemainingSeconds() {
            if (readyAtMs <= 0L) return -1.0f;
            float remaining = (float) (readyAtMs - System.currentTimeMillis()) / 1000.0f;
            return Math.max(0.0f, remaining);
        }
    }
}
