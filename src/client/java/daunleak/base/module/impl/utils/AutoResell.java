package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "Auto Resell",
        desc = "Автоматическая перепродажа товаров на аукционе",
        category = Category.OTHER
)
public class AutoResell extends Module {
    private static final int PERIOD_TICKS = 20 * 60;
    private static final int OPEN_TIMEOUT_TICKS = 100;
    private static final int TICK_DELAY = 6;

    private State state = State.IDLE;
    private int cooldownTicks;
    private int waitTicks;
    private int noScreenTicks;

    private enum State {
        IDLE,
        OPEN_AH,
        CLICK_STORAGE,
        CLICK_RELIST,
        CLOSE
    }

    @Override
    protected void onEnable() {
        resetCycle();
    }

    @Override
    protected void onDisable() {
        state = State.IDLE;
        cooldownTicks = 0;
        waitTicks = 0;
        noScreenTicks = 0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        switch (state) {
            case IDLE -> tickIdle();
            case OPEN_AH -> tickOpenAh();
            case CLICK_STORAGE -> tickClickStorage();
            case CLICK_RELIST -> tickClickRelist();
            case CLOSE -> finishCycle();
        }
    }

    private void tickIdle() {
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return;
        }
        resetCycle();
    }

    private void resetCycle() {
        if (mc.player == null) {
            state = State.IDLE;
            return;
        }
        if (mc.gui.screen() != null) {
            mc.player.closeContainer();
        }
        sendCommand("ah");
        state = State.OPEN_AH;
        noScreenTicks = 0;
        waitTicks = 20;
    }

    private void tickOpenAh() {
        if (mc.gui.screen() instanceof ContainerScreen) {
            noScreenTicks = 0;
            state = State.CLICK_STORAGE;
            waitTicks = 2;
            return;
        }

        if (++noScreenTicks >= OPEN_TIMEOUT_TICKS) {
            sendCommand("ah");
            noScreenTicks = 0;
            waitTicks = 20;
            return;
        }
        waitTicks = TICK_DELAY;
    }

    private void tickClickStorage() {
        if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
            state = State.OPEN_AH;
            waitTicks = TICK_DELAY;
            return;
        }

        ChestMenu handler = screen.getMenu();
        if (findRelistSlot(handler) >= 0) {
            state = State.CLICK_RELIST;
            waitTicks = 2;
            return;
        }

        int storage = findStorageSlot(handler);
        if (storage < 0) {
            waitTicks = TICK_DELAY;
            return;
        }

        mc.gameMode.handleContainerInput(handler.containerId, storage, 0, ContainerInput.PICKUP, mc.player);
        state = State.CLICK_RELIST;
        waitTicks = 8;
    }

    private void tickClickRelist() {
        if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
            state = State.OPEN_AH;
            waitTicks = TICK_DELAY;
            return;
        }

        ChestMenu handler = screen.getMenu();
        int relist = findRelistSlot(handler);
        if (relist < 0) {
            waitTicks = TICK_DELAY;
            return;
        }

        mc.gameMode.handleContainerInput(handler.containerId, relist, 0, ContainerInput.PICKUP, mc.player);
        state = State.CLOSE;
        waitTicks = 6;
    }

    private void finishCycle() {
        if (mc.gui.screen() != null) {
            mc.player.closeContainer();
        }
        state = State.IDLE;
        cooldownTicks = PERIOD_TICKS;
        waitTicks = 0;
        noScreenTicks = 0;
    }

    private int findStorageSlot(ChestMenu handler) {
        int containerSlots = handler.getRowCount() * 9;
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (slot.hasItem() && slot.getItem().getItem() == Items.ENDER_CHEST) {
                return i;
            }
        }
        return findTextSlot(handler, "хранилище");
    }

    private int findRelistSlot(ChestMenu handler) {
        int containerSlots = handler.getRowCount() * 9;
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (!slot.hasItem()) continue;
            ItemStack stack = slot.getItem();
            String text = stackText(stack);
            if (stack.getItem() == Items.CLOCK && text.contains("перевыстав")) {
                return i;
            }
        }
        return findTextSlot(handler, "перевыставить предметы");
    }

    private int findTextSlot(ChestMenu handler, String needle) {
        int containerSlots = handler.getRowCount() * 9;
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (slot.hasItem() && stackText(slot.getItem()).contains(needle)) {
                return i;
            }
        }
        return -1;
    }

    private String stackText(ItemStack stack) {
        StringBuilder text = new StringBuilder(clean(stack.getHoverName().getString()));
        var lore = stack.getComponents().get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                text.append(' ').append(clean(line.getString()));
            }
        }
        return text.toString();
    }

    private String clean(String text) {
        return text == null ? "" : text.replaceAll("§.", "").trim().toLowerCase();
    }

    private void sendCommand(String command) {
        mc.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
    }
}
