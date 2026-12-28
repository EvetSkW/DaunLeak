package daunleak.base.display;

import daunleak.base.utils.math.InputCodes;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;

@ModuleInfo(
        name = "Click Gui",
        desc = "Позволяет настроить вид GUI клиента",
        category = Category.RENDER,
        key = InputCodes.KEY_RIGHT_SHIFT,
        autoEnabled = true,
        allowDisable = false
)
public class ClickGui extends Module {

    public ModeSetting colorMode = new ModeSetting(this, "Вид меню", "Полупрозрачный", "Полупрозрачный", "Черный", "Блюр", "Цветной");
    public SliderSetting guiAlpha = new SliderSetting(this, "Прозрачность", 0.65F, 0.1F, 1.0F, 0.05F);
    public SliderSetting blurStrength = new SliderSetting(this, "Сила блюра", 1.0F, 0.0F, 2.0F, 0.1F);
    public BooleanSetting renderColor = new BooleanSetting(this, "Рендер цвета", true);

    public MultiBooleanSetting effect = new MultiBooleanSetting(this, "Эффекты",
            new BooleanSetting("Серый фон", false),
            new BooleanSetting("Затемнять фон", false),
            new BooleanSetting("Размывать фон", false),
            new BooleanSetting("Шейдер", false));

    public SliderSetting size = new SliderSetting(this,"Размер",1.0F,0.5F,1.5F,0.1F);

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() > 0 && event.getKey() == getKey()) {
            mc.gui.setScreen(Client.get.clickGuiScreen());
        }
    }
}
