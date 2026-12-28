package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import daunleak.base.module.impl.render.BlockEsp;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.math.StopGPT;
import net.minecraft.world.level.block.*;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "Auto Warden",
        desc = "Автоматический безопасный фарм Вардена",
        category = Category.PLAYER
)
public class AutoWarden extends Module {

    private static AutoWarden instance;

    public final StringSetting homeName = new StringSetting(this, "Хом для сброса", "home");
    public final StringSetting warpName = new StringSetting(this, "Варп для фарма", "warden");
    public final StringSetting anarchyCommand = new StringSetting(this, "Команда анархии", "an103");
    public final BooleanSetting autoSwitchAnarchy = new BooleanSetting(this, "Автосмена анки", true);
    public final SliderSetting anarchySwitchTime = new SliderSetting(this, "Смена анки (мин)", 15.0f, 1.0f, 120.0f, 1.0f);
    public final SliderSetting chestsLimit = new SliderSetting(this, "Лимит сундуков", 5.0f, 1.0f, 20.0f, 1.0f);
    public final SliderSetting timerLimit = new SliderSetting(this, "Макс. таймер (сек)", 30.0f, 0.0f, 120.0f, 1.0f);
    public final SliderSetting stealDelay = new SliderSetting(this, "Задержка лута (мс)", 100.0f, 0.0f, 500.0f, 10.0f);
    public final SliderSetting depositDelay = new SliderSetting(this, "Задержка сброса (мс)", 100.0f, 0.0f, 500.0f, 10.0f);
    public final BooleanSetting avoidWardens = new BooleanSetting(this, "Обходить Варденов", true);
    public final SliderSetting wardenDistance = new SliderSetting(this, "Дистанция Вардена", 25.0f, 10.0f, 50.0f, 1.0f);
    public final BooleanSetting microMoves = new BooleanSetting(this, "Микро-движения в блоке", true);
    public final BooleanSetting randomDeviations = new BooleanSetting(this, "Рандом сдвиги", true);
    public final SliderSetting deviationInterval = new SliderSetting(this, "Интервал сдвигов (сек)", 7.0f, 3.0f, 20.0f, 1.0f);
    public final BooleanSetting notifyChat = new BooleanSetting(this, "Уведомления в чат", true);

    public static final List<String> anarchyList = new CopyOnWriteArrayList<>();
    private int currentAnarchyIndex = 0;

    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(?:с|s|сек|sec)");

    private enum State {
        WAIT_WARP_DELAY,
        SEARCH_CHEST,
        APPROACH_CHEST,
        CHECK_HOLOGRAM_CLOSE,
        WAIT_CHEST_UNLOCK,
        WAIT_IN_HUB,
        RETURNING_FROM_HUB_AN,
        OPEN_CHEST,
        LOOT_CHEST,
        FIND_SAFE_SPOT,
        GO_TO_SAFE_SPOT,
        WAIT_PVP_END,
        WAIT_TELEPORT_HOME,
        DEPOSIT_FIND_CHEST,
        DEPOSIT_OPEN_CHEST,
        DEPOSIT_ITEMS,
        WARP_RETURN,
        AVOID_WARDEN_RETREAT
    }

    private State state = State.SEARCH_CHEST;

    private final Set<BlockPos> lootedChests = new HashSet<>();
    private final Map<BlockPos, Long> temporarilySkippedChests = new HashMap<>();
    private final Map<BlockPos, Long> timedChests = new HashMap<>();
    private final Set<BlockPos> fullHomeChests = new HashSet<>();

    private BlockPos targetChest = null;
    private BlockPos currentHomeChest = null;
    private BlockPos safeSpotPos = null;
    private BlockPos pendingHubChest = null;
    private long pendingHubChestReadyAt = 0L;

    private int lootedChestsCount = 0;
    private int openAttempts = 0;
    private double lastApproachDistSq = Double.MAX_VALUE;

    private boolean sawTeleportBossBar = false;
    private int stuckCount = 0;

    private final StopGPT stateTimer = new StopGPT();
    private final StopGPT stealTimer = new StopGPT();
    private final StopGPT depositTimer = new StopGPT();
    private final StopGPT openTimer = new StopGPT();
    private final StopGPT approachStuckTimer = new StopGPT();
    private final StopGPT stuckDetectTimer = new StopGPT();
    private final StopGPT teleportTimer = new StopGPT();
    private final StopGPT warpTimer = new StopGPT();
    private final StopGPT warpRetryTimer = new StopGPT();
    private final StopGPT retreatTimer = new StopGPT();
    private final StopGPT hubTimer = new StopGPT();
    private final StopGPT hubAnarchyTimer = new StopGPT();
    private final StopGPT anarchySwitchTimer = new StopGPT();

    private boolean isMakingDeviation = false;
    private BlockPos deviationPos = null;
    private final StopGPT deviationTimer = new StopGPT();
    private final StopGPT deviationCooldownTimer = new StopGPT();

    public AutoWarden() {
        instance = this;
    }

    public static AutoWarden getInstance() {
        return instance;
    }

    public boolean addAnarchy(String an) {
        String clean = an.trim().toLowerCase();
        if (clean.startsWith("/")) clean = clean.substring(1);
        if (clean.startsWith("an")) clean = clean.substring(2);
        if (clean.isEmpty()) return false;
        if (anarchyList.contains(clean)) return false;
        anarchyList.add(clean);
        return true;
    }

    public boolean removeAnarchy(String an) {
        String clean = an.trim().toLowerCase();
        if (clean.startsWith("/")) clean = clean.substring(1);
        if (clean.startsWith("an")) clean = clean.substring(2);
        return anarchyList.remove(clean);
    }

    public int clearAnarchies() {
        int count = anarchyList.size();
        anarchyList.clear();
        return count;
    }

