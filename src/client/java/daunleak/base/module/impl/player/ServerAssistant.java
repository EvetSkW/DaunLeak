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
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.movement.InventoryMove;
import daunleak.base.module.impl.movement.MaceHelper;
import daunleak.base.module.impl.movement.Sprint;
import daunleak.base.module.impl.player.WindHop;
import daunleak.base.utils.notification.NotificationManager;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ChargedProjectiles;

@ModuleInfo(
        name = "ServerHelper",
        category = Category.PLAYER
)
public class ServerAssistant extends Module {

    public static ServerAssistant INSTANCE = new ServerAssistant();

    private final ModeSetting mode = new ModeSetting(this, "Режим", "SpookyTime", "Lony");

    // Lony binds
    private final BindSetting featherKey = new BindSetting(this, "Перышко", -1)
            .setVisible(() -> mode.getValue().equals("Lony"));
    private final BindSetting magmaKey = new BindSetting(this, "Ливалка", -1)
            .setVisible(() -> mode.getValue().equals("Lony"));
    private final BindSetting cryingObsidianKey = new BindSetting(this, "Трапка", -1)
            .setVisible(() -> mode.getValue().equals("Lony"));
    private final BindSetting clayKey = new BindSetting(this, "Ливалка с платформой", -1)
            .setVisible(() -> mode.getValue().equals("Lony"));

