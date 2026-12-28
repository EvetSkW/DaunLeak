package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.FogEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "Custom Fog",
        desc = "Кастомизация тумана под цвет темы",
        category = Category.RENDER
)
public class CustomFog extends Module {

    public static CustomFog get() {
        return Instance.get(CustomFog.class);
    }

    public static CustomFog getInstance() {
        return get();
    }

    public final SliderSetting strength = new SliderSetting(this, "Сила", 60.0F, 5.0F, 300.0F, 1.0F);
    public final SliderSetting transparency = new SliderSetting(this, "Прозрачность", 0.75F, 0.0F, 1.0F, 0.05F);

    @EventHandler
    public void onFog(FogEvent e) {
        if (!this.isEnabled()) return;

        int themeColor = ThemeColor.getAccent();
        float alphaVal = this.transparency.getValue();

        int r = ColorUtil.red(themeColor);
        int g = ColorUtil.green(themeColor);
        int b = ColorUtil.blue(themeColor);
        int a = Math.round(alphaVal * 255.0F);

        int color = ColorUtil.getColor(r, g, b, a);

        e.setDistance(this.strength.getValue());
        e.setColor(color);
        e.cancel();
    }
}
