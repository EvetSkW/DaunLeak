package daunleak.base.module.impl.utils;

import daunleak.base.Client;

import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;

import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.math.StopGPT;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ModuleInfo(name = "Chest Stealer",
        desc = "Автоматический быстрый сбор предметов из сундуков", category = Category.OTHER)
public class ChestStealer extends Module {

    public final ModeSetting mode = new ModeSetting(this, "Режим", "Normal", "Warden", "Danj");
    public final BooleanSetting autoClan = new BooleanSetting(this, "AutoClanStorage", false);
    public final BooleanSetting autoEc = new BooleanSetting(this, "Авто /ec", false);
    public final BooleanSetting closeEmpty = new BooleanSetting(this, "Закрывать пустой", true);
    public final BooleanSetting autoOpen = new BooleanSetting(this, "AutoOpen", true);

    private final Set<BlockPos> openedChests = new HashSet<>();
    private final StopGPT timer = new StopGPT();
    private final StopGPT openTimer = new StopGPT();
    private final StopGPT ecTimer = new StopGPT();
    private final StopGPT closeTimer = new StopGPT();
    private long nextDelay = 0;
    private BlockPos lastOpenedChest = null;
    private boolean waitingForLoot = false;

    private enum EcState {
        IDLE, WAITING_EC, MOVING_TO_EC, CLOSING_EC
    }

    private EcState ecState = EcState.IDLE;

    @Override
    public void onEnable() {
        super.onEnable();
        openedChests.clear();
        timer.reset();
        openTimer.reset();
        ecState = EcState.IDLE;
        closeTimer.reset();
        lastOpenedChest = null;
        waitingForLoot = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        openedChests.clear();
        ecState = EcState.IDLE;
        lastOpenedChest = null;
        waitingForLoot = false;
    }

    @EventHandler
    public void onLoadWorld(WorldLoadEvent event) {
        openedChests.clear();
        openTimer.reset();
        timer.reset();
    }

    private String getContainerTitle() {
        if (mc.gui.screen() instanceof ContainerScreen screen) {
            return screen.getTitle().getString();
        }
        return "";
    }

    private boolean isValidContainer() {
        String title = getContainerTitle();
        if (mode.is("Warden")) {
            return title.contains("Сундук");
        } else if (mode.is("Danj")) {
            return title.contains("Бочка");
        }
        return true;
    }

    private boolean isValidStorageContainer() {
        String title = getContainerTitle();
        if (autoClan.getValue()) {
            return title.contains("Клан: Хранилище");
        }
        return true;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || mc.level == null)
            return;

        if ((mode.is("Warden") || mode.is("Danj")) && !autoOpen.getValue() &&
                (mc.gui.screen() instanceof ContainerScreen screen)) {

            if (closeTimer.hasTimePassed(500)) {
                String title = screen.getTitle().getString();

                boolean hasZeroTimer = title.contains("0:00") || title.contains("0.00");
                boolean isContainerEmpty = isContainerEmpty(screen);

                if (hasZeroTimer || (isContainerEmpty && waitingForLoot)) {
                    mc.player.closeContainer();
                    closeTimer.reset();
                    waitingForLoot = true;
                    return;
                }

                if (!isContainerEmpty) {
                    waitingForLoot = false;
                }
            }
        }

        if (autoClan.getValue() && autoEc.getValue()) {
            autoEc.set(false);
        }

        if (ecState != EcState.IDLE) {
            handleEcState();
            return;
        }