    // SpookyTime binds
    private final BindSetting disorientationKey = new BindSetting(this, "Дезориентация", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting trapKey = new BindSetting(this, "Трапка", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting plastKey = new BindSetting(this, "Пласт", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting pilKey = new BindSetting(this, "Явная пыль", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting snegKey = new BindSetting(this, "Снег заморозки", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting auraKey = new BindSetting(this, "Божья аура", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting wrathKey = new BindSetting(this, "Зелье Гнева", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting assassinKey = new BindSetting(this, "Зелье Ассасина", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting sleepKey = new BindSetting(this, "Снотворное", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting radiationKey = new BindSetting(this, "Зелье Радиации", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting paladinKey = new BindSetting(this, "Зелье Палладина", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting holyWaterKey = new BindSetting(this, "Святая Вода", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting fireTornadoKey = new BindSetting(this, "Огненный смерч", -1)
            .setVisible(() -> mode.getValue().equals("SpookyTime"));
    private final BindSetting windChargeKey = new BindSetting(this, "Заряд ветра", -1);

    private final BindSetting crossbowKey = new BindSetting(this, "Арбалет", -1);

    private static final int COLOR_WRATH = 0xFF5555;
    private static final int COLOR_ASSASSIN = 0xFF55FF;
    private static final int COLOR_SLEEP = 0x5555FF;
    private static final int COLOR_RADIATION = 0x55FF55;
    private static final int COLOR_PALADIN = 0x55FFFF;
    private static final int COLOR_HOLY_WATER = 0xFFFFFF;

    private static final Input STOPPED_INPUT = new Input(false, false, false, false, false, false, false);

    public static ItemStack createPotionStack(int color) {
        ItemStack stack = new ItemStack(Items.SPLASH_POTION);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(
                Optional.<Holder<Potion>>empty(),
                Optional.of(color),
                List.<MobEffectInstance>of(),
                Optional.<String>empty()
        ));
        return stack;
    }

    private Item pendingItem;
    private Action pendingAction;
    private int bypassTicks = 0;
    private boolean sprintPaused = false;
    private boolean crossbowPending;

    public ServerAssistant() {
        INSTANCE = this;
    }

    public boolean isSpookyMode() {
        return mode.is("SpookyTime");
    }

    public boolean isLonyMode() {
        return mode.is("Lony");
    }

    public List<HelperBind> getLonyHelperBinds() {
        return List.of(
                new HelperBind("Перышко", null, new ItemStack(Items.FEATHER), featherKey),
                new HelperBind("Ливалка", null, new ItemStack(Items.MAGMA_CREAM), magmaKey),
                new HelperBind("Трапка", null, new ItemStack(Items.CRYING_OBSIDIAN), cryingObsidianKey),
                new HelperBind("Ливалка с платформой", null, new ItemStack(Items.CLAY), clayKey),
                new HelperBind("Заряд ветра", null, new ItemStack(Items.WIND_CHARGE), windChargeKey)
        );
    }

    public List<HelperBind> getSpookyHelperBinds() {
        return List.of(
                new HelperBind("Дезориентация", null, new ItemStack(Items.ENDER_EYE), disorientationKey),
                new HelperBind("Трапка", null, new ItemStack(Items.NETHERITE_SCRAP), trapKey),
                new HelperBind("Пласт", null, new ItemStack(Items.DRIED_KELP), plastKey),
                new HelperBind("Явная пыль", null, new ItemStack(Items.SUGAR), pilKey),
                new HelperBind("Снег заморозки", null, new ItemStack(Items.SNOWBALL), snegKey),
                new HelperBind("Божья аура", null, new ItemStack(Items.PHANTOM_MEMBRANE), auraKey),
                new HelperBind("Зелье Гнева", "гнева", createPotionStack(COLOR_WRATH), wrathKey),
                new HelperBind("Зелье Ассасина", "ассасина", createPotionStack(COLOR_ASSASSIN), assassinKey),
                new HelperBind("Снотворное", "снотворное", createPotionStack(COLOR_SLEEP), sleepKey),
                new HelperBind("Зелье Радиации", "радиации", createPotionStack(COLOR_RADIATION), radiationKey),
                new HelperBind("Зелье Палладина", "палладина", createPotionStack(COLOR_PALADIN), paladinKey),
                new HelperBind("Святая Вода", "святая", createPotionStack(COLOR_HOLY_WATER), holyWaterKey),
                new HelperBind("Огненный смерч", null, new ItemStack(Items.FIRE_CHARGE), fireTornadoKey),
                new HelperBind("Заряд ветра", null, new ItemStack(Items.WIND_CHARGE), windChargeKey)
        );
    }

    public record HelperBind(String name, String query, ItemStack itemStack, BindSetting bind) {
        public Item item() {
            return itemStack.getItem();
        }
        public ItemStack stack() {
            return itemStack;
        }
        public boolean matches(ItemStack stack) {
            if (stack.isEmpty() || stack.getItem() != item()) return false;
            if (query != null) {
                return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query);
            }
            return true;
        }
    }

    public List<HelperBind> getActiveHelperBinds() {
        if (mode.is("Lony")) {
            return getLonyHelperBinds();
        }
        return getSpookyHelperBinds();
    }

    public String resolveHelperBindName(Item item) {
        for (HelperBind bind : getActiveHelperBinds()) {
            if (bind.item() == item) {
                return bind.name();
            }
        }
        return null;
    }

    public int getItemCountForBind(HelperBind bind) {
        if (mc.player == null) return 0;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (bind.matches(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public ItemStack findStackForBind(HelperBind bind) {
        if (mc.player == null) return null;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (bind.matches(stack)) {
                return stack;
            }
        }
        return null;
    }

    @Override
    public void onEnable() {
        pendingItem = null;
        pendingAction = null;
        crossbowPending = false;
        bypassTicks = 0;
        restoreSprint();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        pendingItem = null;
        pendingAction = null;
        crossbowPending = false;
        bypassTicks = 0;
        restoreSprint();
        super.onDisable();
    }

    @EventHandler
    public void onInput(final EventMoveInput e) {
        if (bypassTicks > 0) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onInputDirect(final InputEvent e) {
        if (bypassTicks > 0) {
            if (mc.player == null) return;
            mc.player.setSprinting(false);
            e.inputNone();
        }
    }

    @EventHandler
    public void onBinding(EventKey event) {
        if (mc.gui.screen() != null) return;

        if (event.getKey() == crossbowKey.get()) {
            crossbowPending = true;
        }

        if (mode.getValue().equals("Lony")) {
            if (event.getKey() == featherKey.get()) {
                pendingItem = Items.FEATHER;
            } else if (event.getKey() == magmaKey.get()) {
                pendingItem = Items.MAGMA_CREAM;
            } else if (event.getKey() == cryingObsidianKey.get()) {
                pendingItem = Items.CRYING_OBSIDIAN;
            } else if (event.getKey() == clayKey.get()) {
                pendingItem = Items.CLAY;
            } else if (event.getKey() == windChargeKey.get()) {
                pendingItem = Items.WIND_CHARGE;
            }
            return;
        }

        if (event.getKey() == disorientationKey.get()) {
            pendingAction = Action.DISORIENTATION;
        } else if (event.getKey() == trapKey.get()) {
            pendingAction = Action.TRAP;
        } else if (event.getKey() == plastKey.get()) {
            pendingAction = Action.PLAST;
        } else if (event.getKey() == pilKey.get()) {
            pendingAction = Action.DUST;
        } else if (event.getKey() == snegKey.get()) {
            pendingAction = Action.FREEZE_SNOW;
        } else if (event.getKey() == auraKey.get()) {
            pendingAction = Action.AURA;
        } else if (event.getKey() == wrathKey.get()) {
            pendingAction = Action.WRATH;
        } else if (event.getKey() == assassinKey.get()) {
            pendingAction = Action.ASSASSIN;
        } else if (event.getKey() == sleepKey.get()) {
            pendingAction = Action.SLEEP;
        } else if (event.getKey() == radiationKey.get()) {
            pendingAction = Action.RADIATION;
        } else if (event.getKey() == paladinKey.get()) {
            pendingAction = Action.PALADIN;
        } else if (event.getKey() == holyWaterKey.get()) {
            pendingAction = Action.HOLY_WATER;
        } else if (event.getKey() == fireTornadoKey.get()) {
            pendingAction = Action.FIRE_TORNADO;
        } else if (event.getKey() == windChargeKey.get()) {
            pendingAction = Action.WIND_CHARGE;
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null) {
            pendingItem = null;
            pendingAction = null;
            bypassTicks = 0;
            restoreSprint();
            return;
        }

        if (bypassTicks > 0) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }
            bypassTicks--;

            if (bypassTicks == 1) {
                int originalSlot = mc.player.getInventory().getSelectedSlot();
                if (mode.getValue().equals("Lony") && pendingItem != null) {
                    if (pendingItem == Items.WIND_CHARGE) {
                        useWindCharge(originalSlot);
                    } else {
                        useItemDirectly(pendingItem);
                    }
                    pendingItem = null;
                } else if (pendingAction != null) {
                    if (pendingAction == Action.WIND_CHARGE) {
                        useWindCharge(originalSlot);
                    } else {
                        useAction(pendingAction);
                    }
                    pendingAction = null;
                }
            }

            if (bypassTicks == 0) {
                restoreSprint();
            }
            return;
        }

        if (crossbowPending) {
            crossbowPending = false;
            fireCrossbow();
            return;
        }

        if (pendingAction != null || pendingItem != null) {
            if (pendingAction != null && mc.player.getCooldowns().isOnCooldown(new ItemStack(pendingAction.item))) {
                NotificationManager.send(pendingAction.cooldownText, NotificationManager.Type.WARNING, pendingAction.getStack());
                pendingAction = null;
                return;
            }
            if (pendingItem != null && mc.player.getCooldowns().isOnCooldown(new ItemStack(pendingItem))) {
                String name = getLonyItemDisplayName(pendingItem);
                String prefix = isStarredItem(pendingItem) ? "[★] " : "";
                NotificationManager.send(prefix + name + " находится в кд.", NotificationManager.Type.WARNING, new ItemStack(pendingItem));
                pendingItem = null;
                return;
            }
            disableSprint();
            bypassTicks = 2;
        }
    }

    private void disableSprint() {
        if (sprintPaused) return;
        Sprint.pushPause(1000);
        sprintPaused = true;
        AttackAura.stoptick = 3;
        InventoryMove.stopTick(3);

        if (mc.player != null) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }
        }
    }

    private void restoreSprint() {
        if (!sprintPaused) return;
        sprintPaused = false;
        Sprint.popPause();
    }

    private void runWithStoppedInput(Runnable action) {
        if (mc.player != null && mc.player.connection != null) {
            boolean sprinting = mc.player.isSprinting();
            Input currentInput = mc.player.input != null && mc.player.input.keyPresses != null
                    ? mc.player.input.keyPresses
                    : STOPPED_INPUT;

            mc.player.connection.send(new ServerboundPlayerInputPacket(STOPPED_INPUT));
            if (sprinting) {
                mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
            }

            try {
                action.run();
            } finally {
                mc.player.connection.send(new ServerboundPlayerInputPacket(currentInput));
                if (sprinting) {
                    mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
                }
            }
        } else {
            action.run();
        }
    }

    private void useWindCharge(int originalSlot) {
        if (mc.player == null || mc.gameMode == null || mc.player.connection == null) return;

        boolean standingStill = mc.player.getDeltaMovement().horizontalDistance() < 0.01;
        float pitch = standingStill ? 85.0F : 90.0F;

        boolean used = false;

        // 1. Проверяем руки
        if (mc.player.getMainHandItem().getItem() == Items.WIND_CHARGE) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            used = true;
        } else if (mc.player.getOffhandItem().getItem() == Items.WIND_CHARGE) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            used = true;
        }

        // 2. Ищем в хотбаре (0-8)
        if (!used) {
            int hotbarSlot = -1;
            for (int slot = 0; slot < 9; slot++) {
                if (mc.player.getInventory().getItem(slot).getItem() == Items.WIND_CHARGE) {
                    hotbarSlot = slot;
                    break;
                }
            }
            if (hotbarSlot != -1) {
                if (hotbarSlot != originalSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(hotbarSlot));
                }
                mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
                mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                if (hotbarSlot != originalSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(originalSlot));
                }
                used = true;
            }
        }

        // 3. Ищем в основном инвентаре (9-35)
        if (!used) {
            int invSlot = -1;
            for (int slot = 9; slot < 36; slot++) {
                if (mc.player.getInventory().getItem(slot).getItem() == Items.WIND_CHARGE) {
                    invSlot = slot;
                    break;
                }
            }
            if (invSlot != -1) {
                int tempSlot = findTemporaryHotbarSlot();
                if (tempSlot == -1) tempSlot = (originalSlot == 8 ? 7 : 8);

                int finalTempSlot = tempSlot;
                int finalInvSlot = invSlot;
                runWithStoppedInput(() -> {
                    mc.gameMode.handleContainerInput(0, finalInvSlot, finalTempSlot, ContainerInput.SWAP, mc.player);
                    if (finalTempSlot != originalSlot) {
                        mc.player.connection.send(new ServerboundSetCarriedItemPacket(finalTempSlot));
                    }
                    mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
                    mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                    if (finalTempSlot != originalSlot) {
                        mc.player.connection.send(new ServerboundSetCarriedItemPacket(originalSlot));
                    }
                    mc.gameMode.handleContainerInput(0, finalInvSlot, finalTempSlot, ContainerInput.SWAP, mc.player);
                });
                used = true;
            }
        }

        if (used) {
            NotificationManager.send("Заряд ветра использован.", NotificationManager.Type.INFO, new ItemStack(Items.WIND_CHARGE));

            // Подключение к WindHop: запуск фазы прыжка на следующем тике
            WindHop windHop = WindHop.get();
            if (windHop != null && windHop.isEnabled()) {
                windHop.onWindChargeLaunch();
            }

            // Подключение к MaceHelper: сразу берем булаву в руку
            MaceHelper maceHelper = MaceHelper.get();
            if (maceHelper != null && maceHelper.isEnabled()) {
                maceHelper.onWindChargeUsed(originalSlot);
            }
        } else {
            NotificationManager.send("Заряд ветра нет в инвентаре.", NotificationManager.Type.WARNING, new ItemStack(Items.WIND_CHARGE));
        }
    }

    private void useAction(Action action) {
        if (mc.player == null || mc.gameMode == null) return;

        float pitch = mc.player.getXRot();

        if (matchesAction(mc.player.getMainHandItem(), action)) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, action.getStack());
            return;
        }

        if (matchesAction(mc.player.getOffhandItem(), action)) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, action.getStack());
            return;
        }

        int hotbarSlot = findMatchingSlot(action, 0, 8);
        if (hotbarSlot != -1) {
            useFromHotbarPacket(hotbarSlot, pitch);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, action.getStack());
            return;
        }

        int inventorySlot = findMatchingSlot(action, 9, 35);
        if (inventorySlot != -1) {
            useFromInventoryPacket(inventorySlot, pitch);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, action.getStack());
            return;
        }

