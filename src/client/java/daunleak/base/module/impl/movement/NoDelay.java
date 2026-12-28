package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

@ModuleInfo(
        name = "No Delay",
        desc = "Убирает задержку прыжков",
        category = Category.MOVEMENT
)
public class NoDelay extends Module {

    public static NoDelay get() {
        return Instance.get(NoDelay.class);
    }

    public BooleanSetting jump = new BooleanSetting(this, "Прыжок", true);
    public BooleanSetting expBottle = new BooleanSetting(this, "Пузырёк опыта", true);
    public BooleanSetting fastPlace = new BooleanSetting(this, "FastPlace", true);

    @EventHandler
    private void onUpdate(EventUpdate event) {
        if (mc.player == null)
            return;

        if (expBottle.getValue() && mc.player.getMainHandStack().getItem() == Items.EXPERIENCE_BOTTLE) {
            mc.player.getItemCooldownManager().remove(Registries.ITEM.getId(Items.EXPERIENCE_BOTTLE));
            resetCooldown();
        }

        if (fastPlace.getValue()) {
            boolean holdingPlaceable = mc.player.getMainHandStack().getItem() instanceof net.minecraft.item.BlockItem
                    || mc.player.getOffHandStack().getItem() instanceof net.minecraft.item.BlockItem
                    || mc.player.getMainHandStack().getItem() == Items.END_CRYSTAL
                    || mc.player.getOffHandStack().getItem() == Items.END_CRYSTAL;
            if (holdingPlaceable) {
                resetCooldown();
            }
        }
    }

    private void resetCooldown() {
        if (mc instanceof daunleak.base.mixin.MinecraftClientAccessor accessor) {
            accessor.setItemUseCooldown(0);
        }
    }
}
