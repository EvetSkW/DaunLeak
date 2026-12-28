package daunleak.base.module.impl.player;

import com.mojang.blaze3d.platform.InputConstants;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.math.StopGPT;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

@ModuleInfo(
        name = "Auto Tool",
        desc = "Автоматически выбирает лучший инструмент",
        category = Category.PLAYER
)
public class AutoTool extends Module {

    private static final long SWAP_STOP_MS = 60L;

    private State state = State.IDLE;
    private final StopGPT timer = new StopGPT();
    private int toolSlot = -1;
    private int previousHotbarSlot = -1;

    @EventHandler
    public void onUpdate(EventUpdate event) {

        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            state = State.IDLE;
            toolSlot = -1;
            previousHotbarSlot = -1;
            return;
        }

        if (mc.gui.screen() != null) {
            return;
        }

        switch (state) {
            case IDLE -> tryStart();
            case PREPARE_SWAP -> prepareSwap();
            case MINING -> continueMining();
            case PREPARE_RESTORE -> prepareRestore();
        }
    }

    @Override
    public void onDisable() {
        abort();
        super.onDisable();
    }

    private void tryStart() {
        BlockState blockState = getTargetState();
        if (blockState == null || !mc.options.keyAttack.isDown()) {
            return;
        }

        int bestSlot = findBestTool(blockState);
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (bestSlot == -1 || bestSlot == selectedSlot) {
            return;
        }

        toolSlot = bestSlot;
        previousHotbarSlot = selectedSlot;

        if (bestSlot < 9) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
            mc.gameMode.ensureHasSentCarriedItem();
            state = State.MINING;
        } else {
            timer.reset();
            state = State.PREPARE_SWAP;
        }
    }

    private void prepareSwap() {
        if (!mc.options.keyAttack.isDown() || getTargetState() == null) {
            reset();
            return;
        }

        setKey(false);
        if (!timer.hasTimePassed(SWAP_STOP_MS)) {
            return;
        }

        setKey(true);
        swapInventoryTool();
        state = State.MINING;
    }

    private void continueMining() {
        BlockState blockState = getTargetState();

        if (mc.options.keyAttack.isDown() && blockState != null) {

            if (toolSlot < 9) {
                int bestSlot = findBestTool(blockState);
                if (bestSlot != -1 && bestSlot < 9 && bestSlot != mc.player.getInventory().getSelectedSlot()) {
                    toolSlot = bestSlot;
                    mc.player.getInventory().setSelectedSlot(bestSlot);
                    mc.gameMode.ensureHasSentCarriedItem();
                }
            }
            return;
        }

        if (toolSlot < 9) {
            restoreSelectedSlot();
            reset();
        } else {
            timer.reset();
            state = State.PREPARE_RESTORE;
        }
    }

    private void prepareRestore() {
        setKey(false);
        if (!timer.hasTimePassed(SWAP_STOP_MS)) {
            return;
        }

        swapInventoryTool();
        closeInventorySilent();
        reset();
    }

    private void swapInventoryTool() {
        if (toolSlot < 9 || previousHotbarSlot < 0 || previousHotbarSlot > 8) {
            return;
        }
        mc.gameMode.handleContainerInput(
                mc.player.inventoryMenu.containerId,
                toolSlot,
                previousHotbarSlot,
                ContainerInput.SWAP,
                mc.player
        );
    }

    private void closeInventorySilent() {
        mc.player.connection.send(new ServerboundContainerClosePacket(mc.player.inventoryMenu.containerId));
        mc.player.closeContainer();
    }

    private void restoreSelectedSlot() {
        if (previousHotbarSlot >= 0 && previousHotbarSlot <= 8) {
            mc.player.getInventory().setSelectedSlot(previousHotbarSlot);
            mc.gameMode.ensureHasSentCarriedItem();
        }
    }

    private BlockState getTargetState() {
        if (!(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return mc.level.getBlockState(hit.getBlockPos());
    }

    private int findBestTool(BlockState blockState) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int bestSlot = isUsable(mc.player.getInventory().getItem(selectedSlot))
                ? selectedSlot
                : -1;
        float bestSpeed = bestSlot == -1
                ? 1.0F
                : mc.player.getInventory().getItem(bestSlot).getDestroySpeed(blockState);
        boolean bestCanHarvest = bestSlot != -1
                && (!blockState.requiresCorrectToolForDrops()
                || mc.player.getInventory().getItem(bestSlot).isCorrectToolForDrops(blockState));

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (!isUsable(stack)) {
                continue;
            }

            float speed = stack.getDestroySpeed(blockState);
            boolean canHarvest = !blockState.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(blockState);
            if ((canHarvest && !bestCanHarvest)
                    || (canHarvest == bestCanHarvest && speed > bestSpeed)) {
                bestSlot = slot;
                bestSpeed = speed;
                bestCanHarvest = canHarvest;
            }
        }
        return bestSlot;
    }

    private boolean isUsable(ItemStack stack) {
        return !stack.isEmpty()
                && (!stack.isDamageableItem() || stack.getMaxDamage() - stack.getDamageValue() > 1);
    }

    private void reset() {
        setKey(true);
        state = State.IDLE;
        toolSlot = -1;
        previousHotbarSlot = -1;
    }

    private void abort() {
        if (mc.player != null && mc.gameMode != null) {
            if (state == State.MINING || state == State.PREPARE_RESTORE) {
                if (toolSlot >= 9) {
                    swapInventoryTool();
                    closeInventorySilent();
                } else {
                    restoreSelectedSlot();
                }
            }
            setKey(true);
        }
        state = State.IDLE;
        toolSlot = -1;
        previousHotbarSlot = -1;
    }

    private enum State {
        IDLE,
        PREPARE_SWAP,
        MINING,
        PREPARE_RESTORE
    }

    private void setKey(boolean state) {
        KeyMapping[] movementKeys = {
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight,
                mc.options.keyJump,
        };

        for (KeyMapping keyBinding : movementKeys) {
            boolean pressed = state && InputConstants.isKeyDown(keyBinding.getDefaultKey().getValue());
            keyBinding.setDown(pressed);
        }
    }
}