        if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
            nextDelay = 0;
            return;
        }

        if (mode.is("Warden") || mode.is("Danj")) {
            double x = mc.player.getX();
            double y = mc.player.getY();
            double z = mc.player.getZ();
            boolean inXZ = Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
            if (!inXZ) {
                return;
            }

            if (!isValidContainer()) {
                return;
            }

            if (screen.getMenu().getRowCount() == 6) {
                return;
            }
        }

        if (!timer.hasTimePassed(nextDelay)) {
            return;
        }

        processChest(screen);
    }

    private void processChest(ContainerScreen screen) {
        int rows = screen.getMenu().getRowCount();
        int containerSize = rows * 9;

        boolean foundItemToSteal = false;
        boolean chestIsEmpty = true;

        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getMenu().getSlot(i);
            if (slot.hasItem()) {
                chestIsEmpty = false;

                boolean shouldSteal = true;
                if (mode.is("Warden") || mode.is("Danj")) {
                    shouldSteal = isValuableItem(slot.getItem());
                }

                if (shouldSteal) {
                    foundItemToSteal = true;
                    mc.gameMode.handleContainerInput(screen.getMenu().containerId, i, 0, ContainerInput.QUICK_MOVE,
                            mc.player);
                    timer.reset();
                    nextDelay = 0;
                    return;
                }
            }
        }

        if (!foundItemToSteal && (chestIsEmpty || closeEmpty.getValue())) {
            mc.player.closeContainer();

            if (autoEc.getValue()) {
                ecState = EcState.WAITING_EC;
                ecTimer.reset();
                mc.player.connection.sendCommand("ec");
            } else if (autoClan.getValue() && !ServerUtil.isPvp()) {

            }
        }
    }

    private void handleEcState() {
        switch (ecState) {
            case WAITING_EC -> {
                if (mc.gui.screen() instanceof ContainerScreen) {
                    ecState = EcState.MOVING_TO_EC;
                    ecTimer.reset();
                    nextDelay = (long) MathUtil.random(120, 150);
                } else if (ecTimer.hasTimePassed(5000)) {
                    ecState = EcState.IDLE;
                }
            }
            case MOVING_TO_EC -> {
                if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
                    ecState = EcState.IDLE;
                    return;
                }
                if (!ecTimer.hasTimePassed(nextDelay))
                    return;

                int rows = screen.getMenu().getRowCount();
                int containerSize = rows * 9;
                int totalSlots = screen.getMenu().slots.size();

                boolean moved = false;
                for (int i = containerSize; i < totalSlots; i++) {
                    Slot slot = screen.getMenu().getSlot(i);
                    if (slot.hasItem() && isValuableItem(slot.getItem())) {
                        mc.gameMode.handleContainerInput(screen.getMenu().containerId, i, 0,
                                ContainerInput.QUICK_MOVE, mc.player);
                        nextDelay = (long) MathUtil.random(120, 150);
                        ecTimer.reset();
                        moved = true;
                        return;
                    }
                }
                if (!moved) {
                    ecState = EcState.CLOSING_EC;
                }
            }
            case CLOSING_EC -> {
                if (mc.gui.screen() != null) {
                    mc.player.closeContainer();
                }
                ecState = EcState.IDLE;
            }
        }
    }

    public boolean isValuableItem(ItemStack stack) {
        Item item = stack.getItem();
        String name = stack.getHoverName().getString();

        if (item == Items.ARROW || name.contains("Стрела"))
            return false;

        if (name.contains("Хлопушка"))
            return false;

        if (name.contains("★")) {
            return true;
        }

        return item == Items.SPLASH_POTION ||
                item == Items.DRAGON_HEAD ||
                item == Items.VILLAGER_SPAWN_EGG ||
                item == Items.ZOMBIE_VILLAGER_SPAWN_EGG ||
                item == Items.DIAMOND ||
                item == Items.NETHERITE_SCRAP ||
                item == Items.NETHERITE_INGOT ||
                item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE ||
                item == Items.ENCHANTED_GOLDEN_APPLE ||
                item == Items.EMERALD_ORE ||
                item == Items.ENDER_EYE ||
                item == Items.TNT ||
                item == Items.NETHER_STAR ||
                item == Items.GOLDEN_APPLE ||
                item == Items.WITHER_SKELETON_SKULL ||
                item == Items.DIAMOND_BLOCK ||
                item == Items.NETHERITE_SWORD ||
                item == Items.NETHERITE_HELMET ||
                item == Items.NETHERITE_LEGGINGS ||
                item == Items.NETHERITE_CHESTPLATE ||
                item == Items.NETHERITE_BOOTS ||
                item == Items.TRIPWIRE_HOOK ||
                item == Items.BEACON ||
                item == Items.SNOWBALL ||
                item == Items.IRON_NUGGET ||
                item == Items.TOTEM_OF_UNDYING ||
                item == Items.ELYTRA ||
                item == Items.REINFORCED_DEEPSLATE;
    }

    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.level == null)
            return;
        if (!mode.is("Warden") && !mode.is("Danj"))
            return;
        if (!autoOpen.getValue())
            return;
        if (mc.gui.screen() instanceof ContainerScreen)
            return;

        double x = mc.player.getX();
        double z = mc.player.getZ();
        boolean inXZ = Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
        if (!inXZ) {
            return;
        }

        BlockPos target = findNearestChest();
        if (target != null) {
            float[] rots = getRotations(target);

            float newYaw = smoothRotation(mc.player.getYRot(), rots[0], 15.0f);
            float newPitch = smoothRotation(mc.player.getXRot(), rots[1], 15.0f);

            RotationProcess.update(new Rotation(newYaw, newPitch), 400, 400, 1, 1);

            if (openTimer.hasTimePassed(200)) {
                double maxDistance = 16.0;
                if (mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5)) < maxDistance) {
                    BlockHitResult hit = new BlockHitResult(new net.minecraft.world.phys.Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5), Direction.UP, target, false);
                    mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
                    mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                    openedChests.add(target);
                    openTimer.reset();
                }
            }
        }
    }

    private BlockPos findNearestChest() {
        BlockPos playerPos = mc.player.blockPosition();
        BlockPos best = null;
        double bestDist = 36.0;

        for (int x = -6; x <= 6; x++) {
            for (int y = -6; y <= 6; y++) {
                for (int z = -6; z <= 6; z++) {
                    BlockPos pos = playerPos.offset(x, y, z);

                    boolean isTargetBlock = false;
                    if (mode.is("Warden")) {
                        isTargetBlock = mc.level.getBlockState(pos).getBlock() == Blocks.CHEST
                                || mc.level.getBlockState(pos).getBlock() == Blocks.TRAPPED_CHEST;
                    } else if (mode.is("Danj")) {
                        isTargetBlock = mc.level.getBlockState(pos).getBlock() == Blocks.BARREL;
                    } else {
                        isTargetBlock = mc.level.getBlockState(pos).getBlock() == Blocks.CHEST
                                || mc.level.getBlockState(pos).getBlock() == Blocks.TRAPPED_CHEST
                                || mc.level.getBlockState(pos).getBlock() == Blocks.BARREL;
                    }

                    if (isTargetBlock) {
                        double dist = new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).distanceToSqr(mc.player.position());
                        if (dist > 36.0)
                            continue;

                        if (openedChests.contains(pos))
                            continue;

                        if (hasTimerHologram(pos))
                            continue;

                        if (dist < bestDist) {
                            bestDist = dist;
                            best = pos;
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean isContainerEmpty(ContainerScreen screen) {
        int rows = screen.getMenu().getRowCount();
        int containerSize = rows * 9;
        for (int i = 0; i < containerSize; i++) {
            if (screen.getMenu().getSlot(i).hasItem()) {
                return false;
            }
        }
        return true;
    }

    private boolean hasTimerHologram(BlockPos pos) {
        AABB box = new AABB(pos).inflate(0, 2, 0);
        List<ArmorStand> stands = mc.level.getEntitiesOfClass(ArmorStand.class, box, val -> true);
        for (ArmorStand stand : stands) {
            if (stand.hasCustomName()) {
                String name = stand.getCustomName().getString();
                if (name.matches(".*\\d.*") || name.contains(":")) {
                    return true;
                }
            }
        }
        return false;
    }

    private float[] getRotations(BlockPos pos) {
        Vec3 eyesPos = mc.player.getEyePosition();
        Vec3 targetPos = new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        double dX = targetPos.x - eyesPos.x;
        double dY = targetPos.y - eyesPos.y;
        double dZ = targetPos.z - eyesPos.z;
        double dist = Math.sqrt(dX * dX + dZ * dZ);

        float yaw = (float) (Math.atan2(dZ, dX) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float) (-(Math.atan2(dY, dist) * 180.0 / Math.PI));
        return new float[] { yaw, pitch };
    }

    private float smoothRotation(float current, float target, float maxStep) {
        float delta = Mth.wrapDegrees(target - current);
        if (delta > maxStep)
            delta = maxStep;
        if (delta < -maxStep)
            delta = -maxStep;
        return current + delta;
    }
}
