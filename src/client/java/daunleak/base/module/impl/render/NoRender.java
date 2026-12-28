package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "No Render",
        desc = "Отключает рендер лишних элементов для повышения FPS",
        category = Category.RENDER
)
public class NoRender extends Module {

    public static NoRender getInstance() {
        return Instance.get(NoRender.class);
    }

    public BooleanSetting ignoreFire = new BooleanSetting(this,"Убирать огонь",true);
    public BooleanSetting ignoreLava = new BooleanSetting(this,"Убирать туман лавы",true);
    public BooleanSetting ignoreZalupa = new BooleanSetting(this,"Убирать плохие эффекты",true);
    public BooleanSetting ignoreScoreboard = new BooleanSetting(this,"Убирать Скорборт",false);
    public BooleanSetting ignoreBossBar = new BooleanSetting(this,"Убирать Босс бар",false);
    public BooleanSetting noCameraClip = new BooleanSetting(this,"Камера сквозь блоки",false);
    public BooleanSetting ignoreTotemPop = new BooleanSetting(this,"Убирать тотем на экране",true);
    public BooleanSetting removeCamreZalupa = new BooleanSetting(this,"Убирать дерганее камеры",true);
    public BooleanSetting ignoreScreenShake = new BooleanSetting(this,"Тряска экрана",true);

}
