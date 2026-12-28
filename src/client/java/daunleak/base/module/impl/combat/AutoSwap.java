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
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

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
        if (mc.currentScreen != null) return;
        if (mc.player == null || mc.world == null) return;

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
            e.setInput(new PlayerInput(false, false, false, false, false, false, false));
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
        if (mc.player == null || mc.world == null) return;

        if (swapCooldown > 0) {
            swapCooldown--;
        }

        if (isBypass("Grim+") && grimStage > 0) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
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
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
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

            Item offhand = mc.player.getOffHandStack().getItem();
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
        if (mc.player == null || mc.interactionManager == null) return;
        if (grimTargetSlot >= 9 && grimTargetSlot <= 35) {
            mc.interactionManager.clickSlot(0, grimTargetSlot, originalSelectedSlot, SlotActionType.SWAP, mc.player);
            grimSwappedInventory = true;
        } else if (grimTargetSlot >= 36 && grimTargetSlot <= 44) {
            int hotbarIndex = grimTargetSlot - 36;
            if (hotbarIndex != originalSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(hotbarIndex);
                if (mc.player.networkHandler != null) {
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(hotbarIndex));
                }
                grimChangedSelectedSlot = true;
            }
        }
    }

    private void executeGrimStep2() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ORIGIN,
                Direction.DOWN
        ));
    }

    private void executeGrimStep3() {
        if (mc.player == null || mc.interactionManager == null) return;
        if (grimSwappedInventory) {
            mc.interactionManager.clickSlot(0, grimTargetSlot, originalSelectedSlot, SlotActionType.SWAP, mc.player);
        }
    }

    private void executeGrimStep4() {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(originalSelectedSlot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(originalSelectedSlot));
            }
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
        }
        targetSlot = -1;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private void resetGrim() {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (grimSwappedInventory && grimStage == 2 && mc.interactionManager != null) {
                mc.interactionManager.clickSlot(0, grimTargetSlot, originalSelectedSlot, SlotActionType.SWAP, mc.player);
            }
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(originalSelectedSlot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(originalSelectedSlot));
            }
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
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

        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
        }

        targetSlot = -1;
    }

    private void doSwap(int slot) {
        if (mc.player == null || mc.interactionManager == null) return;
        if (slot >= 36 && slot <= 44) {
            int hotbarSlot = slot - 36;
            mc.interactionManager.clickSlot(0, 45, hotbarSlot, SlotActionType.SWAP, mc.player);
        } else {
            mc.interactionManager.clickSlot(0, slot, 0, SlotActionType.SWAP, mc.player);
            mc.interactionManager.clickSlot(0, 45, 0, SlotActionType.SWAP, mc.player);
            mc.interactionManager.clickSlot(0, slot, 0, SlotActionType.SWAP, mc.player);
        }
    }

    private int findVikhrySlot() {
        if (mc.player == null) return -1;
        for (int i = 9; i < 45; i++) {
            ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
            if (stack.getItem() == Items.TOTEM_OF_UNDYING || stack.getItem() == Items.PLAYER_HEAD || stack.getItem() == Items.FIREWORK_STAR) {
                String name = stack.getName().getString();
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
            ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
            if (stack.getItem() == item) {

                if (shouldIgnoreRegular && !stack.hasEnchantments() && !stack.hasGlint()) {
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
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
            }
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, false, false)));
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            }
        }
    }

    private void restoreSprint() {
        if (!sprintPaused) {
            return;
        }

        sprintPaused = false;
        Sprint.popPause();
        if (mc.player != null && mc.player.networkHandler != null && mc.player.input != null) {
            mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(mc.player.input.playerInput));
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
