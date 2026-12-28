package daunleak.base.module.impl.utils;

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
import daunleak.base.module.impl.movement.Sprint;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.notification.NotificationManager;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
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
        desc = "Полезные утилиты под популярные сервера",
        category = Category.PLAYER
)
public class ServerHelper extends Module {

    public static ServerHelper INSTANCE = new ServerHelper();

    private final ModeSetting mode = new ModeSetting(this, "Режим", "Умный", "SpookyTime", "FunTime", "Grim+", "Lony");

    private final BindSetting featherKey = new BindSetting(this, "Перышко", -1)
            .setVisible(this::isLonyMode);

    private final BindSetting magmaKey = new BindSetting(this, "Ливалка", -1)
            .setVisible(this::isLonyMode);

    private final BindSetting cryingObsidianKey = new BindSetting(this, "Трапка", -1)
            .setVisible(this::isLonyMode);

    private final BindSetting clayKey = new BindSetting(this, "Ливалка с платформой", -1)
            .setVisible(this::isLonyMode);

    private final BindSetting disorientationKey = new BindSetting(this, "Дезориентация", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting trapKey = new BindSetting(this, "Трапка", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting plastKey = new BindSetting(this, "Пласт", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting pilKey = new BindSetting(this, "Явная пыль", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting snegKey = new BindSetting(this, "Снег заморозки", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting windChargeKey = new BindSetting(this, "Заряд ветра", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting auraKey = new BindSetting(this, "Божья аура", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting wrathKey = new BindSetting(this, "Зелье Гнева", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting assassinKey = new BindSetting(this, "Зелье Ассасина", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting sleepKey = new BindSetting(this, "Снотворное", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting radiationKey = new BindSetting(this, "Зелье Радиации", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting paladinKey = new BindSetting(this, "Зелье Палладина", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting holyWaterKey = new BindSetting(this, "Святая Вода", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting fireTornadoKey = new BindSetting(this, "Огненный смерч", -1)
            .setVisible(() -> mode.is("Умный") || isSpookyMode() || isFunTimeMode() || isGrimMode());

    private final BindSetting crossbowKey = new BindSetting(this, "Арбалет", -1);
    private static final int COLOR_WRATH = 0xFF5555;
    private static final int COLOR_ASSASSIN = 0xFF55FF;
    private static final int COLOR_SLEEP = 0x5555FF;
    private static final int COLOR_RADIATION = 0x55FF55;
    private static final int COLOR_PALADIN = 0x55FFFF;
    private static final int COLOR_HOLY_WATER = 0xFFFFFF;

    private static ItemStack createPotionStack(int color) {
        ItemStack stack = new ItemStack(Items.SPLASH_POTION);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.<Holder<Potion>>empty(), Optional.of(color), List.<MobEffectInstance>of(), Optional.<String>empty()));
        return stack;
    }

    private Item pendingItem;
    private Action pendingAction;
    private int bypassTicks = 0;
    private boolean sprintPaused = false;
    private boolean crossbowPending;

    public String getEffectiveMode() {
        if (mode.is("Умный")) {
            String smart = ServerUtil.getSmartBypass();
            if (smart.equalsIgnoreCase("Grim+")) return "Grim+";
            if (smart.equalsIgnoreCase("FunTime")) return "FunTime";
            if (smart.equalsIgnoreCase("SpookyTime")) return "SpookyTime";
            return "SpookyTime";
        }
        return mode.getValue();
    }

    public boolean isSpookyMode() {
        return getEffectiveMode().equalsIgnoreCase("SpookyTime");
    }

    public boolean isFunTimeMode() {
        return getEffectiveMode().equalsIgnoreCase("FunTime");
    }

    public boolean isGrimMode() {
        return getEffectiveMode().equalsIgnoreCase("Grim+");
    }

    public boolean isLonyMode() {
        return getEffectiveMode().equalsIgnoreCase("Lony");
    }

    public List<HelperBind> getLonyHelperBinds() {
        return List.of(
                new HelperBind("Перышко", null, new ItemStack(Items.FEATHER), featherKey),
                new HelperBind("Ливалка", null, new ItemStack(Items.MAGMA_CREAM), magmaKey),
                new HelperBind("Трапка", null, new ItemStack(Items.CRYING_OBSIDIAN), cryingObsidianKey),
                new HelperBind("Ливалка с платформой", null, new ItemStack(Items.CLAY), clayKey)
        );
    }

    public List<HelperBind> getSpookyHelperBinds() {
        return List.of(
                new HelperBind("Дезориентация", null, new ItemStack(Items.ENDER_EYE), disorientationKey),
                new HelperBind("Трапка", null, new ItemStack(Items.NETHERITE_SCRAP), trapKey),
                new HelperBind("Пласт", null, new ItemStack(Items.DRIED_KELP), plastKey),
                new HelperBind("Явная пыль", null, new ItemStack(Items.SUGAR), pilKey),
                new HelperBind("Снег заморозки", null, new ItemStack(Items.SNOWBALL), snegKey),
                new HelperBind("Заряд ветра", null, new ItemStack(Items.WIND_CHARGE), windChargeKey),
                new HelperBind("Божья аура", null, new ItemStack(Items.PHANTOM_MEMBRANE), auraKey),
                new HelperBind("Зелье Гнева", "гнева", createPotionStack(COLOR_WRATH), wrathKey),
                new HelperBind("Зелье Ассасина", "ассасина", createPotionStack(COLOR_ASSASSIN), assassinKey),
                new HelperBind("Снотворное", "снотворное", createPotionStack(COLOR_SLEEP), sleepKey),
                new HelperBind("Зелье Радиации", "радиации", createPotionStack(COLOR_RADIATION), radiationKey),
                new HelperBind("Зелье Палладина", "палладина", createPotionStack(COLOR_PALADIN), paladinKey),
                new HelperBind("Святая Вода", "святая", createPotionStack(COLOR_HOLY_WATER), holyWaterKey),
                new HelperBind("Огненный смерч", null, new ItemStack(Items.FIRE_CHARGE), fireTornadoKey)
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

        if (mode.is("Lony")) {
            if (event.getKey() == featherKey.get()) {
                pendingItem = Items.FEATHER;
            } else if (event.getKey() == magmaKey.get()) {
                pendingItem = Items.MAGMA_CREAM;
            } else if (event.getKey() == cryingObsidianKey.get()) {
                pendingItem = Items.CRYING_OBSIDIAN;
            } else if (event.getKey() == clayKey.get()) {
                pendingItem = Items.CLAY_BALL;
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
        } else if (event.getKey() == windChargeKey.get()) {
            pendingAction = Action.WIND_CHARGE;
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
                if (mode.is("Lony") && pendingItem != null) {
                    useItemDirectly(pendingItem);
                    pendingItem = null;
                } else if (pendingAction != null) {
                    useAction(pendingAction);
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
                NotificationManager.send("У предмета " + pendingAction.cooldownName + " есть кд", NotificationManager.Type.WARNING, getCategory().getIcon());
                pendingAction = null;
                return;
            }
            if (pendingItem != null && mc.player.getCooldowns().isOnCooldown(new ItemStack(pendingItem))) {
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

    private void useAction(Action action) {
        if (mc.player == null || mc.gameMode == null) return;

        float pitch = mc.player.getXRot();

        if (matchesAction(mc.player.getMainHandItem(), action)) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, getCategory().getIcon());
            return;
        }

        if (matchesAction(mc.player.getOffhandItem(), action)) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, getCategory().getIcon());
            return;
        }

        int hotbarSlot = findMatchingSlot(action, 0, 8);
        if (hotbarSlot != -1) {
            useFromHotbarPacket(hotbarSlot, pitch);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, getCategory().getIcon());
            return;
        }

        int inventorySlot = findMatchingSlot(action, 9, 35);
        if (inventorySlot != -1) {
            useFromInventoryPacket(inventorySlot, pitch);
            NotificationManager.send(action.successText, NotificationManager.Type.INFO, getCategory().getIcon());
            return;
        }

        NotificationManager.send(action.failText, NotificationManager.Type.WARNING, getCategory().getIcon());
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

        mc.gameMode.handleContainerInput(0, inventorySlot, tempSlot, ContainerInput.SWAP, mc.player);

        if (tempSlot != previousSlot) {
            mc.player.connection.send(new ServerboundSetCarriedItemPacket(tempSlot));
        }

        mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
        mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

        if (tempSlot != previousSlot) {
            mc.player.connection.send(new ServerboundSetCarriedItemPacket(previousSlot));
        }

        mc.gameMode.handleContainerInput(0, inventorySlot, tempSlot, ContainerInput.SWAP, mc.player);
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

    private void fireCrossbow() {
        if (crossbowKey.get() == -1 || mc.player == null || mc.player.connection == null) return;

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
                for (int i = 0; i < 5; i++) {
                    mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
                }
                mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                if (slot != oldSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(oldSlot));
                }
            } else {
                int tempSlot = findTemporaryHotbarSlot();
                if (tempSlot == -1) tempSlot = (oldSlot == 8 ? 7 : 8);

                mc.gameMode.handleContainerInput(0, slot, tempSlot, ContainerInput.SWAP, mc.player);
                if (tempSlot != oldSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(tempSlot));
                }
                for (int i = 0; i < 5; i++) {
                    mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
                }
                mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                if (tempSlot != oldSlot) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(oldSlot));
                }
                mc.gameMode.handleContainerInput(0, slot, tempSlot, ContainerInput.SWAP, mc.player);
            }

            NotificationManager.send("Выстрелил из арбалета!", NotificationManager.Type.INFO, getCategory().getIcon());
            return;
        }

        NotificationManager.send("Заряженный арбалет не найден!", NotificationManager.Type.WARNING, getCategory().getIcon());
    }

    private void useItemDirectly(Item item) {
        if (mc.player == null || mc.gameMode == null) return;

        float pitch = mc.player.getXRot();

        if (mc.player.getMainHandItem().getItem() == item) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            return;
        }

        if (mc.player.getOffhandItem().getItem() == item) {
            mc.player.connection.send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, mc.player.getYRot(), pitch));
            mc.player.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            return;
        }

        int hotbarSlot = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getItem(slot).getItem() == item) {
                hotbarSlot = slot;
                break;
            }
        }

        if (hotbarSlot != -1) {
            useFromHotbarPacket(hotbarSlot, pitch);
            return;
        }

        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (mc.player.getInventory().getItem(slot).getItem() == item) {
                inventorySlot = slot;
                break;
            }
        }

        if (inventorySlot != -1) {
            useFromInventoryPacket(inventorySlot, pitch);
        }
    }

