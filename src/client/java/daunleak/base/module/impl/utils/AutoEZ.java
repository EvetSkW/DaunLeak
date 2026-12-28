package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import daunleak.base.module.impl.combat.AttackAura;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import daunleak.base.utils.math.InputCodes;

@ModuleInfo(
        name = "AutoEZ",
        desc = "Автоматическое победное сообщение в чат после убийства",
        category = Category.OTHER,
        key = InputCodes.KEY_R
)
public class AutoEZ extends Module {

    public static final AutoEZ INSTANCE = new AutoEZ();

    private final StringSetting message = new StringSetting(this, "Сообщение",
            "!%name% Ты был убит своим повелителем CrushG3n гетай Exclsuive ds: atxjs");
    private final BooleanSetting ignoreNakedOrInvis = new BooleanSetting(this, "Не работать на голяков или инвизок", false);

    private LivingEntity prevTarget = null;
    private boolean wasNakedOrInvis = false;

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null) {
            return;
        }

        LivingEntity current = AttackAura.target;

        if (current instanceof Player player) {
            wasNakedOrInvis = isNakedOrInvis(player);
        }

        if (prevTarget != null && current == null) {
            if (!prevTarget.isAlive() && prevTarget instanceof Player player) {
                boolean targetIsNakedOrInvis = wasNakedOrInvis || isNakedOrInvis(player);
                if (!ignoreNakedOrInvis.getValue() || !targetIsNakedOrInvis) {
                    String name = player.getName().getString();
                    String msg = message.getValue().replace("%name%", name);
                    mc.player.connection.sendChat(msg);
                }
            }
            wasNakedOrInvis = false;
        }

        prevTarget = current;
    }

    private boolean isNakedOrInvis(Player player) {
        if (player.isInvisible() || player.hasEffect(MobEffects.INVISIBILITY)) {
            return true;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!player.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onDisable() {
        prevTarget = null;
        wasNakedOrInvis = false;
        super.onDisable();
    }
}
