package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "Cape",
        desc = "Кастомный плащ персонажа",
        category = Category.RENDER
)
public class Cape extends Module {

    public final BooleanSetting self = new BooleanSetting(this, "Для себя", true);
    public final BooleanSetting friends = new BooleanSetting(this, "Для друзей", true);

    public static Cape get() {
        return Instance.get(Cape.class);
    }

    public static Cape getInstance() {
        return Instance.get(Cape.class);
    }

    public boolean shouldRenderCape(boolean isLocal, boolean isFriend) {
        if (!isEnabled()) return false;
        if (isLocal && self.getValue()) return true;
        if (isFriend && friends.getValue()) return true;
        return false;
    }
}