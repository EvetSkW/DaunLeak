package daunleak.base.module.impl.player;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;

public enum TrackedItem {
    ENDER_EYE(Items.ENDER_EYE, "Дезка", "дезка", "паучьe око", -1, -1, false),
    FIRE_CHARGE(Items.FIRE_CHARGE, "Огненный шар", "огненный", null, -1, -1, false),
    SUGAR(Items.SUGAR, "Явка", "явка", "световая пыль", -1, -1, false),
    NETHERITE_SCRAP(Items.NETHERITE_SCRAP, "Трапка", "трапка", "обломок незерита", -1, -1, false),
    DRIED_KELP(Items.DRIED_KELP, "Пласт", "пласт", "сушеная ламинария", -1, -1, false),
    BOZHA_AURA(Items.PHANTOM_MEMBRANE, "Бож. аура", "божественная аура", "божественная аура", -1, -1, false),
    SNOWBALL(Items.SNOWBALL, "Снежок", null, null, -1, -1, false),
    SNOWBALL_FREEZE(Items.SNOWBALL, "Ком снега", "заморозка", "заморозка", -1, -1, false),
    CROSSBOW(Items.CROSSBOW, "Арбалет", "арбалет", null, -1, -1, false),
    SHULKER(Items.SHULKER_BOX, "Шалкер", "ящик", null, -1, -1, false),
    POTION_POPPER(Items.SPLASH_POTION, "Поппер", "поппер", null, 16738740, -1, false),
    SVYATAYA_VODA(Items.SPLASH_POTION, "Святая вода", "святая вода", null, 0xFFFFFF, -1, false),
    POTION_GNEVA(Items.SPLASH_POTION, "Зелье Гнева", "зелье гнева", null, 0x993333, -1, false),
    POTION_PALADINA(Items.SPLASH_POTION, "Зелье Палладина", "зелье палладина", null, 65535, -1, false),
    POTION_ASSASINA(Items.SPLASH_POTION, "Зелье Ассасина", "зелье ассасина", null, 0x333333, -1, false),
    POTION_RADIACII(Items.SPLASH_POTION, "Зелье Радиации", "зелье радиации", null, 3329330, -1, false),
    SNOTVORNOE(Items.SPLASH_POTION, "Снотворное", "снотворное", null, 255, -1, false),
    TALIC_MRAKA(Items.TOTEM_OF_UNDYING, "Талисман мрака", "талисман мрака", null, -1, 1, true),
    TALIC_VIHRYA(Items.TOTEM_OF_UNDYING, "Талисман вихря", "талисман вихря", null, -1, 2, true),
    TALIC_DEMONA(Items.TOTEM_OF_UNDYING, "Талисман демона", "талисман демона", null, -1, 3, true),
    TALIC_RAZDORA(Items.TOTEM_OF_UNDYING, "Талисман раздора", "талисман раздора", null, -1, 4, true),
    TALIC_YAROSTI(Items.TOTEM_OF_UNDYING, "Талисман ярости", "талисман ярости", null, -1, 5, false),
    TALIC_KRUSHITELYA(Items.TOTEM_OF_UNDYING, "Талисман крушителя", "талисман крушителя", null, -1, 6, false),
    TALIC_KARATELYA(Items.TOTEM_OF_UNDYING, "Талисман карателя", "талисман карателя", null, -1, 7, false),
    TALIC_TIRANA(Items.TOTEM_OF_UNDYING, "Талисман тирана", "талисман тирана", null, -1, 8, true),
    WIND_CHARGE(Items.WIND_CHARGE, "Заряд ветра", null, null, -1, -1, false),
    ENDER_PEARL(Items.ENDER_PEARL, "Эндер перл", null, null, -1, -1, false),
    CHORUS_FRUIT(Items.CHORUS_FRUIT, "Хорус", null, null, -1, -1, false),
    EXPERIENCE_BOTTLE(Items.EXPERIENCE_BOTTLE, "Бутылка опыта", null, null, -1, -1, false),
    GOLDEN_APPLE(Items.GOLDEN_APPLE, "Золотое яблоко", null, null, -1, -1, false),
    ENCHANTED_GOLDEN_APPLE(Items.ENCHANTED_GOLDEN_APPLE, "Чар. яблоко", null, null, -1, -1, false),
    TOTEM_OF_UNDYING(Items.TOTEM_OF_UNDYING, "Тотем бессмертия", null, null, -1, -1, false),
    JACK_O_LANTERN(Items.JACK_O_LANTERN, "Светильник Джека", null, null, -1, -1, false),
    MACE(Items.MACE, "Булава", null, null, -1, -1, false),
    NETHER_STAR(Items.NETHER_STAR, "Стан", null, null, -1, -1, false),
    POPPED_CHORUS_FRUIT(Items.POPPED_CHORUS_FRUIT, "Трапка 2", null, null, -1, -1, false),
    PRISMARINE_SHARD(Items.PRISMARINE_SHARD, "Взрывная трапка", null, null, -1, -1, false),
    FIRE_CHARGE_HW(Items.FIRE_CHARGE, "Взрывная штука", null, null, -1, -1, false),
    HOLY_SNOW(Items.SNOWBALL, "Ком снега", null, null, -1, -1, false);

