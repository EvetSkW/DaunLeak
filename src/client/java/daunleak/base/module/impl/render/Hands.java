package daunleak.base.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.DelimiterSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.screen.Menu;
import daunleak.base.utils.other.Instance;
import net.minecraft.world.entity.HumanoidArm;

@ModuleInfo(
        name = "Hands",
        desc = "Кастомизация положения и вида рук",
        category = Category.RENDER
)
public class Hands extends Module {

    public static Hands get() {
        return Instance.get(Hands.class);
    }

    private boolean editorActive;
    private boolean restoreSwingAnimation;
    private boolean restoreGlassHands;

    public ButtonSetting openEditor = new ButtonSetting(this, "Редактор рук", () -> {
        if (mc.gui.screen() instanceof Menu menu) {
            menu.openHandsEditor();
        }
    });

    public DelimiterSetting rightTitle = new DelimiterSetting(this, "Правая рука");
    public SliderSetting rx = new SliderSetting(this, "Правая X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting ry = new SliderSetting(this, "Правая Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rz = new SliderSetting(this, "Правая Z", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rScale = new SliderSetting(this, "Правая размер", 1.0F, 0.1F, 3.0F, 0.05F);
    public ButtonSetting resetRightButton = new ButtonSetting(this, "Сбросить правую", this::resetRight);

    public DelimiterSetting leftTitle = new DelimiterSetting(this, "Левая рука");
    public SliderSetting lx = new SliderSetting(this, "Левая X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting ly = new SliderSetting(this, "Левая Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting lz = new SliderSetting(this, "Левая Z", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting lScale = new SliderSetting(this, "Левая размер", 1.0F, 0.1F, 3.0F, 0.05F);
    public ButtonSetting resetLeftButton = new ButtonSetting(this, "Сбросить левую", this::resetLeft);

    public ButtonSetting resetAllButton = new ButtonSetting(this, "Сбросить всё", this::resetAll);

    @Override
    protected void onEnable() {
        SwingAnimation swingAnimation = SwingAnimation.get();
        if (restoreSwingAnimation && swingAnimation != null && !swingAnimation.isEnabled()) {
            swingAnimation.setEnabled(true, false);
        }

        GlassHands glassHands = GlassHands.getInstance();
        if (restoreGlassHands && glassHands != null && !glassHands.isEnabled()) {
            glassHands.setEnabled(true, false);
        }
    }

    @Override
    protected void onDisable() {
        SwingAnimation swingAnimation = SwingAnimation.get();
        restoreSwingAnimation = swingAnimation != null && swingAnimation.isEnabled();
        if (swingAnimation != null && swingAnimation.isEnabled()) {
            swingAnimation.setEnabled(false, false);
        }

        GlassHands glassHands = GlassHands.getInstance();
        restoreGlassHands = glassHands != null && glassHands.isEnabled();
        if (glassHands != null && glassHands.isEnabled()) {
            glassHands.setEnabled(false, false);
        }
    }

    public void applyHandTranslation(PoseStack matrices, HumanoidArm arm) {
        if (!shouldApplyTransforms()) return;
        float x = arm == HumanoidArm.RIGHT ? rx.getValue() : lx.getValue();
        float y = arm == HumanoidArm.RIGHT ? ry.getValue() : ly.getValue();
        float z = arm == HumanoidArm.RIGHT ? rz.getValue() : lz.getValue();
        matrices.translate(x, y, z);
    }

    public void applyHandScale(PoseStack matrices, HumanoidArm arm) {
        if (!shouldApplyTransforms()) return;
        float s = arm == HumanoidArm.RIGHT ? rScale.getValue() : lScale.getValue();
        matrices.scale(s, s, s);
    }

    public void applyEmptyHandAlignment(PoseStack matrices, HumanoidArm arm) {
        if (!shouldApplyTransforms()) return;
        matrices.translate(arm == HumanoidArm.RIGHT ? -0.08F : 0.08F, 0.08F, 0F);
    }

    public boolean shouldApplyTransforms() {
        return isEnabled() || editorActive;
    }

    public boolean isEditorActive() {
        return editorActive;
    }

    public void setEditorActive(boolean editorActive) {
        this.editorActive = editorActive;
    }

    public void resetRight() {
        rx.set(0.0F);
        ry.set(0.0F);
        rz.set(0.0F);
        rScale.set(1.0F);
    }

    public void resetLeft() {
        lx.set(0.0F);
        ly.set(0.0F);
        lz.set(0.0F);
        lScale.set(1.0F);
    }

    public void resetAll() {
        resetRight();
        resetLeft();
    }
}
