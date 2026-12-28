package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.other.Instance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "ElytraMotion",
        desc = "Улучшенное управление полётом на элитрах",
        category = Category.MOVEMENT
)
public class ElytraMotion extends Module {

    public static ElytraMotion get() {
        return Instance.get(ElytraMotion.class);
    }

    public final SliderSetting distancie = new SliderSetting(this, "Дист до цели", 2.5F, 1.0F, 5.0F, 0.1F);

    public ElytraMotion() {
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null) return;
        if (!hasElytraEquipped() || !mc.player.isFallFlying()) return;

        LivingEntity target = AttackAura.target;
        if (target != null && target.isAlive()) {
            double dist = mc.player.distanceTo(target);
            if (dist <= distancie.getValue()) {
                boolean shouldPredict = target.isFallFlying()
                        && ElytraPredict.get().isEnabled()
                        && ElytraPredict.get().canPredict(target);

                if (!shouldPredict) {
                    mc.player.setDeltaMovement(0.0, 0.0, 0.0);
                }
            }
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null || mc.level == null) return;
        if (!hasElytraEquipped() || !mc.player.isFallFlying()) return;

        LivingEntity target = AttackAura.target;
        if (target != null && target.isAlive()) {
            double dist = mc.player.distanceTo(target);
            if (dist <= distancie.getValue()) {
                boolean shouldPredict = target.isFallFlying()
                        && ElytraPredict.get().isEnabled()
                        && ElytraPredict.get().canPredict(target);

                if (!shouldPredict) {
                    event.setMovement(Vec3.ZERO);
                    mc.player.setDeltaMovement(0.0, 0.0, 0.0);
                }
            }
        }
    }

    private boolean hasElytraEquipped() {
        return mc.player != null && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
    }
}
