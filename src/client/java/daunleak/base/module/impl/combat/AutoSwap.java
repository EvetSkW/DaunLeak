package daunleak.base.module.impl.combat;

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
import daunleak.base.module.impl.movement.InventoryMove;
import daunleak.base.module.impl.movement.Sprint;
import daunleak.base.utils.math.ServerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "AutoSwap",
        desc = "Свап предметов по клавише",
        category = Category.COMBAT
)
public class AutoSwap extends Module {

    public static AutoSwap INSTANCE;

    private final ModeSetting firstItem = new ModeSetting(this, "Первый предмет", "Руна", "Тотем", "Шар", "Гепл", "Щит");
    private final ModeSetting secondItem = new ModeSetting(this, "Второй предмет", "Тотем", "Руна", "Шар", "Гепл", "Щит");
    private final BindSetting swapKey = new BindSetting(this, "Кнопка свапа", -1);
    private final BindSetting vikhryBind = new BindSetting(this, "Бинд на вихря", -1);
    private final BooleanSetting ignoreRegularTotems = new BooleanSetting(this, "Игнорировать обычные тотемы", false);
    private final ModeSetting bypass = new ModeSetting(this, "Обход", "Умный", "SpookyTime", "FunTime", "Grim+", "Обычный");

    private int bypassTicks;
    private boolean sprintPaused;
    private int swapCooldown;
    private int targetSlot = -1;
    private boolean needSwap = false;
    private boolean needVikhrySwap = false;

    private int grimStage = 0;
    private int grimTargetSlot = -1;
    private int originalSelectedSlot = -1;
    private boolean grimSwappedInventory = false;
    private boolean grimChangedSelectedSlot = false;

    public AutoSwap() {
        INSTANCE = this;
    }

    public ModeSetting getBypass() {
        return bypass;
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
        this.needSwap = false;
        this.needVikhrySwap = false;
        this.targetSlot = -1;
        this.bypassTicks = 0;
        this.swapCooldown = 0;
        this.sprintPaused = false;
        resetGrim();
        super.onEnable();
    }

    @EventHandler
    public void onBinding(final EventKey event) {
        if (mc.gui.screen() != null) return;
        if (mc.player == null || mc.level == null) return;

        if (swapKey.get() != -1 && event.getKey() == swapKey.get()) {
            if (swapCooldown == 0 && grimStage == 0) {
                this.needSwap = true;
            }
        } else if (vikhryBind.get() != -1 && event.getKey() == vikhryBind.get()) {
            if (swapCooldown == 0 && grimStage == 0) {
                this.needVikhrySwap = true;
            }
        }
    }

    @EventHandler
    public void onInput(final EventMoveInput e) {
        if (!isBypass("Обычный") && (bypassTicks > 0 || grimStage > 0)) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onInputDirect(final InputEvent e) {
        if (!isBypass("Обычный") && (bypassTicks > 0 || grimStage > 0)) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.inputNone();
        }
    }

    @EventHandler
    public void onUpdate(final EventUpdate e) {
        if (mc.player == null || mc.level == null) return;

        if (swapCooldown > 0) {
            swapCooldown--;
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
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }
            bypassTicks--;

            if (bypassTicks == 1) {
                performSwap();
            }

            if (bypassTicks == 0) {
                restoreSprint();
            }
            return;
        }

        if (needVikhrySwap && targetSlot == -1 && grimStage == 0) {
            needVikhrySwap = false;
            int vikhrySlot = findVikhrySlot();
            if (vikhrySlot == -1) return;

            triggerSwap(vikhrySlot);
            return;
        }

