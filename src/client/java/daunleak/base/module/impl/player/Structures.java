package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.mixin.BossBarHudAccessor;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@ModuleInfo(
        name = "Structures",
        desc = "Поиск и отображение структур в мире",
        category = Category.PLAYER
)
public class Structures extends Module {

    public final BooleanSetting showBossBar = new BooleanSetting(this, "Отображать боссбар", true);
    public final BooleanSetting showTags = new BooleanSetting(this, "Отображать метки", true);

    private final Set<Block> allowedBlocks = Set.of(
            Blocks.QUARTZ_BLOCK, Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.INFESTED_MOSSY_STONE_BRICKS,
            Blocks.PURPUR_PILLAR, Blocks.END_STONE_BRICKS, Blocks.NETHER_BRICKS, Blocks.GILDED_BLACKSTONE,
            Blocks.PRISMARINE_BRICKS, Blocks.ICE, Blocks.NETHER_WART_BLOCK, Blocks.RESPAWN_ANCHOR,
            Blocks.NETHERITE_BLOCK, Blocks.WHITE_STAINED_GLASS, Blocks.BLACK_CONCRETE, Blocks.POLISHED_BASALT
    );

    private final List<ActiveStructure> structures = new CopyOnWriteArrayList<>();
    private final Set<BlockPos> collectedPositions = new HashSet<>();
    private int processTicks = 0;

    public static Structures get() {
        return Instance.get(Structures.class);
    }

