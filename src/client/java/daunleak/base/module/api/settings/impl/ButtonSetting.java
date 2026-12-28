package daunleak.base.module.api.settings.impl;

import daunleak.base.utils.animation.Easings;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.utils.animation.Animation;

import java.util.function.Supplier;

public class ButtonSetting extends Setting<Boolean> {

    private final Runnable action;

    public final Animation pressAnim = new Animation();

    public ButtonSetting(Module parent, String name, Runnable action) {
        super(parent, name, false);
        this.action = action;
    }

    public void press() {
        if (action != null) action.run();
        pressAnim.set(1F);
        pressAnim.run(0F, 0.45F, Easings.QUAD_OUT);
    }

    @Override
    public ButtonSetting setVisible(Supplier<Boolean> value) {
        return (ButtonSetting) super.setVisible(value);
    }
}
