package daunleak.base.script;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class ScriptManager {
    private static ScriptManager instance;

    public static ScriptManager get() {
        if (instance == null) {
            instance = new ScriptManager();
        }
        return instance;
    }

    public enum ScriptLanguage {
        LUA("Lua");

        private final String name;
        ScriptLanguage(String name) { this.name = name; }
        public String getName() { return name; }
    }

    @Getter
    private ScriptLanguage language = ScriptLanguage.LUA;

    @Getter
    private String scriptText = "";

    @Getter
    private boolean enabled = true;

    @Getter
    private boolean modified = false;

    @Getter
    private boolean hasErrors = false;

    @Getter
    private String statusMessage = "";

    @Getter
    private String currentFileName = "CustomModules.lua";

    @Getter
    private final ScriptContext context = new ScriptContext();
    private final LuaEngine luaEngine = new LuaEngine(context);
    private final List<LuaCustomModule> trackedModules = new ArrayList<>();

    public static final String DEFAULT_LUA_TEMPLATE = "";

    public void init() {
        Client.eventHandler().subscribe(this);
        loadScriptFilesFromDisk();
        compile();
    }

    public File getScriptsDirectory() {
        File runDir = MinecraftClient.getInstance().runDirectory;
        File dir = new File(runDir, "Exclusive/scripts");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public List<String> getScriptFiles() {
        File dir = getScriptsDirectory();
        List<String> list = new ArrayList<>();
        File[] files = dir.listFiles((d, name) -> name.endsWith(".lua"));
        if (files != null) {
            for (File f : files) {
                list.add(f.getName());
            }
        }
        if (list.isEmpty()) {
            list.add("CustomModules.lua");
        }
        return list;
    }

    public void loadScriptFilesFromDisk() {
        try {
            File dir = getScriptsDirectory();
            File file = new File(dir, currentFileName);
            if (file.exists()) {
                scriptText = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                modified = false;
            } else {
                saveCurrentScript();
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public void selectScript(String fileName) {
        if (fileName == null || fileName.equals(currentFileName)) return;
        saveCurrentScript();
        currentFileName = fileName;
        try {
            File file = new File(getScriptsDirectory(), currentFileName);
            if (file.exists()) {
                scriptText = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            } else {
                scriptText = DEFAULT_LUA_TEMPLATE;
            }
            modified = false;
            compile();
        } catch (Throwable t) {
            statusMessage = "Ошибка загрузки: " + t.getMessage();
        }
    }

    public void createNewScript(String name) {
        if (name == null || name.trim().isEmpty()) name = "Script" + (getScriptFiles().size() + 1);
        if (!name.endsWith(".lua")) name += ".lua";
        currentFileName = name;
        scriptText = DEFAULT_LUA_TEMPLATE;
        saveCurrentScript();
        compile();
    }

    public void deleteCurrentScript() {
        try {
            File file = new File(getScriptsDirectory(), currentFileName);
            if (file.exists()) {
                file.delete();
            }
            List<String> files = getScriptFiles();
            if (!files.isEmpty()) {
                selectScript(files.get(0));
            } else {
                createNewScript("CustomModules.lua");
            }
        } catch (Throwable t) {
            statusMessage = "Ошибка удаления: " + t.getMessage();
        }
    }

    public void saveCurrentScript() {
        try {
            File file = new File(getScriptsDirectory(), currentFileName);
            Files.writeString(file.toPath(), scriptText, StandardCharsets.UTF_8);
            modified = false;
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public void trackCustomModule(LuaCustomModule module) {
        if (!trackedModules.contains(module)) {
            trackedModules.add(module);
        }
    }

    public void setScriptText(String text) {
        if (text != null && !text.equals(this.scriptText)) {
            this.scriptText = text;
            this.modified = true;
            this.statusMessage = "Скрипт изменен. Нажмите 'Скомпилировать'";
        }
    }

    public void setEnabled(boolean enable) {
        this.enabled = enable;
        for (LuaCustomModule mod : trackedModules) {
            if (!enable) {
                mod.setEnabled(false, false);
            }
        }
        statusMessage = enable ? "Скрипты активны (ВКЛ)" : "Скрипты выключены (ВЫКЛ)";
    }

    public boolean compile() {

        for (LuaCustomModule mod : trackedModules) {
            try {
                Client.get().moduleManager().unregisterCustomModule(mod);
            } catch (Throwable ignored) {}
        }
        trackedModules.clear();

        this.hasErrors = false;
        try {
            luaEngine.compileAndRun(scriptText);
            this.modified = false;
            this.hasErrors = false;
            this.statusMessage = "Успешно скомпилировано! Модулей: " + trackedModules.size();
            saveCurrentScript();
            return true;
        } catch (Throwable e) {
            this.hasErrors = true;
            this.statusMessage = e.getMessage() != null ? e.getMessage() : e.toString();
            return false;
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {

    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!enabled || hasErrors) return;

    }
}
