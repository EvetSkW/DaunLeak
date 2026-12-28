package daunleak.base.module.impl.combat;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@ModuleInfo(
        name = "AntiBot",
        desc = "Не дает Attack Aura ударить бота",
        category = Category.COMBAT
)
public class AntiBot extends Module {

    public static AntiBot get() {
        return Instance.get(AntiBot.class);
    }

    public final BooleanSetting tabCheck = new BooleanSetting(this, "Проверка в табе", true);
    public final BooleanSetting uuidCheck = new BooleanSetting(this, "Проверка UUID", true);
    public final BooleanSetting invisibleCheck = new BooleanSetting(this, "Невидимые боты", true);

    public static final Set<UUID> BOT_LIST = new HashSet<>();

    @Override
    public void onDisable() {
        BOT_LIST.clear();
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.world == null || mc.player == null) {
            BOT_LIST.clear();
            return;
        }

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof PlayerEntity player && entity != mc.player) {
                if (checkIsBot(player)) {
                    BOT_LIST.add(player.getUuid());
                } else {
                    BOT_LIST.remove(player.getUuid());
                }
            }
        }
    }

    private boolean checkIsBot(PlayerEntity player) {
        if (player.getUuid() == null) return true;

        if (uuidCheck.getValue()) {
            if (player.getUuid().version() == 2 || player.getUuid().toString().startsWith("00000000-0000-")) {
                return true;
            }
        }

        if (tabCheck.getValue() && mc.getNetworkHandler() != null) {
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry == null || entry.getLatency() < 0) {
                return true;
            }
        }

        if (invisibleCheck.getValue() && (player.isInvisible() || player.isInvisibleTo(mc.player)) && !player.isSneaking()) {
            boolean hasInvisPotion = player.hasStatusEffect(StatusEffects.INVISIBILITY);
            AttackAura aura = AttackAura.get();
            boolean auraTargetsInvis = aura != null && aura.isEnabled() && aura.targets.getValue("Невидимок");
            boolean inTab = mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerListEntry(player.getUuid()) != null;

            if (!hasInvisPotion && !(auraTargetsInvis && inTab)) {
                if (mc.player.distanceTo(player) < 3.5) {
                    return true;
                }
            }
        }

        String name = player.getName().getString();
        if (name.startsWith("§") || name.contains("[NPC]") || name.toLowerCase().contains("npc") || name.contains("ЖМИ")) {
            return true;
        }

        return false;
    }

    public static boolean isBot(Entity entity) {
        AntiBot antiBot = get();
        if (antiBot == null || !antiBot.isEnabled()) return false;
        if (!(entity instanceof PlayerEntity player)) return false;
        return BOT_LIST.contains(player.getUuid()) || antiBot.checkIsBot(player);
    }
}