    public List<String> getAnarchyList() {
        return anarchyList;
    }

    public String getNextAnarchyCommand() {
        if (anarchyList.isEmpty()) {
            return anarchyCommand.getValue().trim();
        }
        currentAnarchyIndex = (currentAnarchyIndex + 1) % anarchyList.size();
        return "an" + anarchyList.get(currentAnarchyIndex);
    }

    public String getCurrentAnarchyCommand() {
        if (anarchyList.isEmpty()) {
            return anarchyCommand.getValue().trim();
        }
        if (currentAnarchyIndex >= anarchyList.size()) {
            currentAnarchyIndex = 0;
        }
        return "an" + anarchyList.get(currentAnarchyIndex);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        resetAll();

        sendChatMessage("#set antiCheatCompatibility true");
        sendChatMessage("#set allowParkour false");
        sendChatMessage("#set allowParkourPlace false");
        sendChatMessage("#set allowSprint true");
        sendChatMessage("#set sprintInWater false");
        sendChatMessage("#set maxFallHeightNoWater 3");
        sendChatMessage("#set primaryTimeoutMS 1500");
        sendChatMessage("#set failureTimeoutMS 2000");
        sendChatMessage("#set allowBreak true");
        sendChatMessage("#set allowPlace false");
        sendChatMessage("#set legitMine false");

        if (BlockEsp.getInstance() != null) {
            BlockEsp.getInstance().addBlock(Blocks.CHEST);
            BlockEsp.getInstance().addBlock(Blocks.TRAPPED_CHEST);
            BlockEsp.getInstance().addBlock(Blocks.BARREL);
        }

        if (mc.player != null) {
            if (isInWardenZone()) {
                if (notifyChat.getValue()) {
                }
                state = State.SEARCH_CHEST;
                stateTimer.reset();
                handleSearchChest();
            } else {
                String warpCmd = "warp " + warpName.getValue().trim();
                if (notifyChat.getValue()) {
                }
                sendCommand(warpCmd);
                state = State.WAIT_WARP_DELAY;
                warpTimer.reset();
                warpRetryTimer.reset();
                sawTeleportBossBar = false;
            }
        }
    }

    @Override
    public void onDisable() {
        stopBaritone();
        resetAll();
        if (notifyChat.getValue()) {
        }
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetAll();
        state = State.SEARCH_CHEST;
    }

    private boolean isCandleBlock(BlockState state) {
        if (state == null) return false;
        Block b = state.getBlock();
        return b instanceof CandleBlock || b instanceof CandleCakeBlock
                || b.getDescriptionId().contains("candle") || b.getDescriptionId().contains("свеч");
    }

