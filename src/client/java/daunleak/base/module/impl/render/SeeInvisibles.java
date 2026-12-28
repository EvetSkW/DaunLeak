package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "SeeInvisibles",
        desc = "Убирает прозрачность у невидимых игроков",
        category = Category.RENDER
)
public class SeeInvisibles extends Module {

    public static SeeInvisibles get() {
        return Instance.get(SeeInvisibles.class);
    }

    public final SliderSetting alpha = new SliderSetting(this, "Прозрачность", 0.5F, 0.3F, 1.0F, 0.1F);
}
