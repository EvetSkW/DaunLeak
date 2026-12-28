package daunleak.base.module.impl.render;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "China Hat",
        desc = "Китайская шляпа над головой",
        category = Category.RENDER
)
public class ChinaHat extends Module {

    public static ChinaHat getInstance() {
        return Instance.get(ChinaHat.class);
    }
}
