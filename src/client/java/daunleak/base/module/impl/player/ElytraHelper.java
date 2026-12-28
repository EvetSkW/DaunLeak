package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.InputEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.impl.movement.Sprint;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.notification.NotificationManager;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "ElytraHelper",
        desc = "Помощник элитры: авто-свап и полёт",
        category = Category.PLAYER
)
public class ElytraHelper extends Module {

    public static ElytraHelper INSTANCE;

    private static final long SWAP_COOLDOWN_MS = 600L;
    private static final long FIREWORK_COOLDOWN_MS = 50L;
    private static final long PENDING_FIREWORK_TIMEOUT_MS = 500L;

    private final BindSetting elytraBind = new BindSetting(this, "Бинд элитры", -1);
    private final BindSetting fireworkBind = new BindSetting(this, "Бинд фейерверка", -1);
    private final BooleanSetting autoFly = new BooleanSetting(this, "Авто-взлёт", true);
    private final ModeSetting bypass = new ModeSetting(this, "Обход", "Умный", "SpookyTime", "FunTime", "Grim+", "Обычный");

    private ItemStack currentChest = ItemStack.EMPTY;

    private long swapLastMs = 0L;
    private long fireworkLastMs = 0L;
    private long pendingFireworkUntil = 0L;

    private boolean swapQueued = false;
    private boolean fireworkQueued = false;

    private int bypassTicks;
    private boolean sprintPaused;
    private int targetSlot = -1;

    private int grimStage = 0;
    private int grimTargetSlot = -1;
    private int originalSelectedSlot = -1;
    private boolean grimSwappedInventory = false;
    private boolean grimChangedSelectedSlot = false;

    private int slowingTicks;
    private boolean activeFireworkUse;
    private InteractionHand activeHand;
    private int activeInventorySlot = -1;
    private int activeHotbarSlot = -1;
    private int activePreviousSlot = -1;
    private int activeStage;

    public ElytraHelper() {
        INSTANCE = this;
    }

    public String getEffectiveBypass() {
        if (bypass.is("Умный")) {
            return ServerUtil.getSmartBypass();
        }
        return bypass.getValue();
    }

    public boolean isBypass(String name) {
        return getEffectiveBypass().equalsIgnoreCase(name);
    }

    @Override
    public void onEnable() {
        this.swapQueued = false;
        this.fireworkQueued = false;
        this.targetSlot = -1;
        this.bypassTicks = 0;
        this.pendingFireworkUntil = 0L;
        this.slowingTicks = 0;
        this.sprintPaused = false;
        resetGrim();
        resetLegitUse();
        super.onEnable();
    }

    @EventHandler
    public void onBinding(final EventKey event) {
        if (mc.gui.screen() != null) return;
        if (mc.player == null || mc.level == null) return;

        if (elytraBind.get() != -1 && event.getKey() == elytraBind.get()) {
            swapQueued = true;
        }
        if (fireworkBind.get() != -1 && event.getKey() == fireworkBind.get()) {
            fireworkQueued = true;
        }
    }

    @EventHandler
    public void onInput(final EventMoveInput e) {
        if (slowingTicks > 0) {
            slowingTicks--;
            if (mc.player != null) {
                mc.player.setSprinting(false);
            }
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        } else if (!isBypass("Обычный") && (bypassTicks > 0 || grimStage > 0)) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onInputDirect(final InputEvent e) {
        if (slowingTicks > 0 || (!isBypass("Обычный") && (bypassTicks > 0 || grimStage > 0))) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.inputNone();
        }
    }

    @EventHandler
    public void onUpdate(final EventUpdate ignored) {
        if (mc.player == null || mc.level == null) {
            resetGrim();
            resetLegitUse();
            return;
        }

        if (activeFireworkUse) {
            processLegitUse();
            return;
        }

        if (isBypass("Grim+") && grimStage > 0) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }

