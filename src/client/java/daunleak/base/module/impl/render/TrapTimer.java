package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.font.Fonts;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Trap Timer",
        desc = "Таймер нахождения в ловушке",
        category = Category.RENDER
)
public class TrapTimer extends Module {

    public static TrapTimer INSTANCE;

    public static TrapTimer get() {
        return Instance.get(TrapTimer.class);
    }

    private static final String TRAPKA_SOUND = "block.piston.extend";
    private static final float TRAPKA_PITCH = 0.500f;
    private static final float TRAPKA_VOLUME = 0.700f;
    private static final long TRAPKA_DURATION = 15000;

    private static final String PLAST_SOUND = "block.anvil.place";
    private static final float PLAST_PITCH = 1.100f;
    private static final float PLAST_VOLUME = 0.700f;
    private static final long PLAST_DURATION = 15000;

    private static final String DRAGON_TRAP_SOUND = "entity.ender_dragon.growl";
    private static final float DRAGON_TRAP_PITCH = 1.000f;
    private static final float DRAGON_TRAP_VOLUME = 0.200f;
    private static final long DRAGON_TRAP_DURATION = 30000;
    private static final long DRAGON_PLAST_DURATION = 20000;

    public final ModeSetting mode = new ModeSetting(
            this,
            "Режим",
            "SpookyTime",
            "SpookyTime"
    );

    private final List<TrapPosition> trapPositions = new CopyOnWriteArrayList<>();
    private int previousNetheriteHoeCount = -1;

    public TrapTimer() {
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        trapPositions.clear();
        previousNetheriteHoeCount = -1;
    }

    @Override
    public void onDisable() {
        trapPositions.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || mc.level == null) return;

        int currentCount = countNetheriteHoeInInventory();

        if (previousNetheriteHoeCount == -1) {
            previousNetheriteHoeCount = currentCount;
            return;
        }

        if (previousNetheriteHoeCount > 0 && currentCount < previousNetheriteHoeCount) {
            Vec3 playerPosition = mc.player.position();
            TrapPosition trap = new TrapPosition(playerPosition, System.currentTimeMillis(), TrapType.TRAPKA, TRAPKA_DURATION);
            trap.typeDetermined = true;
            trapPositions.add(trap);
        }

