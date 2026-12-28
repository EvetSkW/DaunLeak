package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.impl.render.BlockEsp;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.StopGPT;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "Auto Mine",
        desc = "Автоматическое копание руды и блоков",
        category = Category.OTHER
)
public class AutoMine extends Module {

    public final SliderSetting reachRange = new SliderSetting(this, "Дистанция ломки", 4.2f, 3.0f, 5.0f, 0.1f);
    public final SliderSetting maxWaitTime = new SliderSetting(this, "Макс. ожидание (сек)", 30.0f, 10.0f, 60.0f, 1.0f);
    public final SliderSetting maxHeightReach = new SliderSetting(this, "Макс. высота блока", 6.0f, 3.0f, 10.0f, 1.0f);
    public final BooleanSetting humanMoves = new BooleanSetting(this, "Человечные движения", true);
    public final BooleanSetting notifyChat = new BooleanSetting(this, "Уведомления в чат", true);
    public final BooleanSetting disableJumping = new BooleanSetting(this, "Запретить прыжки", true);

    public final StringSetting homeAnarchy = new StringSetting(this, "Домашняя анархия", "603");

    public final SliderSetting expBottlePrice = new SliderSetting(this, "Макс. цена за стак опыта", 50000.0f, 10000.0f, 1000000.0f, 10000.0f);
    public final SliderSetting expBottlesToBuy = new SliderSetting(this, "Количество стаков опыта", 3.0f, 1.0f, 10.0f, 1.0f);

    private static final double MINE_MIN_X = -85.0;
    private static final double MINE_MAX_X = -65.0;
    private static final double MINE_MIN_Y = 72.0;
    private static final double MINE_MAX_Y = 82.0;
    private static final double MINE_MIN_Z = -4.0;
    private static final double MINE_MAX_Z = 15.0;

    private static final double TP_POINT_X = -58.0;
    private static final double TP_POINT_Y = 82.0;
    private static final double TP_POINT_Z = -2.0;
    private static final double TP_RADIUS = 5.0;

    private static final double START_POINT_X = -65.0;
    private static final double START_POINT_Y = 82.0;
    private static final double START_POINT_Z = 0.0;