        NotificationManager.send(action.failText, NotificationManager.Type.WARNING, action.getStack());
    }

    private void useFromHotbarPacket(int hotbarSlot, float pitch) {
        if (mc.player == null || mc.player.connection == null) return;
        int previousSlot = mc.player.getInventory().getSelectedSlot();

        if (hotbarSlot != previousSlot) {
            mc.player.connection.send(new ServerboundSetCarriedItemPacket(hotbarSlot));
        }

        mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
        mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

        if (hotbarSlot != previousSlot) {
            mc.player.connection.send(new ServerboundSetCarriedItemPacket(previousSlot));
        }
    }

    private void useFromInventoryPacket(int inventorySlot, float pitch) {
        if (mc.player == null || mc.gameMode == null || mc.player.connection == null) return;
        int previousSlot = mc.player.getInventory().getSelectedSlot();
        int tempSlot = findTemporaryHotbarSlot();
        if (tempSlot == -1) tempSlot = (previousSlot == 8 ? 7 : 8);

        int finalTempSlot = tempSlot;
        runWithStoppedInput(() -> {
            mc.gameMode.handleContainerInput(0, inventorySlot, finalTempSlot, ContainerInput.SWAP, mc.player);

            if (finalTempSlot != previousSlot) {
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(finalTempSlot));
            }

            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

            if (finalTempSlot != previousSlot) {
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(previousSlot));
            }

            mc.gameMode.handleContainerInput(0, inventorySlot, finalTempSlot, ContainerInput.SWAP, mc.player);
        });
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

    private int findMatchingSlot(Action action, int start, int end) {
        for (int slot = start; slot <= end; slot++) {
            if (matchesAction(mc.player.getInventory().getItem(slot), action)) {
                return slot;
            }
        }

        return -1;
    }

    private boolean matchesAction(ItemStack stack, Action action) {
        if (stack == null || stack.isEmpty() || stack.getItem() != action.item) {
            return false;
        }

        if (action.query == null || action.query.isEmpty()) {
            return true;
        }

        return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(action.query);
    }

    private boolean isStarredItem(Item item) {
        return item == Items.CRYING_OBSIDIAN;
    }

    private void useItemDirectly(Item item) {
        if (mc.player == null || mc.gameMode == null) return;

        float pitch = mc.player.getXRot();
        String name = getLonyItemDisplayName(item);
        String successText = getLonyItemSuccessText(item);
        String prefix = isStarredItem(item) ? "[★] " : "";
        String failText = prefix + name + " нет в инвентаре.";

        // Проверяем руки
        if (mc.player.getMainHandItem().getItem() == item) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(successText, NotificationManager.Type.INFO, new ItemStack(item));
            return;
        }

        if (mc.player.getOffhandItem().getItem() == item) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(successText, NotificationManager.Type.INFO, new ItemStack(item));
            return;
        }

        // Ищем в хотбаре
        int hotbarSlot = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getItem(slot).getItem() == item) {
                hotbarSlot = slot;
                break;
            }
        }

        if (hotbarSlot != -1) {
            useFromHotbarPacket(hotbarSlot, pitch);
            NotificationManager.send(successText, NotificationManager.Type.INFO, new ItemStack(item));
            return;
        }

        // Ищем в инвентаре
        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (mc.player.getInventory().getItem(slot).getItem() == item) {
                inventorySlot = slot;
                break;
            }
        }

        if (inventorySlot != -1) {
            useFromInventoryPacket(inventorySlot, pitch);
            NotificationManager.send(successText, NotificationManager.Type.INFO, new ItemStack(item));
            return;
        }

        NotificationManager.send(failText, NotificationManager.Type.WARNING, new ItemStack(item));
    }

    private String getLonyItemDisplayName(Item item) {
        if (item == Items.FEATHER) return "Перышко";
        if (item == Items.MAGMA_CREAM) return "Ливалка";
        if (item == Items.CRYING_OBSIDIAN) return "Трапка";
        if (item == Items.CLAY) return "Ливалка с платформой";
        if (item == Items.WIND_CHARGE) return "Заряд ветра";
        return new net.minecraft.world.item.ItemStack(item).getHoverName().getString();
    }

    private String getLonyItemSuccessText(Item item) {
        if (item == Items.FEATHER) return "Перышко использовано.";
        if (item == Items.MAGMA_CREAM) return "Ливалка использована.";
        if (item == Items.CRYING_OBSIDIAN) return "[★] Трапка использована.";
        if (item == Items.CLAY) return "Ливалка с платформой использована.";
        if (item == Items.WIND_CHARGE) return "Заряд ветра использован.";
        return new net.minecraft.world.item.ItemStack(item).getHoverName().getString() + " использован.";
    }

    private void fireCrossbow() {
        if (crossbowKey.get() == -1 || mc.player == null || mc.player.connection == null) return;

        if (mc.player.getCooldowns().isOnCooldown(new ItemStack(Items.CROSSBOW))) {
            NotificationManager.send("Арбалет находится в кд.", NotificationManager.Type.WARNING, new ItemStack(Items.CROSSBOW));
            return;
        }

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.getItem() != Items.CROSSBOW) continue;

            ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
            if (charged == null || charged.isEmpty()) continue;

            int oldSlot = mc.player.getInventory().getSelectedSlot();

            if (slot < 9) {
                if (slot != oldSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
                }
                mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
                mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                if (slot != oldSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(oldSlot));
                }
            } else {
                int tempSlot = findTemporaryHotbarSlot();
                if (tempSlot == -1) tempSlot = (oldSlot == 8 ? 7 : 8);

                int finalTempSlot = tempSlot;
                int finalSlot = slot;
                runWithStoppedInput(() -> {
                    mc.gameMode.handleContainerInput(0, finalSlot, finalTempSlot, ContainerInput.SWAP, mc.player);
                    if (finalTempSlot != oldSlot) {
                        mc.player.connection.send(new ServerboundSetCarriedItemPacket(finalTempSlot));
                    }
                    mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
                    mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                    if (finalTempSlot != oldSlot) {
                        mc.player.connection.send(new ServerboundSetCarriedItemPacket(oldSlot));
                    }
                    mc.gameMode.handleContainerInput(0, finalSlot, finalTempSlot, ContainerInput.SWAP, mc.player);
                });
            }

            NotificationManager.send("Арбалет выстрелил.", NotificationManager.Type.INFO, new ItemStack(Items.CROSSBOW));
            return;
        }

        NotificationManager.send("Арбалет нет в инвентаре.", NotificationManager.Type.WARNING, new ItemStack(Items.CROSSBOW));
    }

    private enum Action {
        DISORIENTATION("дезориентация", "Дезориентация", Items.ENDER_EYE, "[★] Дезориентация использована.", "[★] Дезориентация нет в инвентаре.", "[★] Дезориентация находится в кд.", null),
        TRAP("трапка", "Трапка", Items.NETHERITE_SCRAP, "[★] Трапка использована.", "[★] Трапка нет в инвентаре.", "[★] Трапка находится в кд.", null),
        PLAST("пласт", "Пласт", Items.DRIED_KELP, "[★] Пласт использован.", "[★] Пласт нет в инвентаре.", "[★] Пласт находится в кд.", null),
        DUST("явная пыль", "Явная пыль", Items.SUGAR, "[★] Явная пыль использована.", "[★] Явная пыль нет в инвентаре.", "[★] Явная пыль находится в кд.", null),
        FREEZE_SNOW("заморозка", "Снег заморозки", Items.SNOWBALL, "[★] Снег заморозки использован.", "[★] Снег заморозки нет в инвентаре.", "[★] Снег заморозки находится в кд.", null),
        AURA("божья", "Божья аура", Items.PHANTOM_MEMBRANE, "[★] Божья аура использована.", "[★] Божья аура нет в инвентаре.", "[★] Божья аура находится в кд.", null),
        WRATH("гнева", "Зелье Гнева", Items.SPLASH_POTION, "[★] Зелье Гнева использовано.", "[★] Зелье Гнева нет в инвентаре.", "[★] Зелье Гнева находится в кд.", createPotionStack(COLOR_WRATH)),
        ASSASSIN("ассасина", "Зелье Ассасина", Items.SPLASH_POTION, "[★] Зелье Ассасина использовано.", "[★] Зелье Ассасина нет в инвентаре.", "[★] Зелье Ассасина находится в кд.", createPotionStack(COLOR_ASSASSIN)),
        SLEEP("снотворное", "Снотворное", Items.SPLASH_POTION, "[★] Снотворное использовано.", "[★] Снотворное нет в инвентаре.", "[★] Снотворное находится в кд.", createPotionStack(COLOR_SLEEP)),
        RADIATION("радиации", "Зелье Радиации", Items.SPLASH_POTION, "[★] Зелье Радиации использовано.", "[★] Зелье Радиации нет в инвентаре.", "[★] Зелье Радиации находится в кд.", createPotionStack(COLOR_RADIATION)),
        PALADIN("палладина", "Зелье Палладина", Items.SPLASH_POTION, "[★] Зелье Палладина использовано.", "[★] Зелье Палладина нет в инвентаре.", "[★] Зелье Палладина находится в кд.", createPotionStack(COLOR_PALADIN)),
        HOLY_WATER("святая", "Святая вода", Items.SPLASH_POTION, "[★] Святая вода использована.", "[★] Святая вода нет в инвентаре.", "[★] Святая вода находится в кд.", createPotionStack(COLOR_HOLY_WATER)),
        FIRE_TORNADO("огненный", "Огненный смерч", Items.FIRE_CHARGE, "[★] Огненный смерч использован.", "[★] Огненный смерч нет в инвентаре.", "[★] Огненный смерч находится в кд.", null),
        WIND_CHARGE("", "Заряд ветра", Items.WIND_CHARGE, "Заряд ветра использован.", "Заряд ветра нет в инвентаре.", "Заряд ветра находится в кд.", null);

        private final String query;
        private final String displayName;
        private final Item item;
        private final String successText;
        private final String failText;
        private final String cooldownText;
        private final ItemStack customStack;

        Action(String query, String displayName, Item item, String successText, String failText, String cooldownText, ItemStack customStack) {
            this.query = query;
            this.displayName = displayName;
            this.item = item;
            this.successText = successText;
            this.failText = failText;
            this.cooldownText = cooldownText;
            this.customStack = customStack;
        }

        public ItemStack getStack() {
            return customStack != null ? customStack.copy() : new ItemStack(item);
        }
    }
}