        previousNetheriteHoeCount = currentCount;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() || event.getPacket() == null) return;
        if (mc.player == null || mc.level == null) return;

        if (event.getPacket() instanceof ClientboundSoundPacket packet) {
            try {
                var soundEntry = packet.getSound().value();
                if (soundEntry == null) return;

                var soundId = BuiltInRegistries.SOUND_EVENT.getKey(soundEntry);
                if (soundId == null) return;

                String soundName = soundId.getPath();
                float pitch = packet.getPitch();
                float volume = packet.getVolume();
                Vec3 position = new Vec3(packet.getX(), packet.getY(), packet.getZ());

                TrapType detectedType = null;
                long duration = 0;

                if (mode.is("SpookyTime") &&
                        soundName.equals(TRAPKA_SOUND) &&
                        Math.abs(pitch - 0.500f) < 0.01f &&
                        Math.abs(volume - 0.500f) < 0.01f) {
                    detectedType = TrapType.TRAPKA;
                    duration = 15000;
                }

                else if (mode.is("SpookyTime") &&
                        soundName.equals(PLAST_SOUND) &&
                        Math.abs(pitch - 0.500f) < 0.01f &&
                        Math.abs(volume - 0.500f) < 0.01f) {
                    TrapPosition tempPosition = new TrapPosition(position, System.currentTimeMillis(), TrapType.PLAST, 20000);
                    tempPosition.typeDetermined = false;
                    tempPosition.needsNetheriteCheck = true;
                    trapPositions.add(tempPosition);
                    return;
                }

                else if (mode.is("SpookyTime") &&
                        soundName.equals(DRAGON_TRAP_SOUND) &&
                        Math.abs(pitch - 0.700f) < 0.01f &&
                        Math.abs(volume - 0.500f) < 0.01f) {
                    TrapPosition tempPosition = new TrapPosition(position, System.currentTimeMillis(), TrapType.DRAGON_PLAST, DRAGON_PLAST_DURATION);
                    tempPosition.typeDetermined = false;
                    trapPositions.add(tempPosition);
                    determineDragonType(tempPosition);
                    return;
                }

                if (detectedType != null) {
                    trapPositions.add(new TrapPosition(position, System.currentTimeMillis(), detectedType, duration));
                }
            } catch (Exception ignored) {}
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || mc.level == null || trapPositions.isEmpty()) return;

        long currentTime = System.currentTimeMillis();

        for (TrapPosition trap : trapPositions) {
            if (!trap.typeDetermined) {
                if (currentTime - trap.creationTime > 50) {
                    if (trap.type == TrapType.DRAGON_PLAST) {
                        determineDragonType(trap);
                    }
                    if (currentTime - trap.creationTime > 300) {
                        trap.typeDetermined = true;
                    }
                }
            }

            if (trap.needsNetheriteCheck && currentTime - trap.creationTime >= 500) {
                if (hasNetheriteBlockInRadius(trap.position, 5, 9, 5)) {
                    trap.type = TrapType.DRAGON_PLAST;
                    trap.duration = 30000;
                } else {
                    trap.type = TrapType.PLAST;
                    trap.duration = 20000;
                }
                trap.needsNetheriteCheck = false;
                trap.typeDetermined = true;
            }
        }

        trapPositions.removeIf(trap ->
                (trap.typeDetermined && currentTime - trap.creationTime > trap.duration) ||
                (!trap.typeDetermined && currentTime - trap.creationTime > 1000)
        );

        if (trapPositions.isEmpty()) return;

        GuiGraphicsExtractor context = event.getDrawContext();
        float fontSize = 7.0f;

        for (TrapPosition trap : trapPositions) {
            if (!trap.typeDetermined && (currentTime - trap.creationTime < 50)) continue;

            long elapsed = currentTime - trap.creationTime;
            long remaining = trap.duration - elapsed;
            float remainingSeconds = remaining / 1000.0f;

            if (remainingSeconds <= 0) continue;

            Vec3 screenPos = Projection.worldSpaceToScreenSpace(new Vec3(trap.position.x, trap.position.y + 2.0, trap.position.z));
            if (screenPos == null || screenPos.z <= 0 || screenPos.z >= 1) {
                continue;
            }

            String timeLabel = String.format(Locale.ROOT, "%.1fs", remainingSeconds);
            float textWidth = Fonts.sf_medium.getWidth(timeLabel, fontSize);

            float iconSize = 10.0f;
            float gap = 4.0f;
            float padding = 2.5f;
            float totalHeight = 12.0f;

            float totalWidth = iconSize + gap + textWidth + padding * 2;
            float x = (float) screenPos.x - totalWidth / 2f;
            float y = (float) screenPos.y - totalHeight / 2f;

            int bgColor = ColorUtil.getColor(0, 0, 0, 140);
            int textColor = ColorUtil.WHITE;

            Draw.rect(x, y, iconSize + padding * 2, totalHeight, bgColor, 2.5f);

            ItemStack icon;
            if (trap.type == TrapType.TRAPKA || trap.type == TrapType.DRAGON_TRAP) {
                icon = Items.NETHERITE_SCRAP.getDefaultInstance();
            } else {
                icon = Items.DRIED_KELP.getDefaultInstance();
            }

            ItemRender.drawItemWithContext(context, icon, x + padding - 0.5f, y + (totalHeight - iconSize) / 2f, iconSize / 16.0f, 1.0f);

            float textBgX = x + iconSize + padding * 2 + gap;
            Draw.rect(textBgX, y, textWidth + padding * 2, totalHeight, bgColor, 2.5f);

            float textY = y + (totalHeight - Fonts.sf_medium.getHeight(fontSize)) / 2f;
            Fonts.sf_medium.draw(timeLabel, textBgX + padding, textY, fontSize, textColor);
        }
    }

    private void determineDragonType(TrapPosition trap) {
        if (trap.typeDetermined || mc.level == null) return;

        if (hasRespawnAnchorInRadius(trap.position, 6)) {
            trap.type = TrapType.DRAGON_TRAP;
            trap.duration = DRAGON_TRAP_DURATION;
            trap.typeDetermined = true;
        }
    }

    private boolean hasRespawnAnchorInRadius(Vec3 position, int radius) {
        if (mc.level == null) return false;

        BlockPos centerPos = BlockPos.containing(position);

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -3; y <= 3; y++) {
                    BlockPos checkPos = centerPos.offset(x, y, z);
                    try {
                        if (mc.level.getBlockState(checkPos).getBlock() == Blocks.RESPAWN_ANCHOR) {
                            return true;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        return false;
    }

    private boolean hasNetheriteBlockInRadius(Vec3 position, int radiusX, int radiusY, int radiusZ) {
        if (mc.level == null) return false;

        BlockPos centerPos = BlockPos.containing(position);

        for (int x = -radiusX; x <= radiusX; x++) {
            for (int z = -radiusZ; z <= radiusZ; z++) {
                for (int y = -radiusY; y <= radiusY; y++) {
                    BlockPos checkPos = centerPos.offset(x, y, z);
                    try {
                        if (mc.level.getBlockState(checkPos).getBlock() == Blocks.NETHERITE_BLOCK) {
                            return true;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        return false;
    }

    private int countNetheriteHoeInInventory() {
        if (mc.player == null || mc.player.getInventory() == null) return 0;

        int count = 0;
        for (int i = 0; i < 45; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.NETHERITE_HOE)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public void addTrapTimer(Vec3 position) {
        if (mode.is("SpookyTime")) return;

        TrapPosition trap = new TrapPosition(position, System.currentTimeMillis(), TrapType.TRAPKA, TRAPKA_DURATION);
        trap.typeDetermined = true;
        trapPositions.add(trap);
    }

    public void addPlastTimer(Vec3 position) {
        if (mode.is("SpookyTime")) return;

        TrapPosition trap = new TrapPosition(position, System.currentTimeMillis(), TrapType.PLAST, PLAST_DURATION);
        trap.typeDetermined = true;
        trapPositions.add(trap);
    }

    public enum TrapType {
        TRAPKA,
        PLAST,
        DRAGON_TRAP,
        DRAGON_PLAST
    }

    public static class TrapPosition {
        public final Vec3 position;
        public final long creationTime;
        public TrapType type;
        public long duration;
        public boolean typeDetermined;
        public boolean needsNetheriteCheck;

        public TrapPosition(Vec3 position, long creationTime, TrapType type, long duration) {
            this.position = position;
            this.creationTime = creationTime;
            this.type = type;
            this.duration = duration;
            this.typeDetermined = (type != null);
            this.needsNetheriteCheck = false;
        }
    }
}