        if (needSwap && targetSlot == -1 && grimStage == 0) {
            needSwap = false;

            Item offhand = mc.player.getOffhandItem().getItem();
            Item first = getItem(firstItem.getValue());
            Item second = getItem(secondItem.getValue());

            int firstSlot = findItemSlot(first);
            int secondSlot = findItemSlot(second);

            if (firstSlot == -1 && secondSlot == -1) return;

            int slot;
            if (offhand == first && secondSlot != -1) {
                slot = secondSlot;
            } else if (firstSlot != -1) {
                slot = firstSlot;
            } else {
                slot = secondSlot;
            }

            if (slot == -1) return;

            triggerSwap(slot);
        }
    }

    private void triggerSwap(int slot) {
        targetSlot = slot;
        String effBypass = getEffectiveBypass();
        if (effBypass.equalsIgnoreCase("Grim+")) {
            originalSelectedSlot = mc.player != null ? mc.player.getInventory().getSelectedSlot() : 0;
            grimTargetSlot = slot;
            grimStage = 1;
            grimSwappedInventory = false;
            grimChangedSelectedSlot = false;
            disableSprint();
            swapCooldown = 5;
        } else if (effBypass.equalsIgnoreCase("FunTime")) {
            disableSprint();
            bypassTicks = 3;
            swapCooldown = 3;
        } else if (effBypass.equalsIgnoreCase("SpookyTime")) {
            disableSprint();
            bypassTicks = 2;
            swapCooldown = 2;
        } else {
            performSwap();
            swapCooldown = 2;
        }
    }

    private void executeGrimStep1() {
        if (mc.player == null || mc.gameMode == null) return;
        if (grimTargetSlot >= 9 && grimTargetSlot <= 35) {
            mc.gameMode.handleContainerInput(0, grimTargetSlot, originalSelectedSlot, ContainerInput.SWAP, mc.player);
            grimSwappedInventory = true;
        } else if (grimTargetSlot >= 36 && grimTargetSlot <= 44) {
            int hotbarIndex = grimTargetSlot - 36;
            if (hotbarIndex != originalSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(hotbarIndex);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(hotbarIndex));
                }
                grimChangedSelectedSlot = true;
            }
        }
    }

    private void executeGrimStep2() {
        if (mc.player == null || mc.player.connection == null) return;
        mc.player.connection.send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ZERO,
                Direction.DOWN
        ));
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

    private void performSwap() {
        if (targetSlot == -1) return;

        if (mc.player != null) {
            mc.player.setSprinting(false);
        }

        doSwap(targetSlot);

        if (mc.player != null && mc.player.connection != null) {
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }

        targetSlot = -1;
    }

    private void doSwap(int slot) {
        if (mc.player == null || mc.gameMode == null) return;
        if (slot >= 36 && slot <= 44) {
            int hotbarSlot = slot - 36;
            mc.gameMode.handleContainerInput(0, 45, hotbarSlot, ContainerInput.SWAP, mc.player);
        } else {
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, 45, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
        }
    }

    private int findVikhrySlot() {
        if (mc.player == null) return -1;
        for (int i = 9; i < 45; i++) {
            ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
            if (stack.getItem() == Items.TOTEM_OF_UNDYING || stack.getItem() == Items.PLAYER_HEAD || stack.getItem() == Items.FIREWORK_STAR) {
                String name = stack.getHoverName().getString();
                if (name != null && (name.contains("Талисман Вихря") || name.toLowerCase().contains("талисман вихря") || name.toLowerCase().contains("вихр"))) {
                    return i;
                }
            }
        }
        return -1;
    }

    private int findItemSlot(Item item) {
        if (mc.player == null || item == null || item == Items.AIR) return -1;
        boolean shouldIgnoreRegular = ignoreRegularTotems.getValue()
                && item == Items.TOTEM_OF_UNDYING;

        for (int i = 9; i < 45; i++) {
            ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
            if (stack.getItem() == item) {

                if (shouldIgnoreRegular && !stack.isEnchanted() && !stack.hasFoil()) {
                    continue;
                }
                return i;
            }
        }
        return -1;
    }

    private Item getItem(String name) {
        if (name == null) return Items.AIR;
        return switch (name) {
            case "Руна" -> Items.FIREWORK_STAR;
            case "Тотем" -> Items.TOTEM_OF_UNDYING;
            case "Шар" -> Items.PLAYER_HEAD;
            case "Гепл" -> Items.GOLDEN_APPLE;
            case "Щит" -> Items.SHIELD;
            default -> Items.AIR;
        };
    }

    private void disableSprint() {
        if (!sprintPaused) {
            Sprint.pushPause(1000);
            sprintPaused = true;
        }

        int stopTicks = isBypass("Grim+") ? 5 : (isBypass("FunTime") ? 6 : 3);
        daunleak.base.module.impl.combat.AttackAura.stoptick = stopTicks;
        InventoryMove.stopTick(stopTicks);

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
        if (!sprintPaused) {
            return;
        }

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
        bypassTicks = 0;
        swapCooldown = 0;
        needSwap = false;
        needVikhrySwap = false;
        targetSlot = -1;
        restoreSprint();
        super.onDisable();
    }
}
