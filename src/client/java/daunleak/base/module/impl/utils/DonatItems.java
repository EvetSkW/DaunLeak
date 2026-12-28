package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.notification.NotificationManager;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

@ModuleInfo(
        name = "Donat Items",
        desc = "Уведомления о поднятии донат предметов игроками в радиусе",
        category = Category.OTHER
)
public class DonatItems extends Module {

    public final SliderSetting radius = new SliderSetting(this, "Радиус", 50.0f, 5.0f, 100.0f, 5.0f);

    private final Map<Integer, ItemStack> itemCache = new HashMap<>();
    private final Map<String, Long> lastNotifyMap = new HashMap<>();

    private static final String[] DONATE_SYMBOLS = {
            "★", "*", "⚡", "$", "⚒", "🔨", "✦", "✪", "✫", "✬", "✭", "✮", "✯",
            "⚔", "🛡", "🗡", "🪓", "🔮", "👑", "💎", "🔱", "🎃", "👻", "☠", "☣", "⚓"
    };

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.level == null || mc.player == null) return;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ItemEntity itemEntity) {
                if (!itemEntity.getItem().isEmpty()) {
                    itemCache.put(entity.getId(), itemEntity.getItem().copy());
                }
            }
        }

        if (itemCache.size() > 500) {
            itemCache.clear();
        }

        long now = System.currentTimeMillis();
        lastNotifyMap.entrySet().removeIf(entry -> now - entry.getValue() > 3000);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) return;
        if (mc.level == null || mc.player == null) return;

        if (event.getPacket() instanceof ClientboundTakeItemEntityPacket packet) {
            int collectorId = packet.getPlayerId();
            int itemId = packet.getItemId();

            Entity collector = mc.level.getEntity(collectorId);
            Entity itemEntity = mc.level.getEntity(itemId);

            double dist = -1.0;
            if (collector != null) {
                dist = mc.player.distanceTo(collector);
            } else if (itemEntity != null) {
                dist = mc.player.distanceTo(itemEntity);
            }

            if (dist >= 0 && dist > radius.getValue()) {
                return;
            }

            ItemStack stack = null;
            if (itemEntity instanceof ItemEntity ie) {
                stack = ie.getItem();
            }
            if (stack == null || stack.isEmpty()) {
                stack = itemCache.get(itemId);
            }

            if (stack == null || stack.isEmpty()) return;

            if (isDonateItem(stack)) {
                String collectorName;
                if (collector == mc.player) {
                    collectorName = "Вы";
                } else if (collector != null) {
                    collectorName = collector.getName().getString();
                } else {
                    collectorName = "Кто-то";
                }

                String cleanName = getOriginalCleanName(stack);
                if (cleanName == null || cleanName.isEmpty()) {
                    cleanName = stack.getHoverName().getString();
                }

                String notifyKey = collectorName + ":" + cleanName;
                long now = System.currentTimeMillis();
                if (lastNotifyMap.containsKey(notifyKey) && (now - lastNotifyMap.get(notifyKey) < 1000)) {
                    return;
                }
                lastNotifyMap.put(notifyKey, now);

                String msg = collectorName + " поднял " + cleanName;
                NotificationManager.send(msg, NotificationManager.Type.INFO, stack);
            }
        }
    }

    public boolean isDonateItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return isSpookyItem(stack) || hasDonateSymbols(stack);
    }

    private boolean isSpookyItem(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag nbt = customData.copyTag();
            if (nbt != null) {
                String nbtStr = nbt.toString().toLowerCase(Locale.ROOT);
                if (nbtStr.contains("spooky") || nbtStr.contains("donat") || nbtStr.contains("donate")) {
                    return true;
                }
            }
        }

        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                String l = line.getString().toLowerCase(Locale.ROOT);
                if (l.contains("spooky") || l.contains("спуки") || l.contains("донат")) {
                    return true;
                }
            }
        }

        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("spooky") || name.contains("спуки");
    }

    private boolean hasDonateSymbols(ItemStack stack) {
        String rawName = stack.getHoverName().getString();
        for (String symbol : DONATE_SYMBOLS) {
            if (rawName.contains(symbol)) {
                return true;
            }
        }
        return false;
    }

    public String getOriginalCleanName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";

        String name = stack.getHoverName().getString();

        name = ChatFormatting.stripFormatting(name);
        if (name == null) return "";

        name = name.replaceAll("(?i)&[0-9a-fk-or]", "")
                   .replaceAll("(?i)&[a-z0-9]{1,2}", "")
                   .replaceAll("[\\u00A7&].", "");

        name = name.replaceAll("\\([^)]*\\)", "").trim();
        name = name.replaceAll("\\[[^\\]]*\\]", "").trim();

        for (String symbol : DONATE_SYMBOLS) {
            name = name.replace(symbol, "");
        }
        name = name.trim();

        name = name.replaceAll("^[\\d\\s]+", "").trim();
        name = name.replaceAll("[\\d\\s]+$", "").trim();

        return name.isEmpty() ? ChatFormatting.stripFormatting(stack.getHoverName().getString()) : name;
    }

    @Override
    public void onDisable() {
        itemCache.clear();
        lastNotifyMap.clear();
        super.onDisable();
    }
}