    private enum Action {
        DISORIENTATION("дезориентация", "дезориентации", Items.ENDER_EYE, "Использовал дезориентацию!", "Дезориентация не найдена!"),
        TRAP("трапка", "трапки", Items.NETHERITE_SCRAP, "Использовал трапку!", "Трапка не найдена!"),
        PLAST("пласт", "пласта", Items.DRIED_KELP, "Использовал пласт!", "Пласт не найден!"),
        DUST("явная пыль", "пыли", Items.SUGAR, "Использовал пыль!", "Пыль не найдена!"),
        FREEZE_SNOW("заморозка", "снега", Items.SNOWBALL, "Использовал снег!", "Снег не найден!"),
        WIND_CHARGE("", "заряда ветра", Items.WIND_CHARGE, "Использовал заряд ветра!", "Заряд ветра не найден!"),
        AURA("божья", "ауры", Items.PHANTOM_MEMBRANE, "Использовал ауру!", "Аура не найдена!"),
        WRATH("гнева", "зелья гнева", Items.SPLASH_POTION, "Использовал зелье гнева!", "Зелье гнева не найдено!"),
        ASSASSIN("ассасина", "зелья ассасина", Items.SPLASH_POTION, "Использовал зелье ассасина!", "Зелье ассасина не найдено!"),
        SLEEP("снотворное", "снотворного", Items.SPLASH_POTION, "Использовал снотворное!", "Снотворное не найдено!"),
        RADIATION("радиации", "зелья радиации", Items.SPLASH_POTION, "Использовал зелье радиации!", "Зелье радиации не найдено!"),
        PALADIN("палладина", "зелья палладина", Items.SPLASH_POTION, "Использовал зелье палладина!", "Зелье палладина не найдено!"),
        HOLY_WATER("святая", "святой воды", Items.SPLASH_POTION, "Использовал святую воду!", "Святая вода не найдена!"),
        FIRE_TORNADO("огненный", "огненного смерча", Items.FIRE_CHARGE, "Использовал огненный смерч!", "Огненный смерч не найден!");

        private final String query;
        private final String cooldownName;
        private final Item item;
        private final String successText;
        private final String failText;

        Action(String query, String cooldownName, Item item, String successText, String failText) {
            this.query = query;
            this.cooldownName = cooldownName;
            this.item = item;
            this.successText = successText;
            this.failText = failText;
        }
    }
}
