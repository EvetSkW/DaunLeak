package daunleak.base.module.api;

import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.Client;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.impl.utils.ClientSounds;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Data;
import org.apache.commons.lang3.NotImplementedException;

import java.util.List;

@Data
public abstract class Module implements IMinecraft {
    private final List<Setting<?>> settings = new ObjectArrayList<>();
    private ModuleInfo moduleInfo;
    private String name;
    private String bigName;
    private String desc;
    private Category category;
    private boolean enabled;
    private boolean autoEnabled;
    private boolean allowDisable;
    private boolean hidden;
    private int key;
    private boolean expanded = false;

    public final daunleak.base.utils.animation.Animation animation_new = new daunleak.base.utils.animation.Animation();
    public final daunleak.base.utils.animation.Animation animation_new_1 = new daunleak.base.utils.animation.Animation();
    public final daunleak.base.utils.animation.Animation toggleAnimation = new daunleak.base.utils.animation.Animation();

    public final daunleak.base.utils.animation.Animation hoverModule = new daunleak.base.utils.animation.Animation();
    public final daunleak.base.utils.animation.Animation expandedAnimation = new daunleak.base.utils.animation.Animation();
    public final daunleak.base.utils.animation.Animation animtoP7 = new daunleak.base.utils.animation.Animation();
    public final daunleak.base.utils.animation.Animation animtoP8 = new daunleak.base.utils.animation.Animation();
    public Animation animation = new EaseInOutQuad(300, 1);
    public Animation animation1 = new EaseInOutQuad(300, 1);
    public Animation animation2 = new EaseInOutQuad(300, 1);
    public Animation animation3 = new EaseInOutQuad(300, 1);
    public Animation animation12 = new EaseInOutQuad(300, 1);
    public Animation animation14 = new EaseInOutQuad(300, 1);
    public Animation animation15 = new EaseInOutQuad(300, 1);
    public Animation animation16 = new EaseInOutQuad(300, 1);

    public Module() {
        Class<? extends Module> clazz = this.getClass();
        ModuleInfo moduleInfo = clazz.getAnnotation(ModuleInfo.class);

        if (moduleInfo == null) {
            throw new NotImplementedException("@ModuleInfo annotation not found on " + clazz.getSimpleName());
        }

        this.moduleInfo = moduleInfo;
        this.name = moduleInfo.name().trim().replaceAll(" ", "");
        this.bigName =  moduleInfo.name();
        this.desc = moduleInfo.desc();
        this.category = moduleInfo.category();
        this.autoEnabled = moduleInfo.autoEnabled();
        this.allowDisable = moduleInfo.allowDisable();
        this.hidden = moduleInfo.hidden();
        this.key = moduleInfo.key();
        setup();
    }

    public Module(String name, String desc, Category category) {
        this.moduleInfo = null;
        this.name = (name != null ? name : "ScriptModule").trim().replaceAll(" ", "");
        this.bigName = name != null ? name : "ScriptModule";
        this.desc = desc != null ? desc : "";
        this.category = category != null ? category : Category.OTHER;
        this.autoEnabled = false;
        this.allowDisable = true;
        this.hidden = false;
        this.key = 0;
        setup();
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(final boolean enabled) {
        setEnabled(enabled, true);
    }

    public void setEnabled(final boolean enabled, boolean notification) {
        if (this.enabled == enabled || (!this.allowDisable && !enabled)) {
            return;
        }
        this.enabled = enabled;

        if (enabled) {
            superEnable();
            if (mc.player != null && notification) {
                try {
                    ClientSounds clientSounds = ClientSounds.getInstance();
                    if (clientSounds != null) {
                        clientSounds.playEnableSound();
                    }
                } catch (Exception ignored) {}
            }
        } else {
            superDisable();
            if (mc.player != null && notification) {
                try {
                    ClientSounds clientSounds = ClientSounds.getInstance();
                    if (clientSounds != null) {
                        clientSounds.playDisableSound();
                    }
                } catch (Exception ignored) {}
            }
        }

    }

    private void eventEnable() {
        Client.eventHandler().subscribe(this);
    }

    private void eventDisable() {
        Client.eventHandler().unsubscribe(this);
    }

    private void superEnable() {
        if (mc.player != null) onEnable();

        eventEnable();
    }

    private void superDisable() {
        if (mc.player != null) onDisable();

        eventDisable();
    }

    public void setup() {
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }
}