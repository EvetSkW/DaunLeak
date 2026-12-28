package daunleak.base.module.impl.utils;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "ItemScroller",
        desc = "Быстрое перемещение предметов колёсиком мыши",
        category = Category.PLAYER
)
public final class ItemScroller extends Module {

    public static ItemScroller INSTANCE;

    public final SliderSetting delay = new SliderSetting(
            this, "Задержка", 50, 0, 200, 1
    );

    private long lastQuickMoveAt;

    public ItemScroller() {
        INSTANCE = this;
    }

    public static ItemScroller getInstance() {
        return Instance.get(ItemScroller.class);
    }

    public static ItemScroller get() {
        return Instance.get(ItemScroller.class);
    }

    public static ItemScroller getEnabled() {
        ItemScroller scroller = getInstance();
        return (scroller != null && scroller.isEnabled()) ? scroller : null;
    }

    public boolean canQuickMove() {
        if (!isEnabled()) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastQuickMoveAt < delay.getValue().longValue()) {
            return false;
        }

        lastQuickMoveAt = now;
        return true;
    }

    public void resetTimer() {
        lastQuickMoveAt = 0L;
    }

    @Override
    public void onDisable() {
        resetTimer();
        super.onDisable();
    }
}