    private static final Vec3d[] WAIT_COORDINATES = {
            new Vec3d(-70, 72, -1),
            new Vec3d(-73, 72, 7),
            new Vec3d(-72, 72, 14),
            new Vec3d(-84, 72, 13),
            new Vec3d(-82, 72, 1)
    };

    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d+):(\\d+)(?::(\\d+))?");
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(?:сек|sec|s)?");
    private static final Pattern PRICE_PATTERN = Pattern.compile("(\\d[\\d\\s,.]*)");

    private enum State {
        CHECK_LOCATION,
        WAIT_TELEPORT_MINE,
        SCAN_HOLOGRAM,
        MOVE_TO_START_POINT,
        MOVE_TO_WAIT_POINT,
        WAITING_RESET,
        MINING,
        GO_HOME_ANARCHY,
        WAIT_HOME_TP,
        GO_HOME,
        WAIT_HOME_ARRIVAL,
        DROP_ITEMS,
        OPEN_AUCTION,
        SEARCH_EXP,
        BUY_EXP,
        REPAIR_PICKAXE,
        HOP_ANARCHY,
        WAIT_TELEPORT_AN
    }

    private State state = State.CHECK_LOCATION;

    private final List<Integer> anarchyPool = new ArrayList<>();
    private int currentPoolIndex = 0;

    private final StopGPT stateTimer = new StopGPT();
    private final StopGPT sideStepTimer = new StopGPT();
    private final StopGPT sideStepDurationTimer = new StopGPT();
    private final StopGPT pickaxeSelectTimer = new StopGPT();
    private final StopGPT pickaxeDurabilityTimer = new StopGPT();
    private final StopGPT hologramScanTimer = new StopGPT();
    private final StopGPT actionCooldownTimer = new StopGPT();

    private boolean isSideStepping = false;
    private int sideStepDirection = 0;
    private BlockPos currentTargetBlock = null;
    private int breakAttempts = 0;
    private int lastAnarchyId = -1;
    private Vec3d targetWaitPoint = null;
    private int expBottlesBought = 0;
    private boolean pickaxeNeedsRepair = false;
    private int auctionSearchAttempts = 0;
    private boolean justTeleportedToMine = false;
    private long lastMiningAction = 0;
    private long nextMiningPause = 0;

    private float clientYaw = 0;
    private float clientPitch = 0;
    private boolean freeLookEnabled = false;

    private int pickaxeSlot = -1;
    private int diamondStackSlot = -1;
    private int expBottleSlot = -1;

    public AutoMine() {
        initAnarchyList();
    }

    private void initAnarchyList() {
        anarchyPool.clear();

        for (int i = 101; i <= 110; i++) anarchyPool.add(i);
        for (int i = 201; i <= 210; i++) anarchyPool.add(i);
        for (int i = 301; i <= 306; i++) anarchyPool.add(i);
        for (int i = 401; i <= 402; i++) anarchyPool.add(i);
        for (int i = 501; i <= 503; i++) anarchyPool.add(i);
        for (int i = 601; i <= 603; i++) anarchyPool.add(i);

        Collections.shuffle(anarchyPool);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        state = State.CHECK_LOCATION;
        stateTimer.reset();
        sideStepTimer.reset();
        pickaxeSelectTimer.reset();
        pickaxeDurabilityTimer.reset();
        hologramScanTimer.reset();
        actionCooldownTimer.reset();
        isSideStepping = false;
        currentTargetBlock = null;
        breakAttempts = 0;
        expBottlesBought = 0;
        pickaxeNeedsRepair = false;
        auctionSearchAttempts = 0;
        targetWaitPoint = null;

        if (mc.player != null) {
            clientYaw = mc.player.getYaw();
            clientPitch = mc.player.getPitch();
            freeLookEnabled = true;
            selectBestPickaxe();
        }

        if (BlockEsp.getInstance() != null) {
            BlockEsp.getInstance().addBlock(Blocks.DIAMOND_ORE);
            BlockEsp.getInstance().addBlock(Blocks.DEEPSLATE_DIAMOND_ORE);
        }

        if (disableJumping.getValue()) {
            sendChatMessage("#set allowJumpAt256 false");
            sendChatMessage("#set allowParkour false");
            sendChatMessage("#set allowParkourPlace false");
            sendChatMessage("#set allowParkourAscend false");
        }

        Collections.shuffle(anarchyPool);
        currentPoolIndex = 0;
    }

    @Override
    public void onDisable() {
        stopBaritone();
        resetMoveKeys();
        disableJumpKey();

        freeLookEnabled = false;

        RotationProcess.currentTask = RotationProcess.RotationTask.IDLE;
        currentTargetBlock = null;
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        if (freeLookEnabled && (state == State.MINING || state == State.MOVE_TO_START_POINT)) {
            mc.player.setYaw(clientYaw);
            mc.player.setPitch(clientPitch);
        } else {

            freeLookEnabled = false;
        }

        if (disableJumping.getValue()) {
            disableJumpKey();
        }

        if (pickaxeSelectTimer.hasTimePassed(500)) {
            selectBestPickaxe();
            pickaxeSelectTimer.reset();
        }

        handleHumanizedMovement();

        switch (state) {
            case CHECK_LOCATION -> handleCheckLocation();
            case WAIT_TELEPORT_MINE -> handleWaitTeleportMine();
            case SCAN_HOLOGRAM -> handleScanHologram();
            case MOVE_TO_START_POINT -> handleMoveToStartPoint();
            case MOVE_TO_WAIT_POINT -> handleMoveToWaitPoint();
            case WAITING_RESET -> handleWaitingReset();
            case MINING -> handleMining();
            case GO_HOME_ANARCHY -> handleGoHomeAnarchy();
            case WAIT_HOME_TP -> handleWaitHomeTP();
            case GO_HOME -> handleGoHome();
            case WAIT_HOME_ARRIVAL -> handleWaitHomeArrival();
            case DROP_ITEMS -> handleDropItems();
            case OPEN_AUCTION -> handleOpenAuction();
            case SEARCH_EXP -> handleSearchExp();
            case BUY_EXP -> handleBuyExp();
            case REPAIR_PICKAXE -> handleRepairPickaxe();
            case HOP_ANARCHY -> handleHopAnarchy();
            case WAIT_TELEPORT_AN -> handleWaitTeleportAN();
        }
    }

    private void selectBestPickaxe() {
        if (mc.player == null) return;

        int bestSlot = -1;
        int highestPriority = -1;

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty()) {
                int priority = getPickaxePriority(stack);
                if (priority > highestPriority) {
                    highestPriority = priority;
                    bestSlot = slot;
                }
            }
        }

        if (bestSlot != -1 && mc.player.getInventory().getSelectedSlot() != bestSlot) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
        }
    }

    private int getPickaxePriority(ItemStack stack) {
        if (stack.isOf(Items.NETHERITE_PICKAXE)) return 6;
        if (stack.isOf(Items.DIAMOND_PICKAXE)) return 5;
        if (stack.isOf(Items.IRON_PICKAXE)) return 4;
        if (stack.isOf(Items.GOLDEN_PICKAXE)) return 3;
        if (stack.isOf(Items.STONE_PICKAXE)) return 2;
        if (stack.isOf(Items.WOODEN_PICKAXE)) return 1;
        String name = stack.getItem().toString().toLowerCase();
        if (name.contains("pickaxe") || name.contains("кирка")) return 1;
        return 0;
    }

    private boolean isPlayerInMineArea() {
        if (mc.player == null) return false;
        double x = mc.player.getX();
        double y = mc.player.getY();
        double z = mc.player.getZ();

        double distToTP = Math.sqrt(
                Math.pow(x - TP_POINT_X, 2) +
                        Math.pow(y - TP_POINT_Y, 2) +
                        Math.pow(z - TP_POINT_Z, 2)
        );

        if (distToTP <= TP_RADIUS) {
            if (notifyChat.getValue()) {

            }
            return true;
        }

        return x >= MINE_MIN_X && x <= MINE_MAX_X
                && y >= MINE_MIN_Y && y <= MINE_MAX_Y
                && z >= MINE_MIN_Z && z <= MINE_MAX_Z;
    }

    private boolean isBlockInMineArea(BlockPos pos) {
        if (pos == null) return false;

        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();

        return x >= MINE_MIN_X && x <= MINE_MAX_X
                && y >= MINE_MIN_Y && y <= MINE_MAX_Y
                && z >= MINE_MIN_Z && z <= MINE_MAX_Z;
    }

    private void handleCheckLocation() {
        if (isPlayerInMineArea()) {
            if (notifyChat.getValue()) {

            }

            List<BlockPos> ores = scanReachableDiamonds();

            if (notifyChat.getValue()) {

                if (!ores.isEmpty()) {
                    BlockPos first = ores.get(0);

                }
            }

            if (!ores.isEmpty()) {

                if (notifyChat.getValue()) {

                }
                startBaritoneMine();
                justTeleportedToMine = false;
                state = State.MINING;
                stateTimer.reset();
                return;
            }

            if (notifyChat.getValue()) {

            }
            state = State.SCAN_HOLOGRAM;
            stateTimer.reset();
        } else {
            if (notifyChat.getValue()) {

            }
            sendCommand("warp mine");
            justTeleportedToMine = true;
            state = State.WAIT_TELEPORT_MINE;
            stateTimer.reset();
        }
    }

    private void handleWaitTeleportMine() {

        boolean bossBarGone = true;

        if (mc.player != null && mc.world != null) {

            var bossBarHud = mc.inGameHud.getBossBarHud();
            if (bossBarHud != null) {
                try {

                    var bossBarsField = bossBarHud.getClass().getDeclaredField("bossBars");
                    bossBarsField.setAccessible(true);
                    var bossBars = (java.util.Map<?, ?>) bossBarsField.get(bossBarHud);
                    bossBarGone = bossBars.isEmpty();
                } catch (Exception e) {

                    bossBarGone = stateTimer.hasTimePassed(2000);
                }
            }
        }

        if (!stateTimer.hasTimePassed(1000)) {
            return;
        }

        if (bossBarGone) {
            if (isPlayerInMineArea()) {
                if (notifyChat.getValue()) {

                }
                state = State.SCAN_HOLOGRAM;
                stateTimer.reset();
            } else {

                if (stateTimer.hasTimePassed(5000)) {
                    sendCommand("warp mine");
                    justTeleportedToMine = true;
                    stateTimer.reset();
                }
            }
        }

        if (stateTimer.hasTimePassed(10000)) {
            if (notifyChat.getValue()) {

            }
            if (isPlayerInMineArea()) {
                state = State.SCAN_HOLOGRAM;
            } else {
                sendCommand("warp mine");
                justTeleportedToMine = true;
            }
            stateTimer.reset();
        }
    }

    private void handleScanHologram() {

        List<BlockPos> ores = scanReachableDiamonds();

        if (notifyChat.getValue() && stateTimer.hasTimePassed(5000)) {
            double x = mc.player.getX();
            double y = mc.player.getY();
            double z = mc.player.getZ();

            stateTimer.reset();
        }

        if (!ores.isEmpty()) {

            boolean nearTpPoint = false;
            if (mc.player != null) {
                double dx = mc.player.getX() - TP_POINT_X;
                double dy = mc.player.getY() - TP_POINT_Y;
                double dz = mc.player.getZ() - TP_POINT_Z;
                double distSq = dx * dx + dy * dy + dz * dz;
                nearTpPoint = distSq <= (TP_RADIUS * TP_RADIUS);
            }

            if (justTeleportedToMine && nearTpPoint) {
                if (notifyChat.getValue()) {

                }
                state = State.MOVE_TO_START_POINT;
                stateTimer.reset();
                return;
            } else {

                if (notifyChat.getValue()) {

                }
                startBaritoneMine();
                justTeleportedToMine = false;
                state = State.MINING;
                stateTimer.reset();
                return;
            }
        }

        HologramInfo holo = findMineHologram();

        if (holo != null) {
            long secondsLeft = holo.secondsLeft;

            if (notifyChat.getValue()) {
                String typeStr = holo.mineType.isEmpty() ? "Неизвестно" : holo.mineType;
                String timeStr = formatTime(secondsLeft);

            }

            if (secondsLeft >= 1 && secondsLeft <= 30) {
                if (notifyChat.getValue()) {

                }

                targetWaitPoint = WAIT_COORDINATES[new Random().nextInt(WAIT_COORDINATES.length)];
                state = State.MOVE_TO_WAIT_POINT;
                stateTimer.reset();
                return;
            }

            if (secondsLeft > 30) {
                if (notifyChat.getValue()) {

                }
                state = State.HOP_ANARCHY;
                stateTimer.reset();
                return;
            }
        }

        if (notifyChat.getValue()) {

        }
        state = State.HOP_ANARCHY;
        stateTimer.reset();
    }

    private String formatTime(long seconds) {
        if (seconds < 0) return "?";

        long minutes = seconds / 60;
        long secs = seconds % 60;

        return String.format("%d:%02d", minutes, secs);
    }

    private void handleMoveToStartPoint() {
        if (mc.player == null) return;

        Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        Vec3d startPoint = new Vec3d(START_POINT_X, START_POINT_Y, START_POINT_Z);

        double distanceSq = playerPos.squaredDistanceTo(startPoint);
        double distance = Math.sqrt(distanceSq);

        if (distance < 2.0) {
            if (notifyChat.getValue()) {

            }
            stopBaritone();
            resetMoveKeys();
            startBaritoneMine();
            justTeleportedToMine = false;
            state = State.MINING;
            stateTimer.reset();
            return;
        }

        if (stateTimer.hasTimePassed(3000)) {
            if (notifyChat.getValue()) {

            }

            BlockPos startPos = new BlockPos((int)START_POINT_X, (int)START_POINT_Y, (int)START_POINT_Z);
            navigateBaritone(startPos);

            stateTimer.reset();
        }
    }

    private void handleMoveToWaitPoint() {
        if (targetWaitPoint == null) {

            targetWaitPoint = WAIT_COORDINATES[new Random().nextInt(WAIT_COORDINATES.length)];
            if (notifyChat.getValue()) {
            }
        }

        double distanceSq = mc.player.squaredDistanceTo(targetWaitPoint);

        if (distanceSq < 9.0) {

            stopBaritone();
            if (notifyChat.getValue()) {

            }
            state = State.WAITING_RESET;
            stateTimer.reset();
            hologramScanTimer.reset();
        } else {

            if (!stateTimer.hasTimePassed(1000)) return;

            int x = (int)targetWaitPoint.x;
            int y = (int)targetWaitPoint.y;
            int z = (int)targetWaitPoint.z;

            sendChatMessage("#goto " + x + " " + y + " " + z);

            if (notifyChat.getValue() && stateTimer.hasTimePassed(5000)) {
                double distance = Math.sqrt(distanceSq);

            }

            stateTimer.reset();
        }
    }

    private void handleWaitingReset() {

        List<BlockPos> ores = scanReachableDiamonds();
        if (!ores.isEmpty()) {
            if (notifyChat.getValue()) {

            }
            stopBaritone();
            startBaritoneMine();
            justTeleportedToMine = false;
            state = State.MINING;
            stateTimer.reset();
            targetWaitPoint = null;
            return;
        }

        if (hologramScanTimer.hasTimePassed(3000)) {
            hologramScanTimer.reset();
            HologramInfo holo = findMineHologram();

            if (holo != null) {
                if (notifyChat.getValue() && holo.secondsLeft >= 0) {

                }

                if (holo.secondsLeft > 40) {
                    if (notifyChat.getValue()) {

                    }
                    stopBaritone();
                    state = State.HOP_ANARCHY;
                    stateTimer.reset();
                    targetWaitPoint = null;
                    return;
                }

                if (holo.secondsLeft < 10 && holo.secondsLeft > 0) {
                    if (notifyChat.getValue()) {

                    }
                }
            }
        }

        if (stateTimer.hasTimePassed((long)(maxWaitTime.getValue() * 1000) + 15000)) {
            if (notifyChat.getValue()) {

            }
            stopBaritone();
            state = State.HOP_ANARCHY;
            stateTimer.reset();
            targetWaitPoint = null;
        }
    }

    private void handleMining() {

        if (pickaxeNeedsRepair) {
            if (notifyChat.getValue()) {

            }
            stopBaritone();
            resetMoveKeys();
            disableJumpKey();
            mc.options.attackKey.setPressed(false);
            state = State.GO_HOME_ANARCHY;
            stateTimer.reset();
            return;
        }

        if (pickaxeDurabilityTimer.hasTimePassed(2000)) {
            checkPickaxeDurability();
            pickaxeDurabilityTimer.reset();

            if (pickaxeNeedsRepair) {
                if (notifyChat.getValue()) {

                }
                stopBaritone();
                resetMoveKeys();
                disableJumpKey();
                mc.options.attackKey.setPressed(false);
                state = State.GO_HOME_ANARCHY;
                stateTimer.reset();
                return;
            }
        }

        List<BlockPos> ores = scanReachableDiamonds();

        if (ores.isEmpty()) {

            if (notifyChat.getValue()) {

            }
            stopBaritone();
            resetMoveKeys();
            disableJumpKey();
            mc.options.attackKey.setPressed(false);
            state = State.SCAN_HOLOGRAM;
            stateTimer.reset();
            return;
        }

        disableJumpKey();

        BlockPos target = ores.get(0);
        currentTargetBlock = target;

        double distSq = mc.player.squaredDistanceTo(Vec3d.ofCenter(target));
        double reach = reachRange.getValue();

        if (distSq <= 36.0) {

            mineBlockStationary(target);
        } else {

            walkToBlock(target);
        }
    }

    private void digDown(BlockPos target) {
        if (mc.player == null || mc.world == null) return;

        resetMoveKeys();
        disableJumpKey();

        double dx = target.getX() - mc.player.getX();
        double dz = target.getZ() - mc.player.getZ();
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        if (horizontalDist > 1.5) {

            walkToBlock(new BlockPos(target.getX(), mc.player.getBlockY(), target.getZ()));
            return;
        }

        BlockPos underFeet = mc.player.getBlockPos().down();
        BlockState underState = mc.world.getBlockState(underFeet);

        if (!underState.isAir()) {

            if (notifyChat.getValue() && stateTimer.hasTimePassed(3000)) {

                stateTimer.reset();
            }
            mineBlockStationary(underFeet);
        } else {

            BlockPos deeper = underFeet.down();
            BlockState deeperState = mc.world.getBlockState(deeper);

            if (!deeperState.isAir()) {
                mineBlockStationary(deeper);
            }
        }
    }

    private void handleGoHomeAnarchy() {
        stopBaritone();
        resetMoveKeys();
        mc.options.attackKey.setPressed(false);

        String homeAn = homeAnarchy.getValue().trim();
        if (homeAn.isEmpty()) {
            homeAn = "603";
        }

        if (notifyChat.getValue()) {

        }

        sendCommand("an" + homeAn);
        state = State.WAIT_HOME_TP;
        stateTimer.reset();
    }

    private void handleWaitHomeTP() {
        if (stateTimer.hasTimePassed(3000)) {
            state = State.GO_HOME;
            stateTimer.reset();
        }
    }

    private void handleGoHome() {
        if (notifyChat.getValue()) {

        }
        sendCommand("home home");
        state = State.WAIT_HOME_ARRIVAL;
        stateTimer.reset();
    }

    private void handleWaitHomeArrival() {
        if (stateTimer.hasTimePassed(8000)) {
            if (notifyChat.getValue()) {

            }
            state = State.DROP_ITEMS;
            stateTimer.reset();
        }
    }

    private void handleDropItems() {
        if (mc.player == null) return;

        pickaxeSlot = findPickaxeSlot();
        diamondStackSlot = findDiamondStackSlot();

        if (notifyChat.getValue()) {

        }

        for (int slot = 0; slot < 36; slot++) {
            if (slot == pickaxeSlot) continue;
            if (slot == diamondStackSlot) continue;

            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty()) {

                mc.player.dropItem(stack, true);
                mc.player.getInventory().setStack(slot, ItemStack.EMPTY);
            }
        }

        if (notifyChat.getValue()) {

        }

        if (diamondStackSlot != -1) {
            distributeDiamonds();
        }

        if (notifyChat.getValue()) {

        }

        state = State.OPEN_AUCTION;
        stateTimer.reset();
        expBottlesBought = 0;
        auctionSearchAttempts = 0;
    }

    private void distributeDiamonds() {
        if (mc.player == null || diamondStackSlot == -1) return;

        ItemStack diamondStack = mc.player.getInventory().getStack(diamondStackSlot);
        if (diamondStack.isEmpty() || !diamondStack.isOf(Items.DIAMOND)) return;

        int totalDiamonds = diamondStack.getCount();
        int distributed = 0;

        for (int slot = 0; slot < 36 && distributed < totalDiamonds; slot++) {
            if (slot == pickaxeSlot) continue;
            if (slot == diamondStackSlot && distributed == 0) continue;

            ItemStack currentStack = mc.player.getInventory().getStack(slot);
            if (currentStack.isEmpty()) {

                ItemStack singleDiamond = new ItemStack(Items.DIAMOND, 1);
                mc.player.getInventory().setStack(slot, singleDiamond);
                distributed++;
            }
        }

        int remaining = totalDiamonds - distributed;
        if (remaining > 0) {
            mc.player.getInventory().setStack(diamondStackSlot, new ItemStack(Items.DIAMOND, remaining));
        } else {
            mc.player.getInventory().setStack(diamondStackSlot, ItemStack.EMPTY);
        }

        if (notifyChat.getValue()) {

        }
    }

    private void handleOpenAuction() {
        if (stateTimer.hasTimePassed(1000)) {
            sendCommand("ah search Пузырек опыта");
            if (notifyChat.getValue()) {

            }
            state = State.SEARCH_EXP;
            stateTimer.reset();
        }
    }

    private void handleSearchExp() {
        if (stateTimer.hasTimePassed(2000)) {

            if (mc.player != null && mc.player.currentScreenHandler != null) {
                ScreenHandler handler = mc.player.currentScreenHandler;

                if (handler instanceof GenericContainerScreenHandler) {

                    parseAuctionItems(handler);
                } else {

                    auctionSearchAttempts++;
                    if (auctionSearchAttempts < 3) {
                        sendCommand("ah search Пузырек опыта");
                        stateTimer.reset();
                    } else {

                        if (notifyChat.getValue()) {

                        }
                        state = State.REPAIR_PICKAXE;
                        stateTimer.reset();
                    }
                }
            } else {
                state = State.OPEN_AUCTION;
                stateTimer.reset();
            }
        }
    }

    private void handleBuyExp() {
        if (expBottlesBought >= expBottlesToBuy.getValue().intValue()) {
            if (notifyChat.getValue()) {

            }
            if (mc.player != null) {
                mc.player.closeHandledScreen();
            }
            state = State.REPAIR_PICKAXE;
            stateTimer.reset();
            return;
        }

        if (stateTimer.hasTimePassed(1000)) {
            state = State.SEARCH_EXP;
            stateTimer.reset();
        }
    }

    private void handleRepairPickaxe() {
        if (mc.player == null) return;

        if (pickaxeSlot == -1) {
            pickaxeSlot = findPickaxeSlot();
        }

        expBottleSlot = findExpBottleSlot();

        if (expBottleSlot == -1) {

            if (notifyChat.getValue()) {

            }
            pickaxeNeedsRepair = false;
            state = State.CHECK_LOCATION;
            stateTimer.reset();
            return;
        }

        if (pickaxeSlot != -1) {
            ItemStack pickaxe = mc.player.getInventory().getStack(pickaxeSlot);
            ItemStack expBottle = mc.player.getInventory().getStack(expBottleSlot);

            if (!expBottle.isEmpty() && expBottle.isOf(Items.EXPERIENCE_BOTTLE)) {

                mc.player.getInventory().setStack(40, expBottle.copy());

                if (notifyChat.getValue()) {

                }

                int bottlesToUse = Math.min(expBottle.getCount(), 64);

                for (int i = 0; i < bottlesToUse; i++) {

                    mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);

                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        break;
                    }
                }

                if (notifyChat.getValue()) {

                }
            }
        }

        pickaxeNeedsRepair = false;

        if (notifyChat.getValue()) {

        }
        sendCommand("warp mine");
        justTeleportedToMine = true;
        state = State.WAIT_TELEPORT_MINE;
        stateTimer.reset();
    }

    private void walkToBlock(BlockPos target) {
        if (mc.player == null || mc.options == null) return;

        disableJumpKey();

        Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        Vec3d targetPos = Vec3d.ofCenter(target);

        double dx = targetPos.x - playerPos.x;
        double dz = targetPos.z - playerPos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        if (horizontalDist < 1.5) {
            resetMoveKeys();
            return;
        }

        if (horizontalDist > 15.0) {
            if (notifyChat.getValue()) {

            }

        }

        Vec3d lookDir = Vec3d.fromPolar(0, mc.player.getYaw()).normalize();
        BlockPos frontPos = mc.player.getBlockPos().offset(Direction.getFacing(lookDir.x, 0, lookDir.z));
        BlockPos frontPosUp = frontPos.up();

        BlockState frontBlock = mc.world.getBlockState(frontPos);
        BlockState frontBlockUp = mc.world.getBlockState(frontPosUp);

        if (!frontBlockUp.isAir() && !frontBlockUp.isTransparent()) {
            mineBlockStationary(frontPosUp);

            return;
        }

        if (!frontBlock.isAir() && !frontBlock.isTransparent()) {
            mineBlockStationary(frontPos);

            return;
        }

        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));

        while (targetYaw > 180) targetYaw -= 360;
        while (targetYaw < -180) targetYaw += 360;

        setServerRotation(targetYaw, mc.player.getPitch());

        double yDiff = targetPos.y - playerPos.y;

        if (yDiff > 0.5) {

            resetMoveKeys();
            return;
        }

        if (yDiff < -4.0) {

            resetMoveKeys();
            return;
        }

        mc.options.forwardKey.setPressed(true);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
    }

    private void mineBlockStationary(BlockPos pos) {

        if (pickaxeNeedsRepair) {
            if (mc.options != null) {
                mc.options.forwardKey.setPressed(false);
                mc.options.backKey.setPressed(false);
                mc.options.leftKey.setPressed(false);
                mc.options.rightKey.setPressed(false);
                mc.options.jumpKey.setPressed(false);
                mc.options.attackKey.setPressed(false);
            }
            return;
        }

        long currentTime = System.currentTimeMillis();
        if (currentTime < nextMiningPause) {

            if (mc.options != null) {
                mc.options.attackKey.setPressed(false);
            }
            return;
        }

        if (nextMiningPause == 0 || currentTime - lastMiningAction > 5000) {
            long pauseInterval = 3000 + (long)(Math.random() * 5000);
            long pauseDuration = 100 + (long)(Math.random() * 200);
            nextMiningPause = currentTime + pauseInterval + pauseDuration;
        }

        lastMiningAction = currentTime;

        if (mc.options != null) {
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
            mc.options.jumpKey.setPressed(false);

            mc.options.attackKey.setPressed(true);
        }

        Vec3d blockCenter = Vec3d.ofCenter(pos);

        blockCenter = blockCenter.add(
                (Math.random() - 0.5) * 0.4,
                (Math.random() - 0.5) * 0.4,
                (Math.random() - 0.5) * 0.4
        );

        Rotation targetRotation = calculateRotation(blockCenter);

        setServerRotation(targetRotation.getYaw(), targetRotation.getPitch());

        BlockHitResult hitResult = raycastTarget(pos);
        Direction side = Direction.UP;

        if (hitResult != null && hitResult.getBlockPos().equals(pos)) {
            side = hitResult.getSide();
        }

        if (mc.interactionManager != null && mc.player != null) {
            mc.interactionManager.updateBlockBreakingProgress(pos, side);
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        if (mc.player != null && disableJumping.getValue()) {
            Vec3d vel = mc.player.getVelocity();
            if (vel.y > 0) {
                mc.player.setVelocity(vel.x, 0, vel.z);
            }
        }
    }

    private void setServerRotation(float yaw, float pitch) {
        if (mc.player == null) return;

        clientYaw = mc.player.getYaw();
        clientPitch = mc.player.getPitch();
        freeLookEnabled = true;

        float currentYaw = mc.player.getYaw();
        float currentPitch = mc.player.getPitch();

        float deltaYaw = wrapDegrees(yaw - currentYaw);
        float deltaPitch = pitch - currentPitch;

        float maxRotationSpeed = 15.0f + (float)(Math.random() * 10.0f);
        deltaYaw = Math.max(-maxRotationSpeed, Math.min(maxRotationSpeed, deltaYaw));
        deltaPitch = Math.max(-maxRotationSpeed, Math.min(maxRotationSpeed, deltaPitch));

        float yawNoise = (float)(Math.random() - 0.5) * 1.0f;
        float pitchNoise = (float)(Math.random() - 0.5) * 1.0f;

        float newYaw = currentYaw + deltaYaw + yawNoise;
        float newPitch = currentPitch + deltaPitch + pitchNoise;

        newPitch = Math.max(-90, Math.min(90, newPitch));

        mc.player.setYaw(newYaw);
        mc.player.setPitch(newPitch);

    }

    private float wrapDegrees(float degrees) {
        while (degrees > 180) degrees -= 360;
        while (degrees < -180) degrees += 360;
        return degrees;
    }

    private BlockPos findObstructionToBlock(BlockPos target) {
        if (mc.player == null || mc.world == null) return null;

        Vec3d eyePos = mc.player.getEyePos();
        Vec3d targetPos = Vec3d.ofCenter(target);

        Vec3d direction = targetPos.subtract(eyePos).normalize();
        double distance = eyePos.distanceTo(targetPos);

        for (double d = 0.5; d < distance; d += 0.5) {
            Vec3d checkPos = eyePos.add(direction.multiply(d));
            BlockPos blockPos = BlockPos.ofFloored(checkPos);

            if (blockPos.equals(mc.player.getBlockPos()) ||
                    blockPos.equals(mc.player.getBlockPos().up()) ||
                    blockPos.equals(target)) {
                continue;
            }

            BlockState state = mc.world.getBlockState(blockPos);

            if (!state.isAir() && !state.isTransparent()) {
                return blockPos;
            }
        }

        return null;
    }

    private void mineBlock(BlockPos pos) {
        Vec3d blockCenter = Vec3d.ofCenter(pos);
        Rotation targetRotation = calculateRotation(blockCenter);

        disableJumpKey();

        smoothRotate(targetRotation);

        BlockHitResult hitResult = raycastTarget(pos);
        Direction side = (hitResult != null) ? hitResult.getSide() : Direction.UP;

        if (mc.interactionManager != null) {
            mc.interactionManager.updateBlockBreakingProgress(pos, side);
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        if (mc.player.isOnGround() && disableJumping.getValue()) {
            mc.player.setVelocity(mc.player.getVelocity().x, 0, mc.player.getVelocity().z);
        }
    }

    private void smoothRotate(Rotation target) {
        if (mc.player == null) return;

        float currentYaw = mc.player.getYaw();
        float currentPitch = mc.player.getPitch();

        float yawDelta = MathHelper.wrapDegrees(target.getYaw() - currentYaw);
        float pitchDelta = target.getPitch() - currentPitch;

        float maxSpeed = 30.0f;
        float clampedYaw = MathHelper.clamp(yawDelta, -maxSpeed, maxSpeed);
        float clampedPitch = MathHelper.clamp(pitchDelta, -maxSpeed, maxSpeed);

        mc.player.setYaw(currentYaw + GCD.getSensitivity(clampedYaw));
        mc.player.setPitch(MathHelper.clamp(currentPitch + GCD.getSensitivity(clampedPitch), -90f, 90f));
    }

    private Rotation calculateRotation(Vec3d target) {
        if (mc.player == null) return new Rotation(0, 0);
        Vec3d eyes = mc.player.getEyePos();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, dist));
        return new Rotation(yaw, pitch);
    }

    private BlockHitResult raycastTarget(BlockPos pos) {
        if (mc.player == null || mc.world == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d target = Vec3d.ofCenter(pos);
        return mc.world.raycast(new RaycastContext(
                eyes, target,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                mc.player
        ));
    }

    private List<BlockPos> scanReachableDiamonds() {
        Set<BlockPos> set = new HashSet<>();
        if (mc.player == null || mc.world == null) return new ArrayList<>();

        BlockPos groundPos = mc.player.getBlockPos();
        int groundY = groundPos.getY();

        double playerX = mc.player.getX();
        double playerZ = mc.player.getZ();

        double searchRadius = 20.0;

        int minX = Math.max((int)Math.floor(MINE_MIN_X), (int)Math.floor(playerX - searchRadius));
        int maxX = Math.min((int)Math.ceil(MINE_MAX_X), (int)Math.ceil(playerX + searchRadius));
        int minZ = Math.max((int)Math.floor(MINE_MIN_Z), (int)Math.floor(playerZ - searchRadius));
        int maxZ = Math.min((int)Math.ceil(MINE_MAX_Z), (int)Math.ceil(playerZ + searchRadius));

        int minY = groundY - 15;
        int maxY = groundY + 5;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockPos p = new BlockPos(x, y, z);

                    double distSq = mc.player.squaredDistanceTo(Vec3d.ofCenter(p));
                    if (distSq > searchRadius * searchRadius) continue;

                    BlockState state = mc.world.getBlockState(p);
                    if (isDiamond(state.getBlock())) {
                        set.add(p);
                    }
                }
            }
        }

        if (BlockEsp.getInstance() != null) {
            List<BlockPos> espBlocks = BlockEsp.getInstance().getFoundBlocks();
            for (BlockPos p : espBlocks) {

                double distSq = mc.player.squaredDistanceTo(Vec3d.ofCenter(p));
                if (distSq > searchRadius * searchRadius) continue;

                if (p.getY() < minY || p.getY() > maxY) continue;

                if (p.getX() >= minX && p.getX() <= maxX &&
                        p.getZ() >= minZ && p.getZ() <= maxZ) {

                    BlockState state = mc.world.getBlockState(p);
                    if (isDiamond(state.getBlock())) {
                        set.add(p);
                    }
                }
            }
        }

        List<BlockPos> found = new ArrayList<>(set);

        found.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(Vec3d.ofCenter(p))));

        return found;
    }

    private boolean isDiamond(Block block) {
        return block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE;
    }

    private void handleHopAnarchy() {
        stopBaritone();
        resetMoveKeys();

        if (anarchyPool.isEmpty()) {
            initAnarchyList();
        }

        if (currentPoolIndex >= anarchyPool.size()) {
            Collections.shuffle(anarchyPool);
            currentPoolIndex = 0;
        }

        int nextAnarchy = anarchyPool.get(currentPoolIndex++);
        lastAnarchyId = nextAnarchy;

        if (notifyChat.getValue()) {

        }

        sendCommand("an" + nextAnarchy);
        state = State.WAIT_TELEPORT_AN;
        stateTimer.reset();
    }

    private void handleWaitTeleportAN() {
        if (stateTimer.hasTimePassed(3000)) {
            state = State.CHECK_LOCATION;
            stateTimer.reset();
        }
    }

    private void handleHumanizedMovement() {
        if (!humanMoves.getValue()) return;

        if (state == State.MINING) {
            if (!isSideStepping) {

                if (sideStepTimer.hasTimePassed(3000 + (long) (Math.random() * 3000))) {
                    isSideStepping = true;
                    sideStepDirection = Math.random() > 0.5 ? 1 : -1;
                    sideStepDurationTimer.reset();

                    if (sideStepDirection == 1) {
                        mc.options.rightKey.setPressed(true);
                    } else {
                        mc.options.leftKey.setPressed(true);
                    }
                }
            } else {

                if (sideStepDurationTimer.hasTimePassed(200 + (long) (Math.random() * 200))) {
                    isSideStepping = false;
                    sideStepTimer.reset();
                    resetMoveKeys();
                }
            }
        } else {
            if (isSideStepping) {
                isSideStepping = false;
                resetMoveKeys();
            }
        }
    }

    private void resetMoveKeys() {
        if (mc.options != null) {
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
        }
    }

    private void disableJumpKey() {
        if (mc.options != null && disableJumping.getValue()) {
            mc.options.jumpKey.setPressed(false);
        }
    }

    private void startBaritoneMine() {

        stopBaritone();
    }

    private void navigateBaritone(BlockPos pos) {

        sendChatMessage("#goto " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    private void stopBaritone() {
        sendChatMessage("#stop");
        sendChatMessage("#cancel");
    }

    private void sendCommand(String cmd) {
        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
        }
    }

    private void sendChatMessage(String msg) {
        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatMessage(msg);
        }
    }

    private static class HologramInfo {
        String mineType = "";
        long secondsLeft = -1;

        boolean isMythicOrLegendary() {
            String lower = mineType.toLowerCase();
            return lower.contains("мифическ") || lower.contains("легендарн")
                    || lower.contains("mythic") || lower.contains("legendary");
        }
    }

    private HologramInfo findMineHologram() {
        if (mc.world == null || mc.player == null) return null;

        Box searchBox = mc.player.getBoundingBox().expand(35.0);
        List<Entity> entities = mc.world.getOtherEntities(mc.player, searchBox);

        HologramInfo info = new HologramInfo();
        boolean foundHolo = false;

        for (Entity entity : entities) {
            String rawName = null;
            if (entity instanceof ArmorStandEntity stand && stand.hasCustomName() && stand.getCustomName() != null) {
                rawName = stand.getCustomName().getString();
            } else if (entity instanceof DisplayEntity.TextDisplayEntity textDisplay && textDisplay.getDataTracker() != null) {
                if (textDisplay.getText() != null) {
                    rawName = textDisplay.getText().getString();
                }
            } else if (entity.hasCustomName() && entity.getCustomName() != null) {
                rawName = entity.getCustomName().getString();
            }

            if (rawName == null) continue;

            String clean = ColorUtil.removeFormatting(rawName).trim();
            if (clean.isEmpty()) continue;

            String lower = clean.toLowerCase();

            if (lower.contains("следующая") || lower.contains("следущая")) {
                info.mineType = clean.replace("Следующая:", "").replace("Следущая:", "").trim();
                foundHolo = true;
            } else if (lower.contains("мифическая") || lower.contains("мифическуя")) {
                info.mineType = "Мифическая";
                foundHolo = true;
            } else if (lower.contains("легендарная")) {
                info.mineType = "Легендарная";
                foundHolo = true;
            } else if (lower.contains("обычная")) {
                if (info.mineType.isEmpty()) {
                    info.mineType = "Обычная";
                }
                foundHolo = true;
            }

            long sec = parseTimeToSeconds(clean);
            if (sec >= 0) {

                if (info.secondsLeft < 0 || sec > info.secondsLeft) {
                    info.secondsLeft = sec;
                }
                foundHolo = true;
            }
        }

        return foundHolo ? info : null;
    }

    private long parseTimeToSeconds(String text) {

        Matcher timeMatcher = TIME_PATTERN.matcher(text);
        if (timeMatcher.find()) {
            try {
                if (timeMatcher.group(3) != null) {

                    int hours = Integer.parseInt(timeMatcher.group(1));
                    int minutes = Integer.parseInt(timeMatcher.group(2));
                    int seconds = Integer.parseInt(timeMatcher.group(3));

                    if (hours < 0 || hours > 24 || minutes < 0 || minutes > 59 || seconds < 0 || seconds > 59) {
                        return -1;
                    }

                    long total = hours * 3600L + minutes * 60L + seconds;

                    if (total > 86400) return -1;

                    return total;
                } else {

                    int minutes = Integer.parseInt(timeMatcher.group(1));
                    int seconds = Integer.parseInt(timeMatcher.group(2));

                    if (minutes < 0 || minutes > 600 || seconds < 0 || seconds > 59) {
                        return -1;
                    }

                    long total = minutes * 60L + seconds;

                    if (total > 36000) return -1;

                    return total;
                }
            } catch (NumberFormatException e) {

            }
        }

        Matcher secMatcher = SECONDS_PATTERN.matcher(text);
        if (secMatcher.find()) {
            try {
                long seconds = Long.parseLong(secMatcher.group(1));

                if (seconds < 0 || seconds > 36000) {
                    return -1;
                }

                return seconds;
            } catch (NumberFormatException ignored) {}
        }

        return -1;
    }

    private void checkPickaxeDurability() {
        if (mc.player == null) return;

        int slot = findPickaxeSlot();
        if (slot == -1) return;

        ItemStack pickaxe = mc.player.getInventory().getStack(slot);
        if (pickaxe.isEmpty() || !pickaxe.isDamageable()) return;

        int maxDamage = pickaxe.getMaxDamage();
        int currentDamage = pickaxe.getDamage();
        int remaining = maxDamage - currentDamage;

        if (remaining < 100 && !pickaxeNeedsRepair) {
            pickaxeNeedsRepair = true;
            if (notifyChat.getValue()) {

            }
        }
    }

    private int findPickaxeSlot() {
        if (mc.player == null) return -1;

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (getPickaxePriority(stack) > 0) {
                return slot;
            }
        }

        return -1;
    }

    private int findDiamondStackSlot() {
        if (mc.player == null) return -1;

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(Items.DIAMOND)) {
                return slot;
            }
        }

        return -1;
    }

    private int findExpBottleSlot() {
        if (mc.player == null) return -1;

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {
                return slot;
            }
        }

        return -1;
    }

    private void parseAuctionItems(ScreenHandler handler) {
        if (!(handler instanceof GenericContainerScreenHandler container)) return;

        float maxPrice = expBottlePrice.getValue();

        for (Slot slot : container.slots) {
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;

            if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {

                Text displayName = stack.getName();
                String name = displayName.getString();

                long price = parsePriceFromText(name);

                if (price > 0 && price <= maxPrice) {

                    if (mc.interactionManager != null) {
                        mc.interactionManager.clickSlot(
                                container.syncId,
                                slot.id,
                                0,
                                SlotActionType.PICKUP,
                                mc.player
                        );

                        expBottlesBought++;

                        if (notifyChat.getValue()) {

                        }

                        if (expBottlesBought >= expBottlesToBuy.getValue().intValue()) {
                            state = State.BUY_EXP;
                            stateTimer.reset();
                        }

                        return;
                    }
                }
            }
        }

        if (notifyChat.getValue()) {

        }

        if (mc.player != null) {
            mc.player.closeHandledScreen();
        }
        state = State.REPAIR_PICKAXE;
        stateTimer.reset();
    }

    private long parsePriceFromText(String text) {
        Matcher matcher = PRICE_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                String priceStr = matcher.group(1).replaceAll("[\\s,.]", "");
                return Long.parseLong(priceStr);
            } catch (NumberFormatException ignored) {}
        }
        return -1;
    }
}
