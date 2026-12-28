package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.screen.ScriptScreen;
import daunleak.base.script.ScriptManager;
import daunleak.base.utils.math.InputCodes;

@ModuleInfo(
        name = "Script",
        desc = "Запуск пользовательских Lua скриптов",
        category = Category.OTHER,
        key = InputCodes.KEY_UNKNOWN
)
public class Script extends Module {

    public final BindSetting bind = new BindSetting(this, "Бинд", InputCodes.KEY_UNKNOWN);

    @Override
    protected void onEnable() {
        super.onEnable();
        ScriptManager.get().setEnabled(true);
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        ScriptManager.get().setEnabled(false);
        if (mc.gui.screen() instanceof ScriptScreen) {
            mc.gui.setScreen(null);
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player == null || event.getKey() <= 0) return;
        if (!isEnabled()) return;

        if (event.getKey() == bind.get()) {
            if (mc.gui.screen() instanceof ScriptScreen) {
                mc.gui.setScreen(null);
            } else {
                mc.gui.setScreen(new ScriptScreen());
            }
        }
    }
}
