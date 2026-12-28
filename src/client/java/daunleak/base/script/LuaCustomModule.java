package daunleak.base.script;

import daunleak.base.manager.event_impl.*;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.impl.*;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;

import java.util.ArrayList;
import java.util.List;

public class LuaCustomModule extends Module {

    private LuaFunction onEnableFunc;
    private LuaFunction onDisableFunc;
    private LuaFunction onUpdateFunc;
    private LuaFunction onRender3DFunc;
    private LuaFunction onRender2DFunc;
    private LuaFunction onAttackFunc;
    private LuaFunction onKeyFunc;
    private LuaFunction onPacketSendFunc;
    private LuaFunction onPacketReceiveFunc;
    private LuaFunction onMotionFunc;

    public LuaCustomModule(String name, String desc, Category category) {
        super(name, desc != null ? desc : "Пользовательский Lua модуль", category != null ? category : Category.OTHER);
    }

    public void setOnEnable(LuaFunction fn) { this.onEnableFunc = fn; }
    public void setOnDisable(LuaFunction fn) { this.onDisableFunc = fn; }
    public void setOnUpdate(LuaFunction fn) { this.onUpdateFunc = fn; }
    public void setOnRender3D(LuaFunction fn) { this.onRender3DFunc = fn; }
    public void setOnRender2D(LuaFunction fn) { this.onRender2DFunc = fn; }
    public void setOnAttack(LuaFunction fn) { this.onAttackFunc = fn; }
    public void setOnKey(LuaFunction fn) { this.onKeyFunc = fn; }
    public void setOnPacketSend(LuaFunction fn) { this.onPacketSendFunc = fn; }
    public void setOnPacketReceive(LuaFunction fn) { this.onPacketReceiveFunc = fn; }
    public void setOnMotion(LuaFunction fn) { this.onMotionFunc = fn; }

    public BooleanSetting addToggle(String name, boolean defaultValue) {
        BooleanSetting setting = new BooleanSetting(this, name, defaultValue);
        return setting;
    }

    public SliderSetting addSlider(String name, float defaultValue, float min, float max, float step) {
        SliderSetting setting = new SliderSetting(this, name, defaultValue, min, max, step);
        return setting;
    }

    public ModeSetting addMode(String name, String defaultValue, String... options) {
        List<String> list = new ArrayList<>();
        if (defaultValue != null && !defaultValue.isEmpty()) {
            list.add(defaultValue);
        }
        if (options != null) {
            for (String opt : options) {
                if (!list.contains(opt)) list.add(opt);
            }
        }
        ModeSetting setting = new ModeSetting(this, name, list.toArray(new String[0]));
        if (defaultValue != null) {
            setting.set(defaultValue);
        }
        return setting;
    }

    public StringSetting addString(String name, String defaultValue) {
        StringSetting setting = new StringSetting(this, name, defaultValue != null ? defaultValue : "");
        return setting;
    }

    public ColorSetting addColor(String name, int r, int g, int b, int a) {
        int color = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        ColorSetting setting = new ColorSetting(this, name, color);
        return setting;
    }

    public BindSetting addBind(String name, int key) {
        BindSetting setting = new BindSetting(this, name, key);
        return setting;
    }

    @Override
    protected void onEnable() {
        if (onEnableFunc != null) {
            try {
                onEnableFunc.call(CoerceJavaToLua.coerce(this));
            } catch (Throwable t) {
                printLuaError("onEnable", t);
            }
        }
    }

    @Override
    protected void onDisable() {
        if (onDisableFunc != null) {
            try {
                onDisableFunc.call(CoerceJavaToLua.coerce(this));
            } catch (Throwable t) {
                printLuaError("onDisable", t);
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!isEnabled()) return;
        if (onUpdateFunc != null) {
            try {
                onUpdateFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onUpdate", t);
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!isEnabled()) return;
        if (onRender3DFunc != null) {
            ScriptContext ctx = ScriptManager.get().getContext();
            try {
                ctx.setRender3DEvent(event);
                onRender3DFunc.call(CoerceJavaToLua.coerce(event));
                ctx.flush();
            } catch (Throwable t) {
                printLuaError("onRender3D", t);
            } finally {
                ctx.setRender3DEvent(null);
            }
        }
    }

    @EventHandler
    public void onRender2D(EventDisplay event) {
        if (!isEnabled()) return;
        if (onRender2DFunc != null) {
            ScriptContext ctx = ScriptManager.get().getContext();
            try {
                ctx.setRender2DEvent(event);
                onRender2DFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onRender2D", t);
            } finally {
                ctx.setRender2DEvent(null);
            }
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!isEnabled()) return;
        if (onAttackFunc != null) {
            try {
                onAttackFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onAttack", t);
            }
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (!isEnabled()) return;
        if (onKeyFunc != null) {
            try {
                onKeyFunc.call(LuaValue.valueOf(event.getKey()));
            } catch (Throwable t) {
                printLuaError("onKey", t);
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled()) return;
        if (event.isSend() && onPacketSendFunc != null) {
            try {
                onPacketSendFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onPacketSend", t);
            }
        } else if (event.getType() == EventPacket.Type.RECEIVE && onPacketReceiveFunc != null) {
            try {
                onPacketReceiveFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onPacketReceive", t);
            }
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (!isEnabled()) return;
        if (onMotionFunc != null) {
            try {
                onMotionFunc.call(CoerceJavaToLua.coerce(event));
            } catch (Throwable t) {
                printLuaError("onMotion", t);
            }
        }
    }

    private void printLuaError(String handler, Throwable t) {
        String msg = "§c[Lua Error в " + getName() + ":" + handler + "] " + t.getMessage();
        if (mc.player != null) {
            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal(msg));
        }
        System.err.println("[LuaCustomModule] " + msg);
    }
}
