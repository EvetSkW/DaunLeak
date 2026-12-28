package daunleak.base.module.impl.combat;

import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.InputEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;

@ModuleInfo(
        name = "Auto Totem",
        desc = "Автоматически держит тотем в руке",
        category = Category.COMBAT
)
public class AutoTotem extends Module {

    public static AutoTotem INSTANCE;

    private final SliderSetting health = new SliderSetting(this, "Здоровье", 4.0f, 1.0f, 20.0f, 0.1f);
    private final SliderSetting healthOnElytra = new SliderSetting(this, "Здоровье на элитре", 11.0f, 1.0f, 20.0f, 0.1f);
    private final BooleanSetting saveEnchanted = new BooleanSetting(this, "Сохранять зачарованный", false);
    private final BooleanSetting crystalsCheck = new BooleanSetting(this, "Работать на кристалы", false);
    private final SliderSetting crystalDistance = new SliderSetting(this, "Дистанция до кристала", 8.0f, 1.0f, 20.0f, 1.0f)
            .setVisible(() -> crystalsCheck.getValue());
    private final BooleanSetting reactCrystalHand = new BooleanSetting(this, "Кристал в руке", false);
    private final BooleanSetting reactMace = new BooleanSetting(this, "Проверка на булаву", false);
    private final SliderSetting maceDistance = new SliderSetting(this, "Дистанция до булавы", 10.0f, 1.0f, 20.0f, 1.0f)
            .setVisible(() -> reactMace.getValue());
    private final BooleanSetting reactFall = new BooleanSetting(this, "Падение", false);
    private final SliderSetting fallDistance = new SliderSetting(this, "Блоков падения", 3.0f, 1.0f, 20.0f, 1.0f)
            .setVisible(() -> reactFall.getValue());
    private final ModeSetting bypass = new ModeSetting(this, "Обход", "Умный", "SpookyTime", "FunTime", "Grim+", "Обычный");
    private final BooleanSetting returnItem = new BooleanSetting(this, "Возвращать предмет", true);
    private final SliderSetting returnDelay = new SliderSetting(this, "Возврат предмета", 500.0f, 0.0f, 2000.0f, 10.0f)
            .setVisible(() -> returnItem.getValue());
    private final BooleanSetting test = new BooleanSetting(this, "test", false)
            .setVisible(() -> returnItem.getValue());

    private int swapBackSlot = -1;
    private String savedItemName = null;
    private Item savedItem = null;
    private int swapCooldown;
    private int bypassTicks;
    private boolean sprintPaused;
    private int targetSlot = -1;
    private long lastDangerTime;

    private int grimStage = 0;
    private int grimTargetSlot = -1;
    private int originalSelectedSlot = -1;
    private boolean grimSwappedInventory = false;
    private boolean grimChangedSelectedSlot = false;

    public AutoTotem() {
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

        if (swapCooldown > 0) return;

        updateSwap();
    }

