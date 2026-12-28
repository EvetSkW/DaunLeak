package daunleak.base;

import daunleak.base.lang.Lang;
import daunleak.base.manager.MenuMusicManager;
import daunleak.base.rpc.RPC;
import daunleak.base.utils.network.NetworkFixer;
import net.fabricmc.api.ClientModInitializer;
import daunleak.base.command.CommandManager;
import daunleak.base.config.ConfigManager;
import daunleak.base.friend.FriendManager;
import daunleak.base.inventorypreset.InventoryPresetManager;
import daunleak.base.staff.StaffManager;
import daunleak.base.manager.GuiManager;
import daunleak.base.manager.events.orbit.EventBus;
import daunleak.base.manager.rotation.ComponentManager;
import daunleak.base.module.api.ModuleManager;
import daunleak.base.screen.Menu;
import daunleak.base.screen.MenuScreen;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.font.FontInitializer;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.Util;

import java.lang.invoke.MethodHandles;

@Getter
@Accessors(fluent = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Client implements ClientModInitializer {

    public static Client get;

    public static Client get() {
        return Client.get;
    }

    @Getter
    private static final EventBus eventHandler = EventBus.threadSafe();

    public void start() {

        eventHandler.registerLambdaFactory("", (lookupInMethod,
                                                klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));

        FontInitializer.register();

        MenuMusicManager.get().init();
    }
    private ModuleManager moduleManager;
    private Render2D render2D;
    private MenuScreen clickGuiScreen;
    private ComponentManager componentManager;
    private CommandManager commandManager;
    private ConfigManager configManager;
    private FriendManager friendManager;
    private StaffManager staffManager;
    private daunleak.base.party.PartyManager partyManager;
    private daunleak.base.maxdamage.MaxDamageManager maxDamageManager;
    private InventoryPresetManager inventoryPresetManager;
    final RPC rpc = new RPC();
    public static String build = "5.0";
    private GuiManager guiManager;

    static {
        NetworkFixer.applyNetworkFixes();
    }

    @Override
    public void onInitializeClient() {
        NetworkFixer.applyNetworkFixes();
        rpc.startRpc();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace(System.err);
        });

        System.setProperty("java.awt.headless", "false");

        System.out.print("Вход");

        get = this;

        Lang.init();

        start();

        this.configManager = new ConfigManager();
        this.configManager.setup();

        this.friendManager = new FriendManager();
        this.friendManager.init();

        this.partyManager = new daunleak.base.party.PartyManager();
        this.partyManager.init();

        this.maxDamageManager = new daunleak.base.maxdamage.MaxDamageManager();
        this.maxDamageManager.init();

        this.staffManager = new StaffManager();
        this.staffManager.init();

        this.inventoryPresetManager = new InventoryPresetManager();
        this.inventoryPresetManager.init();

        this.moduleManager = new ModuleManager();
        this.moduleManager.init();

        this.componentManager = new ComponentManager();
        this.componentManager.init();

        this.commandManager = new CommandManager();
        this.commandManager.init();

        this.configManager.init();

        this.guiManager = new GuiManager();
        this.guiManager.init();

        daunleak.base.script.ScriptManager.get().init();

        this.render2D = new Render2D();
        this.clickGuiScreen = new MenuScreen();

        Menu.selectedTheme = guiManager.getCurrentTheme();
        Menu.preSelectedTheme = guiManager.getCurrentTheme();

        Runtime.getRuntime().addShutdownHook(new Thread(this::unload));
    }

    public void unload() {

        if (configManager != null) {
            configManager.autoSave();
        }
    }

}
