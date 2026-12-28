package daunleak.base.module.impl.movement;

import com.mojang.blaze3d.platform.InputConstants;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.ScreenCloseEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.player.MoveUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

@ModuleInfo(
        name = "InventoryMove",
        desc = "Позволяет двигаться с открытым инвентарём",
        category = Category.MOVEMENT
)
public class InventoryMove extends Module {

    public static InventoryMove INSTANCE;

    public static InventoryMove getInstance() {
        return INSTANCE;
    }

    public final ModeSetting mode = new ModeSetting(this, "Обход", "Обычный", "Grim");
    public final ModeSetting grimVersion = new ModeSetting(this, "Версия свапа", "1.21.4", "1.16.5")
            .setVisible(() -> mode.is("Grim"));

    public int tick = 0;
    private final List<ServerboundContainerClickPacket> pendingPackets = new ArrayList<>();
    private ServerboundContainerClosePacket pendingClosePacket = null;
    private boolean sprintPaused = false;
    private boolean waitingToClose = false;
    private int delayedFlushTicks = -1;
    private boolean flushingPackets = false;

    public InventoryMove() {
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        flushQueuedPackets(true);
        sprintPaused = false;
        waitingToClose = false;
        delayedFlushTicks = -1;
        flushingPackets = false;
        tick = 0;
        super.onEnable();
    }

    @EventHandler
    public void onUpdate(final EventUpdate event) {
        if (mc.player == null) return;

        final KeyMapping[] pressedKeys = {
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight,
                mc.options.keyJump,
                mc.options.keySprint
        };

        if (mode.is("Grim") && grimVersion.is("1.21.4") && waitingToClose && !MoveUtil.isMoving()) {
            flushQueuedPackets(true);
            waitingToClose = false;
            tick = 3;
        }

        if (mode.is("Grim") && grimVersion.is("1.16.5") && delayedFlushTicks >= 0) {
            if (delayedFlushTicks == 0) {
                flushQueuedPackets(true);
                delayedFlushTicks = -1;
                tick = 1;
            } else {
                delayedFlushTicks--;
            }
        }

        if (tick == 0 && !pendingPackets.isEmpty() && mc.gui.screen() == null && !waitingToClose) {
            sendPendingPackets();
        }

        if (tick != 0) {
            for (KeyMapping keyBinding : pressedKeys) {
                keyBinding.setDown(false);
            }
            tick--;

            if (tick == 0 && sprintPaused) {
                sprintPaused = false;
                Sprint.popPause();
            }
            return;
        }

        if (mc.gui.screen() instanceof ChatScreen || mc.gui.screen() instanceof SignEditScreen) {
            return;
        }

        if (mode.is("Grim") && mc.gui.screen() instanceof AbstractContainerScreen && !(mc.gui.screen() instanceof InventoryScreen)) {
            return;
        }

        if (waitingToClose) {
            for (KeyMapping keyBinding : pressedKeys) {
                keyBinding.setDown(false);
            }
            return;
        }

        for (KeyMapping keyBinding : pressedKeys) {
            boolean isKeyPressed = InputConstants.isKeyDown(keyBinding.getDefaultKey().getValue());
            keyBinding.setDown(isKeyPressed);
        }
    }

    @EventHandler
    public void onPacket(final EventPacket event) {
        if (event.getType() != EventPacket.Type.SEND || flushingPackets) {
            return;
        }

        Object packet = event.getPacket();
        if (!(mode.is("Grim") && MoveUtil.isMoving() && mc.gui.screen() instanceof InventoryScreen)) {
            return;
        }

        if (packet instanceof ServerboundContainerClickPacket clickPacket) {
            pendingPackets.add(clickPacket);
            event.cancel();
            return;
        }

        if (packet instanceof ServerboundContainerClosePacket closePacket) {
            pendingClosePacket = closePacket;
            if (grimVersion.is("1.16.5")) {
                delayedFlushTicks = 1;
                waitingToClose = false;
            } else {
                waitingToClose = true;
            }
            pauseSprint();
            event.cancel();
        }
    }

    @EventHandler
    public void onCloseInv(final ScreenCloseEvent eventCloseInv) {
        if (mode.is("Grim") && grimVersion.is("1.16.5") && MoveUtil.isMoving() && mc.gui.screen() instanceof InventoryScreen) {
            pendingClosePacket = new ServerboundContainerClosePacket(eventCloseInv.getWindowId());
            delayedFlushTicks = 1;
            pauseSprint();
            tick = 1;
            eventCloseInv.cancel();
            return;
        }

        if (mode.is("Grim") && !waitingToClose) {
            pauseSprint();
            tick = 1;
        }
    }

    private void pauseSprint() {
        if (sprintPaused) {
            return;
        }

        Sprint.pushPause(0);
        sprintPaused = true;
    }

    private void sendPendingPackets() {
        if (mc.player == null || mc.getConnection() == null) {
            pendingPackets.clear();
            return;
        }

        flushingPackets = true;
        try {
            for (ServerboundContainerClickPacket packet : pendingPackets) {
                mc.getConnection().send(packet);
            }
        } finally {
            flushingPackets = false;
        }
        pendingPackets.clear();
    }

    private void flushQueuedPackets(boolean includeClose) {
        if (mc.player == null || mc.getConnection() == null) {
            pendingPackets.clear();
            pendingClosePacket = null;
            return;
        }

        sendPendingPackets();

        if (includeClose && pendingClosePacket != null) {
            flushingPackets = true;
            try {
                mc.getConnection().send(pendingClosePacket);
            } finally {
                flushingPackets = false;
            }
            pendingClosePacket = null;
        }
    }

    public static void stopTick(int ticks) {
        InventoryMove invMove = getInstance();
        if (invMove != null && invMove.isEnabled()) {
            invMove.tick = Math.max(invMove.tick, ticks);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        flushQueuedPackets(true);
        if (sprintPaused) {
            sprintPaused = false;
            Sprint.popPause();
        }
        waitingToClose = false;
        delayedFlushTicks = -1;
        flushingPackets = false;
        tick = 0;
    }
}