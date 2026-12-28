package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "ItemPhysics",
        desc = "Добавляет физику предметам при выбрасывании",
        category = Category.RENDER
)
public class ItemPhysics extends Module {

    public static ItemPhysics get() {
        return Instance.get(ItemPhysics.class);
    }

    public final BooleanSetting size = new BooleanSetting(this, "Уменьшить предметы", true);

    public ItemPhysics() {
    }
}
