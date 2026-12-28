package daunleak.base.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.world.entity.HumanoidArm;

@ModuleInfo(
        name = "View Model",
        desc = "Настройка положения рук от первого лица",
        category = Category.RENDER
)
public class ViewModel extends Module {
    private static ViewModel instance;

    public final SliderSetting offsetLeftX =
            new SliderSetting(this, "Левая рука по X", 0.0F, -2F, 2F, 0.1F);
    public final SliderSetting offsetLeftY =
            new SliderSetting(this, "Левая рука по Y", 0.0F, -2F, 2F, 0.1F);
    public final SliderSetting offsetLeftZ =
            new SliderSetting(this, "Левая рука по Z", 0.0F, -2F, 2F, 0.1F);

    public final SliderSetting offsetRightX =
            new SliderSetting(this, "Правая рука по X", 0.0F, -2F, 2F, 0.1F);
    public final SliderSetting offsetRightY =
            new SliderSetting(this, "Правая рука по Y", 0.0F, -2F, 2F, 0.1F);
    public final SliderSetting offsetRightZ =
            new SliderSetting(this, "Правая рука по Z", 0.0F, -2F, 2F, 0.1F);

    public ViewModel() {
        instance = this;
    }

    public static ViewModel getInstance() {
        return instance != null ? instance : Instance.get(ViewModel.class);
    }

    public static ViewModel get() {
        return getInstance();
    }

    public void applyHandPosition(PoseStack matrices, HumanoidArm arm) {
        if (!isEnabled()) {
            return;
        }

        if (arm == HumanoidArm.LEFT) {
            matrices.translate(
                    offsetLeftX.getValue(),
                    offsetLeftY.getValue(),
                    offsetLeftZ.getValue()
            );
        } else {
            matrices.translate(
                    offsetRightX.getValue(),
                    offsetRightY.getValue(),
                    offsetRightZ.getValue()
            );
        }
    }
}