    public boolean condition() {
        if (mc.player == null) return false;
        if (mc.player.isCreative() || mc.player.isSpectator()) return false;

        float hp = mc.player.getHealth();
        if (hp <= health.getValue()) return true;

        if (hp <= healthOnElytra.getValue()
                && mc.player.getItemBySlot(EquipmentSlot.CHEST).getItem() == Items.ELYTRA)
            return true;

        if (crystalsCheck.getValue()) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof EndCrystal)) continue;
                double dist = mc.player.getEyePosition().distanceTo(entity.getBoundingBox().getCenter());
                if (dist <= crystalDistance.getValue()) return true;
            }
        }

        if (reactCrystalHand.getValue()) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof Player player)) continue;
                if (player == mc.player) continue;
                if (mc.player.distanceTo(player) > 10) continue;
                if (player.getMainHandItem().getItem() == Items.END_CRYSTAL
                        || player.getOffhandItem().getItem() == Items.END_CRYSTAL)
                    return true;
            }
        }

        if (reactMace.getValue()) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof Player player)) continue;
                if (player == mc.player) continue;
                if (player.getY() <= mc.player.getY()) continue;
                if (mc.player.distanceTo(player) > maceDistance.getValue()) continue;
                if (isMace(player.getMainHandItem()) || isMace(player.getOffhandItem())) {
                    return true;
                }
            }
        }

        if (reactFall.getValue()) {
            if (mc.player.fallDistance >= fallDistance.getValue()) return true;
        }

        return false;
    }

    public boolean isDanger() {
        return isEnabled() && condition();
    }

    public boolean isSwapping() {
        return isEnabled() && (targetSlot != -1 || grimStage > 0 || bypassTicks > 0);
    }

    private boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    private boolean hasTotemInOffhand() {
        return mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
    }

    private boolean hasEnchantedInOffhand() {
        var stack = mc.player.getOffhandItem();
        return (stack.is(Items.TOTEM_OF_UNDYING) || stack.is(Items.FIREWORK_STAR))
                && stack.isEnchanted();
    }

    private int findTotemSlot() {
        for (int i = 9; i <= 44; i++) {
            var stack = mc.player.inventoryMenu.getSlot(i).getItem();
            if (stack.is(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    private int findRegularTotemSlot() {
        for (int i = 9; i <= 44; i++) {
            var stack = mc.player.inventoryMenu.getSlot(i).getItem();
            if (stack.is(Items.TOTEM_OF_UNDYING) && !stack.isEnchanted()) {
                return i;
            }
        }
        return -1;
    }

    private int findEmptyOrTotemSlot() {
        int totemSlot = findTotemSlot();
        if (totemSlot != -1) return totemSlot;

        for (int i = 9; i <= 44; i++) {
            var stack = mc.player.inventoryMenu.getSlot(i).getItem();
            if (stack.isEmpty()) return i;
        }
        return -1;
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

    private void updateSwap() {
        if (targetSlot != -1 || grimStage > 0) return;

        boolean cond = condition();

        if (cond) {
            lastDangerTime = System.currentTimeMillis();
        }

        if (saveEnchanted.getValue() && hasEnchantedInOffhand() && cond) {
            int regularTotemSlot = findRegularTotemSlot();
            if (regularTotemSlot != -1) {
                if (swapBackSlot == -1) {
                    ItemStack offhand = mc.player.getOffhandItem();
                    if (!offhand.isEmpty()) {
                        savedItemName = offhand.getHoverName().getString();
                        savedItem = offhand.getItem();
                    } else {
                        savedItemName = null;
                        savedItem = null;
                    }
                    swapBackSlot = regularTotemSlot;
                }

                triggerSwap(regularTotemSlot);
                return;
            }
            return;
        }

        if (cond && !hasTotemInOffhand()) {
            int totemSlot = findTotemSlot();
            if (totemSlot == -1) return;

            if (AttackAura.get() != null && AttackAura.get().isMaxDamageSwapping()) {
                AttackAura.get().abortMaxDamageSwap();
            }

            if (swapBackSlot == -1) {
                ItemStack offhand = mc.player.getOffhandItem();
                if (!offhand.isEmpty()) {
                    savedItemName = offhand.getHoverName().getString();
                    savedItem = offhand.getItem();
                } else {
                    savedItemName = null;
                    savedItem = null;
                }
                swapBackSlot = offhand.isEmpty() ? -2 : totemSlot;
            }

            triggerSwap(totemSlot);
            return;
        }

        if (!cond && swapBackSlot != -1) {
            if (!returnItem.getValue()) {
                swapBackSlot = -1;
                savedItemName = null;
                savedItem = null;
                return;
            }

            if (System.currentTimeMillis() - lastDangerTime >= returnDelay.getValue().longValue()) {
                int slotToReturn = findReturnSlot();
                swapBackSlot = -1;
                savedItemName = null;
                savedItem = null;

                if (slotToReturn != -1) {
                    triggerSwap(slotToReturn);
                }
            }
        }
    }

    private int findReturnSlot() {
        if (mc.player == null) return -1;

        if (test.getValue()) {
            if (savedItem != null) {

                if (swapBackSlot >= 9 && swapBackSlot <= 44) {
                    ItemStack stackInSlot = mc.player.inventoryMenu.getSlot(swapBackSlot).getItem();
                    if (stackInSlot.getItem() == savedItem && (savedItemName == null || stackInSlot.getHoverName().getString().equals(savedItemName))) {
                        return swapBackSlot;
                    }
                }

                if (savedItemName != null) {
                    for (int i = 9; i <= 44; i++) {
                        ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                        if (stack.getItem() == savedItem && stack.getHoverName().getString().equals(savedItemName)) {
                            return i;
                        }
                    }
                }

                for (int i = 9; i <= 44; i++) {
                    ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                    if (stack.getItem() == savedItem) {
                        return i;
                    }
                }
            } else if (swapBackSlot == -2) {
                int emptyOrTotemSlot = findEmptyOrTotemSlot();
                if (emptyOrTotemSlot != -1 && hasTotemInOffhand()) {
                    return emptyOrTotemSlot;
                }
            }
            return -1;
        }

        if (swapBackSlot >= 9 && swapBackSlot <= 44) {
            return swapBackSlot;
        } else {
            int emptyOrTotemSlot = findEmptyOrTotemSlot();
            if (emptyOrTotemSlot != -1 && hasTotemInOffhand()) {
                return emptyOrTotemSlot;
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
        AttackAura.stoptick = stopTicks;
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
    public void onEnable() {
        swapCooldown = 0;
        swapBackSlot = -1;
        savedItemName = null;
        savedItem = null;
        bypassTicks = 0;
        targetSlot = -1;
        sprintPaused = false;
        lastDangerTime = 0;
        resetGrim();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (grimStage > 0) {
            resetGrim();
        }
        swapCooldown = 0;
        swapBackSlot = -1;
        savedItemName = null;
        savedItem = null;
        bypassTicks = 0;
        targetSlot = -1;
        lastDangerTime = 0;
        restoreSprint();
        super.onDisable();
    }
}