    private boolean isStandingOnCandle() {
        if (mc.player == null || mc.level == null) return false;
        BlockPos pos = mc.player.blockPosition();
        return isCandleBlock(mc.level.getBlockState(pos))
                || isCandleBlock(mc.level.getBlockState(pos.below()))
                || isCandleBlock(mc.level.getBlockState(pos.above()));
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (!isEnabled() || mc.player == null) return;

        if (isStandingOnCandle() && (state == State.APPROACH_CHEST || state == State.GO_TO_SAFE_SPOT)) {
            event.setForward(1.0f);
            event.setStrafe(0.0f);
            return;
        }

        if (!microMoves.getValue()) return;

        if (isStandingOnCandle()) {
            return;
        }

        if (state == State.APPROACH_CHEST || state == State.GO_TO_SAFE_SPOT) {
            if (event.getForward() > 0 && event.getStrafe() == 0) {
                long cycle = System.currentTimeMillis() % 1200L;
                if (cycle < 300L) {
                    event.setStrafe(0.22f);
                } else if (cycle >= 600L && cycle < 900L) {
                    event.setStrafe(-0.22f);
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled() || mc.player == null) return;

        String text = null;
        if (event.getPacket() instanceof ClientboundSystemChatPacket packet) {
            text = packet.content().getString();
        } else if (event.getPacket() instanceof ClientboundDisguisedChatPacket packet) {
            text = packet.message().getString();
        } else if (event.getPacket() instanceof ClientboundPlayerChatPacket packet) {
            text = packet.body().content();
        }

        if (text != null) {
            String clean = ColorUtil.removeFormatting(text).toLowerCase();
            if (clean.contains("помянем") || clean.contains("вы погибли") || clean.contains("смерть на координатах")) {
                handleDeath();
            }
        }
    }

    private void handleDeath() {
        if (notifyChat.getValue()) {

        }
        stopBaritone();
        resetAll();

        String warpCmd = "warp " + warpName.getValue().trim();
        sendCommand(warpCmd);
        state = State.WAIT_WARP_DELAY;
        warpTimer.reset();
        warpRetryTimer.reset();
        sawTeleportBossBar = false;
    }

    private void resetAll() {
        lootedChests.clear();
        temporarilySkippedChests.clear();
        timedChests.clear();
        fullHomeChests.clear();
        targetChest = null;
        currentHomeChest = null;
        safeSpotPos = null;
        pendingHubChest = null;
        pendingHubChestReadyAt = 0L;
        lootedChestsCount = 0;
        openAttempts = 0;
        lastApproachDistSq = Double.MAX_VALUE;
        sawTeleportBossBar = false;
        stuckCount = 0;
        stateTimer.reset();
        stealTimer.reset();
        depositTimer.reset();
        openTimer.reset();
        approachStuckTimer.reset();
        stuckDetectTimer.reset();
        teleportTimer.reset();
        warpTimer.reset();
        warpRetryTimer.reset();
        retreatTimer.reset();
        hubTimer.reset();
        hubAnarchyTimer.reset();
        anarchySwitchTimer.reset();
        isMakingDeviation = false;
        deviationPos = null;
        deviationTimer.reset();
        deviationCooldownTimer.reset();
    }

    private boolean isInWardenZone() {
        if (mc.player == null) return false;
        double x = Math.abs(mc.player.getX());
        double z = Math.abs(mc.player.getZ());
        return (x >= 1800.0 && x <= 2200.0) && (z >= 1800.0 && z <= 2200.0);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            return;
        }

        if (mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0f) {
            handleDeath();
            return;
        }

        cleanExpiredSkippedChests();

        handleUnstuck();

        handleAutoAnarchySwitch();

        checkTimedChestsPriority();

        if (avoidWardens.getValue() && state != State.WAIT_TELEPORT_HOME && state != State.DEPOSIT_FIND_CHEST
                && state != State.DEPOSIT_OPEN_CHEST && state != State.DEPOSIT_ITEMS && state != State.AVOID_WARDEN_RETREAT
                && state != State.WAIT_WARP_DELAY && state != State.WAIT_IN_HUB && state != State.RETURNING_FROM_HUB_AN) {
            if (isWardenTooCloseToPlayer()) {
                handleWardenDanger();
                return;
            }
        }

        switch (state) {
            case WAIT_WARP_DELAY -> handleWaitWarpDelay();
            case SEARCH_CHEST -> handleSearchChest();
            case APPROACH_CHEST -> handleApproachChest();
            case CHECK_HOLOGRAM_CLOSE -> handleCheckHologramClose();
            case WAIT_CHEST_UNLOCK -> handleWaitChestUnlock();
            case WAIT_IN_HUB -> handleWaitInHub();
            case RETURNING_FROM_HUB_AN -> handleReturningFromHubAn();
            case OPEN_CHEST -> handleOpenChest();
            case LOOT_CHEST -> handleLootChest();
            case FIND_SAFE_SPOT -> handleFindSafeSpot();
            case GO_TO_SAFE_SPOT -> handleGoToSafeSpot();
            case WAIT_PVP_END -> handleWaitPvpEnd();
            case WAIT_TELEPORT_HOME -> handleWaitTeleportHome();
            case DEPOSIT_FIND_CHEST -> handleDepositFindChest();
            case DEPOSIT_OPEN_CHEST -> handleDepositOpenChest();
            case DEPOSIT_ITEMS -> handleDepositItems();
            case WARP_RETURN -> handleWarpReturn();
            case AVOID_WARDEN_RETREAT -> handleAvoidWardenRetreat();
        }
    }

    private void handleAutoAnarchySwitch() {
        if (!autoSwitchAnarchy.getValue() || anarchyList.isEmpty()) {
            return;
        }

        long intervalMs = (long) (anarchySwitchTime.getValue().floatValue() * 60000L);
        if (anarchySwitchTimer.hasTimePassed(intervalMs)) {
            if (!isPvpActive() && (state == State.SEARCH_CHEST || state == State.WARP_RETURN)) {
                String nextAn = getNextAnarchyCommand();
                if (notifyChat.getValue()) {

                }
                stopBaritone();
                sendCommand(nextAn);
                anarchySwitchTimer.reset();
                state = State.WAIT_WARP_DELAY;
                warpTimer.reset();
                warpRetryTimer.reset();
                sawTeleportBossBar = false;
            }
        }
    }

    private void handleUnstuck() {
        if (state != State.APPROACH_CHEST && state != State.GO_TO_SAFE_SPOT) {
            return;
        }

        boolean onCandle = isStandingOnCandle();

        if (onCandle) {
            if (stuckDetectTimer.hasTimePassed(200)) {
                stuckDetectTimer.reset();
                stuckCount++;

                BlockPos targetPos = (state == State.APPROACH_CHEST) ? targetChest : safeSpotPos;
                if (targetPos != null && mc.player != null) {
                    double dx = targetPos.getX() + 0.5 - mc.player.getX();
                    double dz = targetPos.getZ() + 0.5 - mc.player.getZ();
                    float targetYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
                    mc.player.setYRot(targetYaw);

                    Vec3 look = Vec3.directionFromRotation(0, targetYaw);
                    mc.player.setDeltaMovement(look.x * 0.28, 0.42, look.z * 0.28);
                } else {
                    mc.player.jumpFromGround();
                }

                if (stuckCount >= 2) {
                    stuckCount = 0;
                    if (targetPos != null) {
                        sendChatMessage("#goto " + targetPos.getX() + " " + targetPos.getY() + " " + targetPos.getZ());
                    }
                }
            }
            return;
        }

        double speedSq = mc.player.getDeltaMovement().horizontalDistanceSqr();
        if (speedSq < 0.0008 && mc.player.onGround()) {
            if (stuckDetectTimer.hasTimePassed(450)) {
                mc.player.jumpFromGround();
                stuckDetectTimer.reset();
                stuckCount++;

                if (stuckCount >= 3) {
                    stuckCount = 0;
                    if (targetChest != null && state == State.APPROACH_CHEST) {
                        sendChatMessage("#goto " + targetChest.getX() + " " + targetChest.getY() + " " + targetChest.getZ());
                    } else if (safeSpotPos != null && state == State.GO_TO_SAFE_SPOT) {
                        sendChatMessage("#goto " + safeSpotPos.getX() + " " + safeSpotPos.getY() + " " + safeSpotPos.getZ());
                    }
                }
            }
        } else {
            stuckDetectTimer.reset();
            stuckCount = 0;
        }
    }

    private void checkTimedChestsPriority() {
        if (state == State.WAIT_IN_HUB || state == State.RETURNING_FROM_HUB_AN
                || state == State.WAIT_TELEPORT_HOME || state == State.DEPOSIT_FIND_CHEST || state == State.DEPOSIT_OPEN_CHEST
                || state == State.DEPOSIT_ITEMS || state == State.WAIT_WARP_DELAY) {
            return;
        }

        long now = System.currentTimeMillis();
        BlockPos readyTimed = null;

        for (Map.Entry<BlockPos, Long> entry : timedChests.entrySet()) {
            long remainingMs = entry.getValue() - now;
            if (remainingMs <= 10000L) {
                readyTimed = entry.getKey();
                break;
            }
        }

        if (readyTimed != null && !readyTimed.equals(targetChest)) {
            timedChests.remove(readyTimed);
            targetChest = readyTimed;
            openAttempts = 0;
            lastApproachDistSq = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5));
            approachStuckTimer.reset();

            if (notifyChat.getValue()) {

            }

            navigateBaritone(targetChest);
            state = State.APPROACH_CHEST;
            stateTimer.reset();
        }
    }

    private void handleWaitWarpDelay() {
        if (isInWardenZone()) {
            if (notifyChat.getValue()) {

            }
            sawTeleportBossBar = false;

            if (pendingHubChest != null) {
                targetChest = pendingHubChest;
                pendingHubChest = null;
                navigateBaritone(targetChest);
                state = State.APPROACH_CHEST;
                stateTimer.reset();
            } else {
                state = State.SEARCH_CHEST;
                stateTimer.reset();
                handleSearchChest();
            }
            return;
        }

        boolean bossBarActive = isTeleportBossBarActive();

        if (bossBarActive) {
            sawTeleportBossBar = true;
            warpRetryTimer.reset();
        } else {
            if (sawTeleportBossBar) {
                if (notifyChat.getValue()) {

                }
                sawTeleportBossBar = false;

                if (pendingHubChest != null) {
                    targetChest = pendingHubChest;
                    pendingHubChest = null;
                    navigateBaritone(targetChest);
                    state = State.APPROACH_CHEST;
                    stateTimer.reset();
                } else {
                    state = State.SEARCH_CHEST;
                    stateTimer.reset();
                    handleSearchChest();
                }
                return;
            }

            if (warpRetryTimer.hasTimePassed(2500)) {
                String warpCmd = "warp " + warpName.getValue().trim();
                if (notifyChat.getValue()) {

                }
                sendCommand(warpCmd);
                warpRetryTimer.reset();
            }
        }
    }

    private boolean isTeleportBossBarActive() {
        if (mc.gui == null || mc.gui.hud.getBossOverlay() == null) return false;
        return mc.gui.hud.getBossOverlay().events.values().stream()
                .map(c -> ColorUtil.removeFormatting(c.getName().getString()).toLowerCase())
                .anyMatch(s -> s.contains("телепортация") || s.contains("teleport"));
    }

    private void handleSearchChest() {
        if (lootedChestsCount >= (int) chestsLimit.getValue().floatValue()) {
            state = State.FIND_SAFE_SPOT;
            stateTimer.reset();
            handleFindSafeSpot();
            return;
        }

        BlockPos bestChest = findBestChest();
        if (bestChest != null) {
            targetChest = bestChest;
            openAttempts = 0;
            isMakingDeviation = false;
            deviationCooldownTimer.reset();
            lastApproachDistSq = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5));
            approachStuckTimer.reset();

            if (notifyChat.getValue()) {

            }

            navigateBaritone(targetChest);
            state = State.APPROACH_CHEST;
            stateTimer.reset();
        } else {
            if (stateTimer.hasTimePassed(1000)) {
                stateTimer.reset();
            }
        }
    }

    private void handleApproachChest() {
        if (targetChest == null || !isChestBlock(targetChest)) {
            isMakingDeviation = false;
            targetChest = null;
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        double distSq = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5));

        if (distSq <= 6.25) {
            isMakingDeviation = false;
            stopBaritone();
            stateTimer.reset();
            state = State.CHECK_HOLOGRAM_CLOSE;
            handleCheckHologramClose();
            return;
        }

        if (randomDeviations.getValue()) {
            if (isMakingDeviation) {
                if (deviationTimer.hasTimePassed(2200)
                        || (deviationPos != null && mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(deviationPos.getX() + 0.5, deviationPos.getY() + 0.5, deviationPos.getZ() + 0.5)) <= 4.0)) {
                    isMakingDeviation = false;
                    deviationCooldownTimer.reset();
                    approachStuckTimer.reset();
                    navigateBaritone(targetChest);
                }
            } else if (distSq > 49.0) {
                long intervalMs = (long) (deviationInterval.getValue().floatValue() * 1000L);
                if (deviationCooldownTimer.hasTimePassed(intervalMs)) {
                    BlockPos offsetPos = getRandomDeviationPos();
                    if (offsetPos != null) {
                        isMakingDeviation = true;
                        deviationPos = offsetPos;
                        deviationTimer.reset();
                        navigateBaritone(deviationPos);
                    } else {
                        deviationCooldownTimer.reset();
                    }
                }
            }
        }

        if (distSq < lastApproachDistSq - 0.8) {
            lastApproachDistSq = distSq;
            approachStuckTimer.reset();
        } else if (approachStuckTimer.hasTimePassed(4500)) {
            if (notifyChat.getValue()) {

            }
            temporarilySkippedChests.put(targetChest, System.currentTimeMillis() + 15000L);
            isMakingDeviation = false;
            targetChest = null;
            state = State.SEARCH_CHEST;
            handleSearchChest();
        }
    }

    private BlockPos getRandomDeviationPos() {
        if (mc.player == null) return null;
        Random random = new Random();
        int dx = (random.nextBoolean() ? 1 : -1) * (3 + random.nextInt(4));
        int dz = (random.nextBoolean() ? 1 : -1) * (3 + random.nextInt(4));
        return mc.player.blockPosition().offset(dx, 0, dz);
    }

    private void handleCheckHologramClose() {
        if (targetChest == null || !isChestBlock(targetChest)) {
            targetChest = null;
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        long holoSec = getChestHologramSeconds(targetChest);

        if (holoSec <= 0) {
            openAttempts = 0;
            openTimer.reset();
            state = State.OPEN_CHEST;
            return;
        }

        if (holoSec <= 10) {
            if (notifyChat.getValue()) {

            }
            stateTimer.reset();
            state = State.WAIT_CHEST_UNLOCK;
            return;
        }

        if (holoSec <= 60) {
            long readyAt = System.currentTimeMillis() + holoSec * 1000L;
            boolean pvp = isPvpActive();

            if (holoSec > 30 || pvp) {
                timedChests.put(targetChest, readyAt);
                if (notifyChat.getValue()) {

                }
                targetChest = null;
                state = State.SEARCH_CHEST;
                handleSearchChest();
            } else {
                pendingHubChest = targetChest;
                pendingHubChestReadyAt = readyAt;

                if (notifyChat.getValue()) {

                }
                sendCommand("hub");
                hubTimer.reset();
                state = State.WAIT_IN_HUB;
            }
            return;
        }

        if (notifyChat.getValue()) {

        }
        temporarilySkippedChests.put(targetChest, System.currentTimeMillis() + (holoSec - 20) * 1000L);
        targetChest = null;
        state = State.SEARCH_CHEST;
        handleSearchChest();
    }

    private void handleWaitChestUnlock() {
        if (targetChest == null || !isChestBlock(targetChest)) {
            targetChest = null;
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        long sec = getChestHologramSeconds(targetChest);
        if (sec <= 0 || stateTimer.hasTimePassed(11000)) {
            openAttempts = 0;
            openTimer.reset();
            state = State.OPEN_CHEST;
        }
    }

    private void handleWaitInHub() {
        if (pendingHubChest == null) {
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        long now = System.currentTimeMillis();
        long remainingMs = pendingHubChestReadyAt - now;

        if (remainingMs <= 10000L) {
            String anCmd = getCurrentAnarchyCommand();
            if (notifyChat.getValue()) {

            }
            sendCommand(anCmd);
            hubAnarchyTimer.reset();
            state = State.RETURNING_FROM_HUB_AN;
        }
    }

    private void handleReturningFromHubAn() {
        if (hubAnarchyTimer.hasTimePassed(2500)) {
            if (isInWardenZone()) {
                targetChest = pendingHubChest;
                pendingHubChest = null;
                if (targetChest != null) {
                    navigateBaritone(targetChest);
                    state = State.APPROACH_CHEST;
                } else {
                    state = State.SEARCH_CHEST;
                    handleSearchChest();
                }
            } else {
                String warpCmd = "warp " + warpName.getValue().trim();
                sendCommand(warpCmd);
                state = State.WAIT_WARP_DELAY;
                warpTimer.reset();
                warpRetryTimer.reset();
                sawTeleportBossBar = false;
            }
        }
    }

    private BlockHitResult getVisibleHitResult(BlockPos chestPos) {
        if (mc.level == null || mc.player == null || chestPos == null) return null;
        Vec3 eye = mc.player.getEyePosition();

        Vec3[] testPoints = new Vec3[] {
                new net.minecraft.world.phys.Vec3(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5),
                new Vec3(chestPos.getX() + 0.5, chestPos.getY() + 0.95, chestPos.getZ() + 0.5),
                new Vec3(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.05),
                new Vec3(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.95),
                new Vec3(chestPos.getX() + 0.05, chestPos.getY() + 0.5, chestPos.getZ() + 0.5),
                new Vec3(chestPos.getX() + 0.95, chestPos.getY() + 0.5, chestPos.getZ() + 0.5)
        };

        for (Vec3 target : testPoints) {
            BlockHitResult hit = mc.level.clip(new ClipContext(
                    eye, target,
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE,
                    mc.player
            ));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(chestPos)) {
                return hit;
            }
        }
        return null;
    }

    private void handleOpenChest() {
        if (targetChest == null || !isChestBlock(targetChest)) {
            targetChest = null;
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        if (mc.gui.screen() instanceof ContainerScreen) {
            stealTimer.reset();
            state = State.LOOT_CHEST;
            return;
        }

        double distSq = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5));
        if (distSq > 20.0) {
            navigateBaritone(targetChest);
            state = State.APPROACH_CHEST;
            approachStuckTimer.reset();
            return;
        }

        BlockHitResult hit = getVisibleHitResult(targetChest);
        if (hit == null) {
            navigateBaritone(targetChest);
            return;
        }

        if (openTimer.hasTimePassed(250)) {
            openTimer.reset();
            openAttempts++;

            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

            if (openAttempts > 4) {
                if (notifyChat.getValue()) {

                }
                temporarilySkippedChests.put(targetChest, System.currentTimeMillis() + 15000L);
                targetChest = null;
                state = State.SEARCH_CHEST;
                handleSearchChest();
            }
        }
    }

    private void handleLootChest() {
        if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
            if (targetChest != null) {
                markChestAsLooted(targetChest);
                targetChest = null;
            }
            state = State.SEARCH_CHEST;
            handleSearchChest();
            return;
        }

        if (!stealTimer.hasTimePassed((long) stealDelay.getValue().floatValue())) {
            return;
        }

        int rows = screen.getMenu().getRowCount();
        int containerSize = rows * 9;

        boolean foundItem = false;
        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getMenu().getSlot(i);
            if (slot.hasItem() && !slot.getItem().isEmpty()) {
                foundItem = true;
                mc.gameMode.handleContainerInput(screen.getMenu().containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
                stealTimer.reset();
                return;
            }
        }

        if (!foundItem) {
            mc.player.closeContainer();

            if (targetChest != null) {
                markChestAsLooted(targetChest);
                lootedChestsCount++;
                if (notifyChat.getValue()) {

                }
                targetChest = null;
            }

            if (lootedChestsCount >= (int) chestsLimit.getValue().floatValue()) {
                state = State.FIND_SAFE_SPOT;
                stateTimer.reset();
                handleFindSafeSpot();
            } else {
                state = State.SEARCH_CHEST;
                stateTimer.reset();
                handleSearchChest();
            }
        }
    }

    private void handleFindSafeSpot() {
        safeSpotPos = getClosestSafeSpot();
        sendChatMessage("#set allowBreak false");
        navigateBaritone(safeSpotPos);
        state = State.GO_TO_SAFE_SPOT;
        stateTimer.reset();
    }

    private BlockPos getClosestSafeSpot() {
        if (mc.player == null) return new BlockPos(-2060, -55, -2067);
        BlockPos p1 = new BlockPos(-2060, -55, -2067);
        BlockPos p2 = new BlockPos(-2060, -55, -1940);
        double d1 = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(p1.getX() + 0.5, p1.getY() + 0.5, p1.getZ() + 0.5));
        double d2 = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(p2.getX() + 0.5, p2.getY() + 0.5, p2.getZ() + 0.5));
        return d1 <= d2 ? p1 : p2;
    }

    private void handleGoToSafeSpot() {
        if (safeSpotPos == null) {
            sendChatMessage("#set allowBreak true");
            state = State.WAIT_PVP_END;
            return;
        }

        double distSq = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(safeSpotPos.getX() + 0.5, safeSpotPos.getY() + 0.5, safeSpotPos.getZ() + 0.5));
        if (distSq <= 4.0 || stateTimer.hasTimePassed(15000)) {
            stopBaritone();
            sendChatMessage("#set allowBreak true");
            if (notifyChat.getValue()) {

            }
            state = State.WAIT_PVP_END;
            stateTimer.reset();
        }
    }

    private void handleWaitPvpEnd() {
        if (isPvpActive()) {
            return;
        }

        String homeCmd = "home " + homeName.getValue().trim();
        if (notifyChat.getValue()) {

        }
        sendCommand(homeCmd);

        teleportTimer.reset();
        state = State.WAIT_TELEPORT_HOME;
    }

    private void handleWaitTeleportHome() {
        if (teleportTimer.hasTimePassed(10000)) {
            if (notifyChat.getValue()) {

            }
            fullHomeChests.clear();
            state = State.DEPOSIT_FIND_CHEST;
            stateTimer.reset();
        }
    }

    private void handleDepositFindChest() {
        if (!hasItemsToDeposit()) {
            if (notifyChat.getValue()) {

            }
            state = State.WARP_RETURN;
            stateTimer.reset();
            return;
        }

        BlockPos chest = findHomeChestWithin3Blocks();
        if (chest != null) {
            currentHomeChest = chest;
            openAttempts = 0;
            openTimer.reset();
            state = State.DEPOSIT_OPEN_CHEST;
        } else {
            if (notifyChat.getValue()) {

            }
            state = State.WARP_RETURN;
            stateTimer.reset();
        }
    }

    private void handleDepositOpenChest() {
        if (currentHomeChest == null || !isChestBlock(currentHomeChest)) {
            currentHomeChest = null;
            state = State.DEPOSIT_FIND_CHEST;
            return;
        }

        if (mc.gui.screen() instanceof ContainerScreen) {
            depositTimer.reset();
            state = State.DEPOSIT_ITEMS;
            return;
        }

        if (openTimer.hasTimePassed(250)) {
            openTimer.reset();
            openAttempts++;

            BlockHitResult hit = new BlockHitResult(new net.minecraft.world.phys.Vec3(currentHomeChest.getX() + 0.5, currentHomeChest.getY() + 0.5, currentHomeChest.getZ() + 0.5), Direction.UP, currentHomeChest, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

            if (openAttempts > 4) {
                fullHomeChests.add(currentHomeChest);
                currentHomeChest = null;
                state = State.DEPOSIT_FIND_CHEST;
            }
        }
    }

    private void handleDepositItems() {
        if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
            state = State.DEPOSIT_FIND_CHEST;
            return;
        }

        if (!depositTimer.hasTimePassed((long) depositDelay.getValue().floatValue())) {
            return;
        }

        int rows = screen.getMenu().getRowCount();
        int containerSize = rows * 9;
        int totalSlots = screen.getMenu().slots.size();

        boolean containerHasEmptySlot = false;
        for (int i = 0; i < containerSize; i++) {
            if (!screen.getMenu().getSlot(i).hasItem() || screen.getMenu().getSlot(i).getItem().isEmpty()) {
                containerHasEmptySlot = true;
                break;
            }
        }

        boolean movedAny = false;
        for (int i = containerSize; i < totalSlots; i++) {
            Slot slot = screen.getMenu().getSlot(i);
            if (slot.hasItem() && !slot.getItem().isEmpty()) {
                ItemStack stack = slot.getItem();
                int invSlotIndex = i - containerSize;

                if (shouldDepositStack(stack, invSlotIndex)) {
                    if (!containerHasEmptySlot && !canMergeStackInContainer(screen, stack, containerSize)) {
                        if (notifyChat.getValue()) {

                        }
                        fullHomeChests.add(currentHomeChest);
                        mc.player.closeContainer();
                        state = State.DEPOSIT_FIND_CHEST;
                        return;
                    }

                    mc.gameMode.handleContainerInput(screen.getMenu().containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
                    depositTimer.reset();
                    movedAny = true;
                    return;
                }
            }
        }

        if (!movedAny) {
            mc.player.closeContainer();
            if (notifyChat.getValue()) {

            }
            state = State.WARP_RETURN;
            stateTimer.reset();
        }
    }

    private void handleWarpReturn() {
        if (!warpTimer.hasTimePassed(1000)) {
            return;
        }

        String warpCmd = "warp " + warpName.getValue().trim();
        if (notifyChat.getValue()) {

        }
        sendCommand(warpCmd);

        lootedChestsCount = 0;
        lootedChests.clear();
        temporarilySkippedChests.clear();
        timedChests.clear();
        fullHomeChests.clear();
        targetChest = null;
        currentHomeChest = null;
        safeSpotPos = null;

        state = State.WAIT_WARP_DELAY;
        warpTimer.reset();
        warpRetryTimer.reset();
        sawTeleportBossBar = false;
    }

    private void handleAvoidWardenRetreat() {
        if (retreatTimer.hasTimePassed(3500) || !isWardenTooCloseToPlayer()) {
            sendChatMessage("#set allowBreak true");
            state = State.SEARCH_CHEST;
            stateTimer.reset();
            handleSearchChest();
        }
    }

    private void handleWardenDanger() {
        if (notifyChat.getValue()) {

        }

        if (targetChest != null) {
            temporarilySkippedChests.put(targetChest, System.currentTimeMillis() + 20000L);
            targetChest = null;
        }

        sendChatMessage("#set allowBreak false");

        BlockPos retreatPos = findRetreatPosFromWardens(10.0);
        if (retreatPos != null) {
            navigateBaritone(retreatPos);
        }

        retreatTimer.reset();
        state = State.AVOID_WARDEN_RETREAT;
    }

    private boolean isWardenTooCloseToPlayer() {
        if (mc.level == null || mc.player == null) return false;
        double avoidDist = wardenDistance.getValue().floatValue();
        AABB box = mc.player.getBoundingBox().inflate(avoidDist);
        List<Warden> wardens = mc.level.getEntitiesOfClass(Warden.class, box, Entity::isAlive);
        return !wardens.isEmpty();
    }

    private boolean isWardenNearPos(BlockPos pos, double radius) {
        if (mc.level == null || pos == null) return false;
        AABB box = new AABB(pos).inflate(radius);
        List<Warden> wardens = mc.level.getEntitiesOfClass(Warden.class, box, Entity::isAlive);
        return !wardens.isEmpty();
    }

    private BlockPos findRetreatPosFromWardens(double distance) {
        if (mc.level == null || mc.player == null) return null;
        double avoidDist = wardenDistance.getValue().floatValue();
        AABB box = mc.player.getBoundingBox().inflate(avoidDist + 5.0);
        List<Warden> wardens = mc.level.getEntitiesOfClass(Warden.class, box, Entity::isAlive);

        if (wardens.isEmpty()) return null;

        double avgX = 0, avgZ = 0;
        for (Warden w : wardens) {
            avgX += w.getX();
            avgZ += w.getZ();
        }
        avgX /= wardens.size();
        avgZ /= wardens.size();

        double dx = mc.player.getX() - avgX;
        double dz = mc.player.getZ() - avgZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.001) {
            dx = 1;
            dz = 0;
            len = 1;
        }

        int targetX = (int) Math.round(mc.player.getX() + (dx / len) * distance);
        int targetZ = (int) Math.round(mc.player.getZ() + (dz / len) * distance);
        int targetY = mc.player.getBlockY();

        return new BlockPos(targetX, targetY, targetZ);
    }

    private BlockPos findBestChest() {
        if (mc.player == null || mc.level == null) return null;

        Set<BlockPos> candidateChests = new HashSet<>();

        if (BlockEsp.getInstance() != null) {
            for (BlockPos pos : BlockEsp.getInstance().getFoundBlocks()) {
                if (isChestBlock(pos)) {
                    candidateChests.add(pos);
                }
            }
        }

        ChunkPos playerChunkPos = mc.player.chunkPosition();
        int viewDist = Math.min(5, mc.options.renderDistance().get());
        for (int cx = playerChunkPos.x() - viewDist; cx <= playerChunkPos.x() + viewDist; cx++) {
            for (int cz = playerChunkPos.z() - viewDist; cz <= playerChunkPos.z() + viewDist; cz++) {
                LevelChunk chunk = mc.level.getChunk(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
                        BlockPos pos = be.getBlockPos();
                        if (isChestBlock(pos)) {
                            candidateChests.add(pos);
                        }
                    }
                }
            }
        }

        BlockPos playerPos = mc.player.blockPosition();
        int radius = 48;
        int vertical = 20;
        for (int x = -radius; x <= radius; x += 2) {
            for (int z = -radius; z <= radius; z += 2) {
                for (int y = -vertical; y <= vertical; y += 2) {
                    BlockPos pos = playerPos.offset(x, y, z);
                    if (isChestBlock(pos)) {
                        candidateChests.add(pos);
                    }
                }
            }
        }

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;

        for (BlockPos pos : candidateChests) {
            if (!isChestBlock(pos)) continue;
            if (lootedChests.contains(pos)) continue;
            if (temporarilySkippedChests.containsKey(pos)) continue;
            if (timedChests.containsKey(pos)) continue;

            if (avoidWardens.getValue() && isWardenNearPos(pos, wardenDistance.getValue().floatValue())) {
                continue;
            }

            double dist = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
            if (dist < bestDist) {
                bestDist = dist;
                best = pos;
            }
        }

        return best;
    }

    private long getChestHologramSeconds(BlockPos pos) {
        if (mc.level == null || pos == null) return -1;

        AABB searchBox = new AABB(pos).inflate(1.2, 3.5, 1.2);
        List<Entity> entities = mc.level.getEntities(null, searchBox);

        for (Entity entity : entities) {
            String rawName = null;
            if (entity instanceof ArmorStand stand && stand.hasCustomName() && stand.getCustomName() != null) {
                rawName = stand.getCustomName().getString();
            } else if (entity instanceof Display.TextDisplay textDisplay && textDisplay.getText() != null) {
                rawName = textDisplay.getText().getString();
            } else if (entity.hasCustomName() && entity.getCustomName() != null) {
                rawName = entity.getCustomName().getString();
            }

            if (rawName == null) continue;

            String clean = ColorUtil.removeFormatting(rawName).trim();
            if (clean.isEmpty()) continue;

            long sec = parseTimeToSeconds(clean);
            if (sec >= 0) {
                return sec;
            }
        }

        return -1;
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
            try {
                return Long.parseLong(secMatcher.group(1));
            } catch (NumberFormatException ignored) {}
        }

        return -1;
    }

    private BlockPos findHomeChestWithin3Blocks() {
        if (mc.player == null || mc.level == null) return null;

        BlockPos playerPos = mc.player.blockPosition();
        BlockPos bestChest = null;
        double bestDist = Double.MAX_VALUE;

        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -3; z <= 3; z++) {
                    BlockPos pos = playerPos.offset(x, y, z);
                    if (!isChestBlock(pos)) continue;
                    if (fullHomeChests.contains(pos)) continue;

                    double dist = mc.player.distanceToSqr(new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestChest = pos;
                    }
                }
            }
        }

        return bestChest;
    }

    private boolean hasItemsToDeposit() {
        if (mc.player == null) return false;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                return true;
            }
        }
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && isValuableLootItem(stack)) {
                return true;
            }
        }
        return false;
    }

    private boolean shouldDepositStack(ItemStack stack, int invIndex) {
        if (stack.isEmpty()) return false;

        if (invIndex >= 9 && invIndex <= 35) {
            return true;
        }

        Item item = stack.getItem();
        String path = BuiltInRegistries.ITEM.getKey(item).getPath().toLowerCase();
        if (path.contains("sword") || path.contains("pickaxe") || path.contains("axe")
                || path.contains("shovel") || path.contains("bow") || path.contains("crossbow")
                || path.contains("mace") || path.contains("trident") || path.contains("helmet")
                || path.contains("chestplate") || path.contains("leggings") || path.contains("boots")
                || item == Items.TOTEM_OF_UNDYING || item == Items.GOLDEN_APPLE
                || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.ENDER_PEARL) {
            return false;
        }

        return isValuableLootItem(stack);
    }

    private boolean isValuableLootItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString();
        if (name.contains("★")) return true;

        Item item = stack.getItem();
        return item == Items.DIAMOND || item == Items.DIAMOND_BLOCK || item == Items.NETHERITE_INGOT
                || item == Items.NETHERITE_SCRAP || item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                || item == Items.NETHER_STAR || item == Items.BEACON || item == Items.WITHER_SKELETON_SKULL
                || item == Items.DRAGON_HEAD || item == Items.ELYTRA || item == Items.REINFORCED_DEEPSLATE
                || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.EMERALD_ORE || item == Items.TNT
                || item == Items.SPLASH_POTION || item == Items.VILLAGER_SPAWN_EGG || item == Items.ZOMBIE_VILLAGER_SPAWN_EGG;
    }

    private boolean canMergeStackInContainer(ContainerScreen screen, ItemStack stack, int containerSize) {
        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getMenu().getSlot(i);
            if (slot.hasItem()) {
                ItemStack containerStack = slot.getItem();
                if (ItemStack.isSameItemSameComponents(containerStack, stack)
                        && containerStack.getCount() < containerStack.getMaxStackSize()) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isPvpActive() {
        if (ServerUtil.isPvp()) {
            return true;
        }
        if (mc.gui != null && mc.gui.hud.getBossOverlay() != null) {
            return mc.gui.hud.getBossOverlay().events.values().stream()
                    .map(c -> c.getName().getString().toLowerCase())
                    .anyMatch(s -> s.contains("pvp") || s.contains("пвп") || s.contains("бой") || s.contains("combat"));
        }
        return false;
    }

    private boolean isChestBlock(BlockPos pos) {
        if (mc.level == null || pos == null) return false;
        BlockState state = mc.level.getBlockState(pos);
        return state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.BARREL);
    }

    private void markChestAsLooted(BlockPos pos) {
        lootedChests.add(pos);
        if (mc.level == null) return;

        BlockState state = mc.level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock) {
            ChestType type = state.getValue(ChestBlock.TYPE);
            if (type != ChestType.SINGLE) {
                Direction facing = state.getValue(ChestBlock.FACING);
                Direction otherDir = type == ChestType.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
                lootedChests.add(pos.relative(otherDir));
            }
        }
    }

    private void cleanExpiredSkippedChests() {
        long now = System.currentTimeMillis();
        temporarilySkippedChests.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    private void navigateBaritone(BlockPos pos) {
        if (mc.player == null || pos == null) return;
        sendChatMessage("#goto " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    private void stopBaritone() {
        sendChatMessage("#stop");
    }

    private void sendCommand(String cmd) {
        if (mc.player != null && mc.player.connection != null) {
            String clean = cmd.trim();
            if (clean.startsWith("/")) {
                clean = clean.substring(1);
            }
            mc.player.connection.sendCommand(clean);
        }
    }

    private void sendChatMessage(String msg) {
        if (mc.player != null && mc.player.connection != null) {
            mc.player.connection.sendChat(msg);
        }
    }
}