    public final Item item;
    public final String displayName;
    public final String nameCheck;
    public final String loreCheck;
    public final int potionColor;
    public final int customModelData;
    public final boolean isSphere;

    private TrackedItem(Item item, String displayName, String nameCheck, String loreCheck, int potionColor, int customModelData, boolean isSphere) {
        this.item = item;
        this.displayName = displayName;
        this.nameCheck = nameCheck != null ? nameCheck.toLowerCase() : null;
        this.loreCheck = loreCheck != null ? loreCheck.toLowerCase() : null;
        this.potionColor = potionColor;
        this.customModelData = customModelData;
        this.isSphere = isSphere;
    }

    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (this.item == Items.SHULKER_BOX ? !(Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock) : stack.getItem() != this.item) {
            return false;
        }
        if (this.customModelData != -1) {
            CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
            if (cmd != null && !cmd.floats().isEmpty() && (int) cmd.floats().getFirst().floatValue() == this.customModelData) {
                return true;
            }
            return this.nameCheck != null && containsIgnoreCase(stack.getHoverName().getString(), this.nameCheck);
        }
        if (this.potionColor != -1) {
            PotionContents pcc = stack.get(DataComponents.POTION_CONTENTS);
            if (pcc != null && pcc.customColor().isPresent() && pcc.customColor().get() == this.potionColor) {
                return true;
            }
            return this.nameCheck != null && containsIgnoreCase(stack.getHoverName().getString(), this.nameCheck);
        }
        if (this.nameCheck != null || this.loreCheck != null) {
            ItemLore lore;
            if (this.nameCheck != null && containsIgnoreCase(stack.getHoverName().getString(), this.nameCheck)) {
                return true;
            }
            if (this.loreCheck != null && (lore = stack.get(DataComponents.LORE)) != null) {
                for (Component line : lore.lines()) {
                    if (!containsIgnoreCase(line.getString(), this.loreCheck)) continue;
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    private static boolean containsIgnoreCase(String source, String query) {
        if (source == null || query == null) {
            return false;
        }
        return source.toLowerCase().contains(query.toLowerCase());
    }

    public static boolean isSphere(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() == Items.PLAYER_HEAD) {
            String name = stack.getHoverName().getString().toLowerCase();
            if (name.contains("сфера")) {
                return true;
            }
            ItemLore lore = stack.get(DataComponents.LORE);
            if (lore != null) {
                for (Component line : lore.lines()) {
                    if (!containsIgnoreCase(line.getString(), "сфера")) continue;
                    return true;
                }
            }
        }
        if (stack.getItem() == Items.TOTEM_OF_UNDYING) {
            CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
            if (cmd != null && !cmd.floats().isEmpty()) {
                return true;
            }
            String name = stack.getHoverName().getString().toLowerCase();
            if (name.contains("талисман") || name.contains("сфера")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPlainTotem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() != Items.TOTEM_OF_UNDYING) {
            return false;
        }
        CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (cmd != null && !cmd.floats().isEmpty()) {
            return false;
        }
        String name = stack.getHoverName().getString().toLowerCase();
        return !name.contains("талисман") && !name.contains("сфера");
    }
}
