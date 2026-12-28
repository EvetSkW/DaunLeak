package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import net.minecraft.world.effect.MobEffects;

@ModuleInfo(
        name = "Gamma",
        desc = "Максимальная яркость в темноте (FullBright)",

        category = Category.RENDER
)
public class Gamma extends Module {

    @Override
    public void onEnable() {
        super.onEnable();
        daunleak.base.utils.render.RenderTargets.invalidateChunks(mc);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        daunleak.base.utils.render.RenderTargets.invalidateChunks(mc);
    }
    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (mc.player == null) return;
        mc.player.removeEffect(MobEffects.NIGHT_VISION);
    }
}
