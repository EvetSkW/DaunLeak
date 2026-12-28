package daunleak.base.module.api.settings;

import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import lombok.Getter;
import daunleak.base.module.api.Module;

import java.util.function.Supplier;

@Getter
public class Setting<Value> implements ISetting, IMinecraft {
    private Runnable onAction;
    private Runnable onSetVisible;
    private Value value;
    private final Value defaultValue;
    @Getter
    public final String name;
    private Supplier<Boolean> visible = () -> true;
    private Module parent;
    private final daunleak.base.utils.animation.Animation animation = new daunleak.base.utils.animation.Animation();
    private final Animation animation1 = new EaseInOutQuad(300, 1);

    public Setting(String name, Value value) {
        this.name = name;
        this.value = value;
        this.defaultValue = value;
    }

    public Setting(Module parent, String name, Value value) {
        this.parent = parent;
        this.name = name;
        this.value = value;
        this.defaultValue = value;
        parent.getSettings().add(this);
    }

    public Value getDefaultValue() {
        return defaultValue;
    }

    public void reset() {
        if (defaultValue != null) {
            set(defaultValue);
        }
    }

    public Setting<?> set(Value value) {
        this.value = value;
        if (mc.level != null && mc.player != null && onAction != null) {
            onAction.run();
        }
        return this;
    }

    @Override
    public Setting<?> setVisible(Supplier<Boolean> value) {
        visible = value;
        if (mc.level != null && mc.player != null && onSetVisible != null) {
            onSetVisible.run();
        }
        return this;
    }

    public Setting<?> onAction(Runnable action) {
        this.onAction = action;
        return this;
    }

    public Setting<?> onSetVisible(Runnable action) {
        this.onSetVisible = action;
        return this;
    }
}