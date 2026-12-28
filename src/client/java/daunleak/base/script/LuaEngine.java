package daunleak.base.script;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;

public class LuaEngine {
    private Globals globals;
    private final ScriptContext scriptContext;

    public LuaEngine(ScriptContext scriptContext) {
        this.scriptContext = scriptContext;
        reset();
    }

    public void reset() {
        this.globals = JsePlatform.standardGlobals();
        LuaBridge.setupEnvironment(globals, scriptContext);
    }

    public void compileAndRun(String source) throws Exception {
        if (source == null || source.trim().isEmpty()) {
            throw new Exception("Скрипт пуст");
        }

        reset();

        try {
            LuaValue chunk = globals.load(source, "script.lua");
            chunk.call();
        } catch (LuaError e) {
            String msg = e.getMessage();
            if (msg != null && msg.startsWith("script.lua:")) {
                msg = msg.substring("script.lua:".length()).trim();
            }
            throw new Exception("Ошибка Lua: " + (msg != null ? msg : e.toString()));
        } catch (Throwable t) {
            throw new Exception("Ошибка: " + t.getMessage());
        }
    }

    public Globals getGlobals() {
        return globals;
    }
}