            switch (grimStage) {
                case 1 -> {
                    executeGrimStep1();
                    grimStage = 2;
                }
                case 2 -> {
                    executeGrimStep2();
                    grimStage = 3;
                }
                case 3 -> {
                    executeGrimStep3();
                    grimStage = 4;
                }
                case 4 -> {
                    executeGrimStep4();
                    grimStage = 0;
                    restoreSprint();
                }
            }
            return;
        }

        if (!isBypass("Обычный") && !isBypass("Grim+") && bypassTicks > 0) {
            mc.player.setSprinting(false);
            bypassTicks--;

            if (bypassTicks == 1) {
                performSwap();
            }

            if (bypassTicks == 0) {
                restoreSprint();
            }
            return;
        }

        currentChest = mc.player.getItemBySlot(EquipmentSlot.CHEST);

        if (swapQueued) {
            swapQueued = false;
            trySwap();
        }

        if (fireworkQueued) {
            fireworkQueued = false;
            requestFirework();
        }

        if (autoFly.getValue() && currentChest.is(Items.ELYTRA)) {
            tryTakeoff(currentChest);
        }

        tryLaunchPendingFirework();
    }

    private void trySwap() {
        if (System.currentTimeMillis() - swapLastMs < SWAP_COOLDOWN_MS) return;

        int slot = getTargetChestSlot();
        if (slot < 0) return;

        swapLastMs = System.currentTimeMillis();
        targetSlot = slot;

        String effBypass = getEffectiveBypass();
        if (effBypass.equalsIgnoreCase("Grim+")) {
            originalSelectedSlot = mc.player != null ? mc.player.getInventory().getSelectedSlot() : 0;
            grimTargetSlot = slot;
            grimStage = 1;
            grimSwappedInventory = false;
            grimChangedSelectedSlot = false;
            disableSprint();
        } else if (effBypass.equalsIgnoreCase("FunTime")) {
            disableSprint();
            bypassTicks = 3;
        } else if (effBypass.equalsIgnoreCase("SpookyTime")) {
            disableSprint();
            bypassTicks = 2;
        } else {
            performSwap();
        }
    }

    private void executeGrimStep1() {
        if (mc.player == null || mc.gameMode == null) return;
        if (grimTargetSlot >= 9 && grimTargetSlot <= 35) {
            mc.gameMode.handleContainerInput(0, grimTargetSlot, originalSelectedSlot, ContainerInput.SWAP, mc.player);
            grimSwappedInventory = true;
        } else if (grimTargetSlot >= 0 && grimTargetSlot <= 8) {
            if (grimTargetSlot != originalSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(grimTargetSlot);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(grimTargetSlot));
                }
                grimChangedSelectedSlot = true;
            }
        }
    }

    private void executeGrimStep2() {
        if (mc.player == null || mc.gameMode == null) return;
        int hotbarSlot = grimChangedSelectedSlot ? grimTargetSlot : originalSelectedSlot;
        mc.gameMode.handleContainerInput(0, 6, hotbarSlot, ContainerInput.SWAP, mc.player);
    }

    private void executeGrimStep3() {
        if (mc.player == null || mc.gameMode == null) return;
        if (grimSwappedInventory) {
            mc.gameMode.handleContainerInput(0, grimTargetSlot, originalSelectedSlot, ContainerInput.SWAP, mc.player);
        }
    }

    private void executeGrimStep4() {
        if (mc.player != null && mc.player.connection != null) {
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(originalSelectedSlot);
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(originalSelectedSlot));
            }
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
        targetSlot = -1;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private void resetGrim() {
        if (mc.player != null && mc.player.connection != null) {
            if (grimSwappedInventory && grimStage == 2 && mc.gameMode != null) {
                mc.gameMode.handleContainerInput(0, grimTargetSlot, originalSelectedSlot, ContainerInput.SWAP, mc.player);
            }
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(originalSelectedSlot);
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(originalSelectedSlot));
            }
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
        grimStage = 0;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private int getTargetChestSlot() {
        if (currentChest.is(Items.ELYTRA)) {
            int armorSlot = findChestplateSlot();
            if (armorSlot < 0) {
                NotificationManager.send("Нет нагрудника!", NotificationManager.Type.WARNING, 2000);
                return -1;
            }
            return armorSlot;
        } else {
            int elytraSlot = findItemSlot(Items.ELYTRA);
            if (elytraSlot < 0) {
                NotificationManager.send("Нет элитры!", NotificationManager.Type.WARNING, 2000);
                return -1;
            }
            return elytraSlot;
        }
    }

    private void performSwap() {
        if (targetSlot < 0) return;
        moveToChestSlot(targetSlot);
        targetSlot = -1;
    }

    private void moveToChestSlot(int slot) {
        if (mc.player == null || mc.gameMode == null) return;

        if (slot >= 0 && slot < 9) {
            mc.gameMode.handleContainerInput(0, 6, slot, ContainerInput.SWAP, mc.player);
        } else {
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, 6, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
        }
        if (mc.player.connection != null) {
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
    }

    private void requestFirework() {
        if (System.currentTimeMillis() - fireworkLastMs < FIREWORK_COOLDOWN_MS) return;
        if (!hasFirework()) return;

        if (launchFirework()) {
            fireworkLastMs = System.currentTimeMillis();
            pendingFireworkUntil = 0L;
            return;
        }

        if (canWaitForFlight()) {
            pendingFireworkUntil = System.currentTimeMillis() + PENDING_FIREWORK_TIMEOUT_MS;
        }
    }

    private void tryLaunchPendingFirework() {
        if (pendingFireworkUntil == 0L) return;
        if (System.currentTimeMillis() > pendingFireworkUntil || !hasFirework()) {
            pendingFireworkUntil = 0L;
            return;
        }
        if (launchFirework()) {
            fireworkLastMs = System.currentTimeMillis();
            pendingFireworkUntil = 0L;
        }
    }

    private boolean launchFirework() {
        if (!mc.player.isFallFlying()) return false;
        if (!hasFirework()) return false;

        return useFireworkLegit();
    }

    private boolean useFireworkLegit() {
        if (mc.player == null || mc.gameMode == null) return false;

        ItemStack mainHand = mc.player.getMainHandItem();
        if (mainHand.getItem() == Items.FIREWORK_ROCKET) {
            startLegitUse(InteractionHand.MAIN_HAND);
            return true;
        }

        ItemStack offHand = mc.player.getOffhandItem();
        if (offHand.getItem() == Items.FIREWORK_ROCKET) {
            startLegitUse(InteractionHand.OFF_HAND);
            return true;
        }

        int hotbarSlot = findFireworkSlot(0, 8);
        if (hotbarSlot != -1) {
            startLegitUseFromHotbar(hotbarSlot);
            return true;
        }

        int inventorySlot = findFireworkSlot(9, 35);
        if (inventorySlot != -1) {
            startLegitUseFromInventory(inventorySlot);
            return true;
        }

        return false;
    }

    private int findFireworkSlot(int start, int end) {
        for (int slot = start; slot <= end; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getItem() == Items.FIREWORK_ROCKET) {
                return slot;
            }
        }
        return -1;
    }

    private void startLegitUse(InteractionHand hand) {
        activeFireworkUse = true;
        activeHand = hand;
        activeInventorySlot = -1;
        activeHotbarSlot = mc.player.getInventory().getSelectedSlot();
        activePreviousSlot = activeHotbarSlot;
        activeStage = 0;
        beginLegitUsePause();
    }

    private void startLegitUseFromHotbar(int hotbarSlot) {
        activeFireworkUse = true;
        activeHand = InteractionHand.MAIN_HAND;
        activeInventorySlot = -1;
        activeHotbarSlot = hotbarSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 0;
        beginLegitUsePause();
    }

    private void startLegitUseFromInventory(int inventorySlot) {
        activeFireworkUse = true;
        activeHand = InteractionHand.MAIN_HAND;
        activeInventorySlot = inventorySlot;
        activeHotbarSlot = findTemporaryHotbarSlot();
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 0;
        beginLegitUsePause();
    }

    private void processLegitUse() {
        if (mc.player == null || mc.gameMode == null || !activeFireworkUse) {
            resetLegitUse();
            return;
        }

        if (activeStage == 0) {
            beginLegitUsePause();

            if (activeInventorySlot != -1) {
                mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundContainerClosePacket(0));
                }
            }

            if (activeHand == InteractionHand.MAIN_HAND) {
                selectHotbarSlot(activeHotbarSlot);
            }

            activeStage = 1;
            return;
        }

        if (activeStage == 1) {
            beginLegitUsePause();

            mc.gameMode.useItem(mc.player, activeHand);
            mc.player.swing(activeHand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            activeStage = 2;
            return;
        }

        finishLegitUse();
    }

    private void finishLegitUse() {
        restoreLegitUseState();
        slowingTicks = 0;
        restoreMovementInput();
        clearLegitUse();
    }

    private void resetLegitUse() {
        restoreLegitUseState();
        clearLegitUse();
    }

    private void restoreLegitUseState() {
        if (!activeFireworkUse || mc.player == null) {
            return;
        }

        if (activeHand == InteractionHand.MAIN_HAND && activePreviousSlot != -1 && activeStage > 0) {
            selectHotbarSlot(activePreviousSlot);
        }

        if (activeInventorySlot != -1 && activeHotbarSlot != -1 && activeStage > 0 && mc.gameMode != null) {
            mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
            if (mc.player.connection != null) {
                mc.player.connection.send(new ServerboundContainerClosePacket(0));
            }
        }
    }

    private void clearLegitUse() {
        activeFireworkUse = false;
        activeHand = null;
        activeInventorySlot = -1;
        activeHotbarSlot = -1;
        activePreviousSlot = -1;
        activeStage = 0;
    }

    private void beginLegitUsePause() {
        slowingTicks = Math.max(slowingTicks, 2);

        if (mc.player == null || mc.player.connection == null) {
            return;
        }

        mc.player.connection.send(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, false, false)));

        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
            mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }
    }

    private void restoreMovementInput() {
        if (mc.player != null && mc.player.connection != null && mc.player.input != null) {
            mc.player.connection.send(new ServerboundPlayerInputPacket(mc.player.input.keyPresses));
        }
    }

    private void selectHotbarSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.player == null || mc.player.connection == null) {
            return;
        }

        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
    }

    private int findTemporaryHotbarSlot() {
        int fallback = 8;

        for (int slot = 0; slot < 9; slot++) {
            if (slot == mc.player.getInventory().getSelectedSlot()) {
                continue;
            }

            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                return slot;
            }

            if (stack.getUseAnimation() == ItemUseAnimation.NONE) {
                fallback = slot;
            }
        }

        return fallback;
    }

    private boolean canWaitForFlight() {
        return currentChest.is(Items.ELYTRA)
                || (mc.player != null && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA));
    }

    private boolean hasFirework() {
        return findItemSlot(Items.FIREWORK_ROCKET) >= 0;
    }

    private void tryTakeoff(ItemStack chest) {
        if (mc.player.isInWater() || mc.player.isInLava()) return;
        if (mc.player.onGround()) {
            mc.player.jumpFromGround();
        } else if (isElytraUsable(chest) && !mc.player.isFallFlying() && !mc.player.getAbilities().flying) {
            mc.player.startFallFlying();
            mc.player.connection.send(
                    new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING)
            );
        }
    }

    private boolean isElytraUsable(ItemStack stack) {
        return stack.getDamageValue() < stack.getMaxDamage() - 1;
    }

    private int findItemSlot(Item item) {
        if (mc.player == null) return -1;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.is(item)) {
                return i < 9 ? i + 36 : i;
            }
        }
        return -1;
    }

    private int findChestplateSlot() {
        if (mc.player == null) return -1;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            Item item = stack.getItem();
            if (item == Items.LEATHER_CHESTPLATE
                    || item == Items.CHAINMAIL_CHESTPLATE
                    || item == Items.IRON_CHESTPLATE
                    || item == Items.GOLDEN_CHESTPLATE
                    || item == Items.DIAMOND_CHESTPLATE
                    || item == Items.NETHERITE_CHESTPLATE) {
                return i < 9 ? i + 36 : i;
            }
        }
        return -1;
    }

    private void disableSprint() {
        if (!sprintPaused) {
            Sprint.pushPause(1000);
            sprintPaused = true;
        }

        int stopTicks = isBypass("Grim+") ? 5 : (isBypass("FunTime") ? 6 : 3);
        daunleak.base.module.impl.combat.AttackAura.stoptick = stopTicks;
        daunleak.base.module.impl.movement.InventoryMove.stopTick(stopTicks);

        if (mc.player != null) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }
            if (mc.player.connection != null) {
                mc.player.connection.send(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, false, false)));
                mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
            }
        }
    }

    private void restoreSprint() {
        if (!sprintPaused) return;
        sprintPaused = false;
        Sprint.popPause();
        if (mc.player != null && mc.player.connection != null && mc.player.input != null) {
            mc.player.connection.send(new ServerboundPlayerInputPacket(mc.player.input.keyPresses));
        }
    }

    @Override
    public void onDisable() {
        if (grimStage > 0) {
            resetGrim();
        }
        pendingFireworkUntil = 0L;
        swapQueued = false;
        fireworkQueued = false;
        bypassTicks = 0;
        targetSlot = -1;
        slowingTicks = 0;
        resetLegitUse();
        restoreSprint();
        super.onDisable();
    }
}