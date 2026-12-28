package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.notification.NotificationManager;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "Totem Tracker",
        desc = "Подсчёт и оповещение о потраченных тотемах",
        category = Category.OTHER,
        autoEnabled = true
)
public class TotemTracker extends Module {

    public static TotemTracker INSTANCE = new TotemTracker();

    public final BooleanSetting notification = new BooleanSetting(this, "Уведомления", true);
    public final BooleanSetting chat = new BooleanSetting(this, "В чат", false);

    public TotemTracker() {
        INSTANCE = this;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getType() != EventPacket.Type.RECEIVE || event.getPacket() == null) return;
        if (!(event.getPacket() instanceof ClientboundEntityEventPacket packet)) return;
        if (mc.level == null) return;

        // Status 35: USE_TOTEM_OF_UNDYING
        if (packet.getEventId() == 35) {
            Entity entity = packet.getEntity(mc.level);
            if (entity instanceof LivingEntity living) {
                ItemStack main = living.getMainHandItem();
                ItemStack off = living.getOffhandItem();
                ItemStack totem = null;

                if (main != null && main.is(Items.TOTEM_OF_UNDYING)) {
                    totem = main;
                } else if (off != null && off.is(Items.TOTEM_OF_UNDYING)) {
                    totem = off;
                }

                boolean enchanted = isEnchanted(totem);
                String name = (living instanceof Player player)
                        ? player.getName().getString()
                        : living.getName().getString();

                if (notification.getValue()) {
                    String notifText = name + (enchanted ? " лишился зачарованного тотема" : " лишился тотема");
                    ItemStack iconStack = new ItemStack(Items.TOTEM_OF_UNDYING);
                    if (enchanted) {
                        iconStack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                    }
                    NotificationManager.send(notifText, NotificationManager.Type.INFO, iconStack);
                }

                if (chat.getValue()) {
                    String totemColor = enchanted ? "§a" : "§c";
                    String typeText = enchanted ? "зачарованный" : "не зачарованный";
                    ChatUtils.addChatMessage("Игрок " + name + "§f потерял " + totemColor + typeText + "§f тотем");
                }
            }
        }
    }

    public static boolean isEnchanted(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isEnchanted()) return true;
        if (stack.hasFoil()) return true;
        if (stack.has(DataComponents.ENCHANTMENTS)) {
            var enchants = stack.get(DataComponents.ENCHANTMENTS);
            if (enchants != null && !enchants.isEmpty()) return true;
        }
        if (stack.has(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)) {
            Boolean glint = stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
            if (Boolean.TRUE.equals(glint)) return true;
        }
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (name.contains("зачар") || name.contains("чар") || name.contains("ench")) {
                return true;
            }
        }
        return false;
    }
}
