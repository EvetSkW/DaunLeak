package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "Santa Hat",
        desc = "Новогодняя шапка Санты",
        category = Category.RENDER
)
public class SantaHat extends Module {

    public final BooleanSetting friends = new BooleanSetting(this, "На друзей", true);

    public static SantaHat getInstance() {
        return Instance.get(SantaHat.class);
    }
}
