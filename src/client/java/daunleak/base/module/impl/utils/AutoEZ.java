package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import daunleak.base.module.impl.combat.AttackAura;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

@ModuleInfo(
        name = "AutoEZ",
        desc = "Автоматическое победное сообщение в чат после убийства",
        category = Category.OTHER,
        key = GLFW.GLFW_KEY_R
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
        if (mc.player == null || mc.world == null) {
            return;
        }

        LivingEntity current = AttackAura.target;

        if (current instanceof PlayerEntity player) {
            wasNakedOrInvis = isNakedOrInvis(player);
        }

        if (prevTarget != null && current == null) {
            if (!prevTarget.isAlive() && prevTarget instanceof PlayerEntity player) {
                boolean targetIsNakedOrInvis = wasNakedOrInvis || isNakedOrInvis(player);
                if (!ignoreNakedOrInvis.getValue() || !targetIsNakedOrInvis) {
                    String name = player.getName().getString();
                    String msg = message.getValue().replace("%name%", name);
                    mc.player.networkHandler.sendChatMessage(msg);
                }
            }
            wasNakedOrInvis = false;
        }

        prevTarget = current;
    }

    private boolean isNakedOrInvis(PlayerEntity player) {
        if (player.isInvisible() || player.hasStatusEffect(StatusEffects.INVISIBILITY)) {
            return true;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!player.getEquippedStack(slot).isEmpty()) {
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
