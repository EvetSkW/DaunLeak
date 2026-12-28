package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "FriendMarkers",
        desc = "Метки и отображение друзей в мире",
        category = Category.RENDER
)
public class FriendMarkers extends Module {

    public static FriendMarkers INSTANCE;

    public final BooleanSetting heads = new BooleanSetting(this, "Увеличить голову", true);

    public FriendMarkers() {
        INSTANCE = this;
    }

    public static FriendMarkers getInstance() {
        return Instance.get(FriendMarkers.class);
    }

    public boolean shouldScaleHead() {
        return isEnabled() && heads.getValue();
    }
}