    public Structures() {}

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled() || mc.world == null) return;

        if (!event.isSend() && event.getPacket() instanceof BlockUpdateS2CPacket packet) {
            BlockPos pos = packet.getPos();
            Block newBlock = packet.getState().getBlock();
            if (allowedBlocks.contains(newBlock) && !allowedBlocks.contains(mc.world.getBlockState(pos).getBlock())) {
                collectedPositions.add(pos);
                processTicks = 2;
            }
        } else if (!event.isSend() && event.getPacket() instanceof ChunkDeltaUpdateS2CPacket packet) {
            packet.visitUpdates((pos, state) -> {
                if (allowedBlocks.contains(state.getBlock()) && !allowedBlocks.contains(mc.world.getBlockState(pos).getBlock())) {
                    collectedPositions.add(pos);
                    processTicks = 2;
                }
            });
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null) return;

        structures.removeIf(struct -> {
            if (struct.isExpired()) {
                struct.removeBossBar();
                return true;
            }
            return false;
        });

        for (ActiveStructure struct : structures) {
            float remaining = struct.getRemaining();
            float progress = struct.getProgress();

            if (showBossBar.getValue() && struct.box.contains(mc.player.getBlockPos())) {
                struct.updateBossBar(remaining, progress);
            } else {
                struct.removeBossBar();
            }
        }

        if (processTicks > 0) {
            processTicks--;
            if (processTicks == 0 && !collectedPositions.isEmpty()) {
                BlockBox box = BlockBox.encompassPositions(collectedPositions).orElse(null);
                if (box != null) {
                    for (StructureType type : StructureType.values()) {
                        if (type.matches(box, collectedPositions)) {
                            structures.add(new ActiveStructure(type, box));
                            break;
                        }
                    }
                }
                collectedPositions.clear();
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (!showTags.getValue() || mc.player == null || mc.world == null || structures.isEmpty()) return;

        for (ActiveStructure struct : structures) {
            float remaining = struct.getRemaining();
            if (remaining <= 0) continue;

            BlockBox b = struct.box;
            double centerX = (b.getMinX() + b.getMaxX() + 1) / 2.0;
            double centerY = (b.getMinY() + b.getMaxY() + 1) / 2.0;
            double centerZ = (b.getMinZ() + b.getMaxZ() + 1) / 2.0;

            Vec3d screen = Projection.worldSpaceToScreenSpace(new Vec3d(centerX, centerY, centerZ));
            if (screen.z <= 0.0 || screen.z >= 1.0) continue;

            float x = (float) screen.x;
            float y = (float) screen.y;

            String text = String.format(Locale.US, "%.1f", remaining);
            float textWidth = Fonts.gt_regular.getWidth(text, 7.5f);
            float totalTextWidth = textWidth + 6.0f;
            float totalWidth = 14.0f + totalTextWidth;

            float iconBoxX = x - (totalWidth / 2.0f);
            float iconBoxY = y - 6.0f;
            float rectAlpha = 0.85f;

            RenderUtil.Render2D.glow(iconBoxX, iconBoxY, 12.0f, 12.0f, ColorUtil.getColor(0, 0.15f), 2.0f, 6, 1);
            RenderUtil.Render2D.rect(iconBoxX, iconBoxY, 12.0f, 12.0f, ColorUtil.getColor(0, rectAlpha), 2.0f);

            ItemStack stack = struct.type.iconItem.getDefaultStack();
            ItemRender.drawItemCenteredWithContext(event.getDrawContext(), stack, iconBoxX + 6.0f, iconBoxY + 6.0f, 10.0f, 1.0f);

            float textBoxX = iconBoxX + 14.0f;
            RenderUtil.Render2D.glow(textBoxX, iconBoxY, totalTextWidth, 12.0f, ColorUtil.getColor(0, 0.15f), 2.0f, 6, 1);
            RenderUtil.Render2D.rect(textBoxX, iconBoxY, totalTextWidth, 12.0f, ColorUtil.getColor(0, rectAlpha), 2.0f);

            Fonts.gt_regular.draw(text, textBoxX + ((totalTextWidth - textWidth) / 2.0f), iconBoxY + 2.5f, 7.5f, -1);
        }
    }

    @Override
    public void onDisable() {
        for (ActiveStructure struct : structures) {
            struct.removeBossBar();
        }
        structures.clear();
        collectedPositions.clear();
        processTicks = 0;
        super.onDisable();
    }

    public static class ActiveStructure {
        public final StructureType type;
        public final BlockBox box;
        public final long startTime;
        public final Animation anim = new Animation();
        private ClientBossBar bossBar;

        public ActiveStructure(StructureType type, BlockBox box) {
            this.type = type;
            this.box = box;
            this.startTime = System.currentTimeMillis();
        }

        public long getElapsed() {
            return System.currentTimeMillis() - startTime;
        }

        public float getRemaining() {
            return Math.max(0.0f, (type.duration - getElapsed()) / 1000.0f);
        }

        public float getProgress() {
            return Math.max(0.0f, Math.min(1.0f, getRemaining() / (type.duration / 1000.0f)));
        }

        public boolean isExpired() {
            return getElapsed() >= type.duration;
        }

        public void updateBossBar(float remaining, float progress) {
            MutableText text = Text.literal(String.format(Locale.US, "%s — %.1f сек", type.displayName, remaining));
            if (bossBar == null) {
                bossBar = new ClientBossBar(UUID.randomUUID(), text, progress, BossBar.Color.PURPLE, BossBar.Style.PROGRESS, false, false, false);
                if (mc.inGameHud != null && mc.inGameHud.getBossBarHud() instanceof BossBarHudAccessor accessor) {
                    accessor.getBossBars().put(bossBar.getUuid(), bossBar);
                }
            } else {
                bossBar.setName(text);
                bossBar.setPercent(progress);
            }
        }

        public void removeBossBar() {
            if (bossBar != null) {
                if (mc.inGameHud != null && mc.inGameHud.getBossBarHud() instanceof BossBarHudAccessor accessor) {
                    accessor.getBossBars().remove(bossBar.getUuid());
                }
                bossBar = null;
            }
        }
    }

    public enum StructureType {
        DRAGON_TRAPKA("Драконья трапка", new int[][]{{7, 7, 7}, {7, 7, 6}}, true, 30000L, Items.NETHERITE_SCRAP),
        TRAPKA("Трапка", new int[][]{{5, 5, 5}, {5, 5, 4}, {5, 6, 5}, {5, 6, 4}}, true, 15000L, Items.NETHERITE_SCRAP),
        DRAGON_PLAST("Драконий пласт", new int[][]{{7, 7, 2}, {7, 7, 1}}, true, 20000L, Items.DRIED_KELP),
        PLAST("Пласт", new int[][]{{5, 5, 2}, {5, 5, 1}}, true, 20000L, Items.DRIED_KELP),
        GARMOSHKA("Пласт (гармошка)", new int[][]{{5, 5, 5}, {5, 6, 5}}, false, 20000L, Items.DRIED_KELP);

        public final String displayName;
        public final int[][] dimensions;
        public final boolean hollow;
        public final long duration;
        public final Item iconItem;

        StructureType(String displayName, int[][] dimensions, boolean hollow, long duration, Item iconItem) {
            this.displayName = displayName;
            this.dimensions = dimensions;
            this.hollow = hollow;
            this.duration = duration;
            this.iconItem = iconItem;
        }

        public boolean matches(BlockBox box, Set<BlockPos> positions) {
            int[] size = {box.getBlockCountX(), box.getBlockCountY(), box.getBlockCountZ()};
            Arrays.sort(size);
            for (int[] dim : dimensions) {
                int[] sorted = dim.clone();
                Arrays.sort(sorted);
                if (Arrays.equals(size, sorted)) {
                    return this.hollow == positions.stream().noneMatch(pos ->
                            pos.getX() > box.getMinX() && pos.getX() < box.getMaxX()
                                    && pos.getY() > box.getMinY() && pos.getY() < box.getMaxY()
                                    && pos.getZ() > box.getMinZ() && pos.getZ() < box.getMaxZ()
                    );
                }
            }
            return false;
        }
    }
}
