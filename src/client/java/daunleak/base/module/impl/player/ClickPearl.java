package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.utils.math.InvUtil;
import daunleak.base.utils.notification.NotificationManager;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "ClickPearl",
        desc = "Быстрый бросок жемчуга Края по бинду",
        category = Category.PLAYER
)
public class ClickPearl extends Module {

    public static ClickPearl INSTANCE = new ClickPearl();

    private final BindSetting key = new BindSetting(this,"Клавиша броска", -1);

    private boolean pearlUsed;
    private int ticksExisted;
    private int activeStage;
    private InteractionHand activeHand;
    private int activeInventorySlot = -1;
    private int activeHotbarSlot = -1;
    private int activePreviousSlot = -1;
    private int slowingTicks;

    @Override
    public void onEnable() {
        pearlUsed = false;
        ticksExisted = 0;
        slowingTicks = 0;
        resetState();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        pearlUsed = false;
        ticksExisted = 0;
        slowingTicks = 0;
        resetState();
        super.onDisable();
    }

    @EventHandler
    public void onKey(final EventKey event) {
        if (mc.gui.screen() != null) return;
        if (event.getKey() != key.get()) return;
        pearlUsed = true;
    }

    @EventHandler
    public void onInput(EventMoveInput e) {
        if (slowingTicks > 0) {
            slowingTicks--;
            if (mc.player != null) {
                mc.player.setSprinting(false);
            }
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onEvent(final EventUpdate event) {
        if (mc.player == null || mc.level == null) {
            pearlUsed = false;
            resetState();
            return;
        }

        if (activeStage > 0) {
            processLegitUse();
            return;
        }

        if (pearlUsed) {
            startLegitPearl();
            pearlUsed = false;
        }

        if (ticksExisted > 0) ticksExisted--;
    }

    private void startLegitPearl() {
        if (mc.player.getCooldowns().isOnCooldown(Items.ENDER_PEARL.getDefaultInstance())) {
            NotificationManager.send("У жемчуга есть кд", NotificationManager.Type.WARNING, getCategory().getIcon());
            return;
        }

        if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
            startLegitUse(InteractionHand.MAIN_HAND, -1);
            return;
        }

        if (mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
            startLegitUse(InteractionHand.OFF_HAND, -1);
            return;
        }

        int hotbarSlot = InvUtil.findnew(Items.ENDER_PEARL, 0, 9);
        if (hotbarSlot != -1) {
            startLegitUse(InteractionHand.MAIN_HAND, hotbarSlot);
            return;
        }

        int inventorySlot = InvUtil.findnew(Items.ENDER_PEARL, 9, 36);
        if (inventorySlot != -1) {
            int tempSlot = findTemporaryHotbarSlot();
            startLegitUseFromInventory(inventorySlot, tempSlot);
            return;
        }

        NotificationManager.send("Жемчуг не найден!", NotificationManager.Type.WARNING, getCategory().getIcon());
    }

    private void startLegitUse(InteractionHand hand, int hotbarSlot) {
        activeHand = hand;
        activeInventorySlot = -1;
        activeHotbarSlot = hotbarSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void startLegitUseFromInventory(int inventorySlot, int tempSlot) {
        activeHand = InteractionHand.MAIN_HAND;
        activeInventorySlot = inventorySlot;
        activeHotbarSlot = tempSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void processLegitUse() {
        if (mc.player == null || mc.gameMode == null) {
            resetState();
            return;
        }

        if (activeStage == 1) {
            beginLegitUsePause();

            if (activeInventorySlot != -1) {
                mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
                mc.player.connection.send(new ServerboundContainerClosePacket(0));
            }

            if (activeHand == InteractionHand.MAIN_HAND && activeHotbarSlot != -1) {
                selectHotbarSlot(activeHotbarSlot);
            }

            activeStage = 2;
            return;
        }

        if (activeStage == 2) {
            beginLegitUsePause();
            mc.gameMode.useItem(mc.player, activeHand);
            mc.player.swing(activeHand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send("Кинул жемчуг!", NotificationManager.Type.INFO, getCategory().getIcon());
            activeStage = 3;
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

    private void resetState() {
        restoreLegitUseState();
        clearLegitUse();
    }

    private void restoreLegitUseState() {
        if (mc.player == null) return;

        if (activeHand == InteractionHand.MAIN_HAND && activePreviousSlot != -1 && activeStage > 0) {
            selectHotbarSlot(activePreviousSlot);
        }

        if (activeInventorySlot != -1 && activeHotbarSlot != -1 && activeStage > 0 && mc.gameMode != null) {
            mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
    }

    private void clearLegitUse() {
        activeStage = 0;
        activeHand = null;
        activeInventorySlot = -1;
        activeHotbarSlot = -1;
        activePreviousSlot = -1;
    }

    private void beginLegitUsePause() {
        slowingTicks = Math.max(slowingTicks, 2);

        if (mc.player == null || mc.player.connection == null) return;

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
        if (slot < 0 || slot > 8 || mc.player == null || mc.player.connection == null) return;

        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
    }

    private int findTemporaryHotbarSlot() {
        int fallback = 8;

        for (int slot = 0; slot < 9; slot++) {
            if (slot == mc.player.getInventory().getSelectedSlot()) continue;

            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) return slot;

            if (stack.getUseAnimation() == ItemUseAnimation.NONE) {
                fallback = slot;
            }
        }

        return fallback;
    }
}
