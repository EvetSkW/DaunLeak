package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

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

        if (expBottle.getValue() && mc.player.getMainHandItem().getItem() == Items.EXPERIENCE_BOTTLE) {
            mc.player.getCooldowns().removeCooldown(BuiltInRegistries.ITEM.getKey(Items.EXPERIENCE_BOTTLE));
            resetCooldown();
        }

        if (fastPlace.getValue()) {
            boolean holdingPlaceable = mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem
                    || mc.player.getOffhandItem().getItem() instanceof net.minecraft.world.item.BlockItem
                    || mc.player.getMainHandItem().getItem() == Items.END_CRYSTAL
                    || mc.player.getOffhandItem().getItem() == Items.END_CRYSTAL;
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
