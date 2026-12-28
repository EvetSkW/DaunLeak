package daunleak.base.display;

import daunleak.base.Client;
import daunleak.base.manager.DragComponent;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.*;
import daunleak.base.display.interfaceimpl.*;
import daunleak.base.utils.other.Instance;
import org.joml.Vector2f;

@ModuleInfo(
        name = "Inter Face",
        desc = "У модуля нету описания",

        category = Category.RENDER
)
public class InterFace extends Module {

    public static InterFace getInstance() {
        return Instance.get(InterFace.class);
    }

    public MultiBooleanSetting element = new MultiBooleanSetting(this, "Элементы",
            new BooleanSetting("Water mark", true),
            new BooleanSetting("Key Binds", true),
            new BooleanSetting("Potions", true),
            new BooleanSetting("Armor", true),
            new BooleanSetting("Cooldowns", true),
            new BooleanSetting("Music Player", true),
            new BooleanSetting("Notifications", true),
            new BooleanSetting("Target Hud", true),
            new BooleanSetting("Item hud",true),
            new BooleanSetting("Staff List", true),
            new BooleanSetting("Hotbar", true));


    public MultiBooleanSetting watermarkElements = new MultiBooleanSetting(this, "Настройки",
            new BooleanSetting("Coordinates", true),
            new BooleanSetting("Discord", true),
            new BooleanSetting("Ping", true),
            new BooleanSetting("FPS", true),
            new BooleanSetting("BPS", true),
            new BooleanSetting("Time", true),
            new BooleanSetting("Server", false));

    public ModeSetting armorPosition = new ModeSetting(this, "Позиция брони",
            "Рядом с хотбаром", "Над иконками голода", "Свободная");
    public ModeSetting armorMode = armorPosition;

    public ModeSetting targetHudMode = new ModeSetting(this, "Вид TargetHud", "Полоска", "Кружочек");
    public ModeSetting targetHudArmorPos = new ModeSetting(this, "Позиция брони TargetHud", "Сверху", "Внутри");
    public BooleanSetting targetHudParticles = new BooleanSetting(this, "Частицы TargetHud", true);


    public SliderSetting sizeHud = new SliderSetting(this,"Размер интерфейса",1.0F,0.5F,1.5F,0.05F);
    public SliderSetting alphaHUD = new SliderSetting(this,"Прозрачность худа",0.75F,0.0F,0.9F,0.05F);
    public SliderSetting volume = new SliderSetting(this, "Громкость уведомления", 0.5F, 0.1F, 1.0F, 0.1F);

    public float watermarkBlurValue = 1.0F;
    public float bindsBlurValue = 1.0F;
    public float potionsBlurValue = 1.0F;
    public float cooldownBlurValue = 1.0F;
    public float targetHudBlurValue = 1.0F;
    public float armorBlurValue = 1.0F;
    public float musicBlurValue = 1.0F;
    public float itemHudBlurValue = 1.0F;
    public float staffListBlurValue = 1.0F;
    public float hotbarBlurValue = 1.0F;

    public float watermarkAlphaValue = 1.0F;
    public float bindsAlphaValue = 1.0F;
    public float potionsAlphaValue = 1.0F;
    public float cooldownAlphaValue = 1.0F;
    public float targetHudAlphaValue = 1.0F;
    public float armorAlphaValue = 1.0F;
    public float musicAlphaValue = 1.0F;
    public float itemHudAlphaValue = 1.0F;
    public float staffListAlphaValue = 1.0F;
    public float hotbarAlphaValue = 1.0F;

    public BooleanSetting notifyEffects = new BooleanSetting(this, "эффектах", true);
    public BooleanSetting notifyModules = new BooleanSetting(this, "модулях", true);
    public BooleanSetting notifyArmor = new BooleanSetting(this, "броне", true);

    public DragSetting waterMark = new DragSetting(this, "WaterMark", new Vector2f(400, 10));
    public DragSetting information = new DragSetting(this, "Information", new Vector2f(10, 30));
    public DragSetting keyBind = new DragSetting(this, "Key Binds", new Vector2f(10, 50));
    public DragSetting potion = new DragSetting(this, "Potions", new Vector2f(90, 50));
    public DragSetting armor = new DragSetting(this, "Armor", new Vector2f(90, 80));
    public DragSetting cooldowns = new DragSetting(this, "Cooldowns", new Vector2f(10, 150));
    public DragSetting music = new DragSetting(this, "Music Player", new Vector2f(10, 400));
    public DragSetting arrayList = new DragSetting(this, "ArrayList", new Vector2f(90, 40));
    public DragSetting notifications = new DragSetting(this, "Notifications", new Vector2f(200, 200));
    public DragSetting targetHudDrag = new DragSetting(this, "Target Hud", new Vector2f(90, 40));
    public DragSetting itemHud = new DragSetting(this, "Item hud", new Vector2f(200, 90));
    public DragSetting useTracker = new DragSetting(this, "Use Tracker", new Vector2f(200, 120));
    public DragSetting staffListDrag = new DragSetting(this, "Staff List", new Vector2f(10, 250));
    public DragSetting hotbar = new DragSetting(this, "Hotbar", new Vector2f(200, 500));

    private final WaterMark waterMarkElemnt = new WaterMark();
    private final Information informationElemnt = new Information();
    private final KeyBinds keyBinds = new KeyBinds();
    private final Potions potions = new Potions();
    private final Armor armorHud = new Armor();
    private final Cooldowns cooldownsHud = new Cooldowns();
    private final MusicHud musicHud = new MusicHud();
    private final ArrayListHud arrayListHud = new ArrayListHud();
    private final Notify notifyHud = new Notify();
    private final TargetHud targetHud = new TargetHud();
    private final UseTrackerHud useTrackerHud = new UseTrackerHud();
    private final ItemHud itemHudElement = new ItemHud();
    private final StaffList staffList = new StaffList();
    private final Hotbar hotbarElement = new Hotbar();

    public InterFace() {
        waterMark.structure = true;
        hotbar.structure = true;
        loadHudSettings();
    }

    @Override
    protected void onDisable() {
        musicHud.shutdown();
        saveHudSettings();
    }

    @Override
    protected void onEnable() {
        loadHudSettings();
    }

    public void saveHudSettings() {
        try {
            java.io.File configFile = new java.io.File("config/hud_settings.txt");
            configFile.getParentFile().mkdirs();

            try (java.io.PrintWriter writer = new java.io.PrintWriter(configFile)) {
                writer.println("watermarkBlur:" + watermarkBlurValue);
                writer.println("watermarkAlpha:" + watermarkAlphaValue);
                writer.println("bindsBlur:" + bindsBlurValue);
                writer.println("bindsAlpha:" + bindsAlphaValue);
                writer.println("potionsBlur:" + potionsBlurValue);
                writer.println("potionsAlpha:" + potionsAlphaValue);
                writer.println("cooldownBlur:" + cooldownBlurValue);
                writer.println("cooldownAlpha:" + cooldownAlphaValue);
                writer.println("targetHudBlur:" + targetHudBlurValue);
                writer.println("targetHudAlpha:" + targetHudAlphaValue);
                writer.println("armorBlur:" + armorBlurValue);
                writer.println("armorAlpha:" + armorAlphaValue);
                writer.println("musicBlur:" + musicBlurValue);
                writer.println("musicAlpha:" + musicAlphaValue);
                writer.println("itemHudBlur:" + itemHudBlurValue);
                writer.println("itemHudAlpha:" + itemHudAlphaValue);
                writer.println("staffListBlur:" + staffListBlurValue);
                writer.println("staffListAlpha:" + staffListAlphaValue);
                writer.println("hotbarBlur:" + hotbarBlurValue);
                writer.println("hotbarAlpha:" + hotbarAlphaValue);
                writer.println("targetHudMode:" + targetHudMode.getValue());
                writer.println("targetHudArmorPos:" + targetHudArmorPos.getValue());
                writer.println("targetHudParticles:" + targetHudParticles.getValue());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void resetHudSettings() {
        watermarkBlurValue = 1.0F;
        bindsBlurValue = 1.0F;
        potionsBlurValue = 1.0F;
        cooldownBlurValue = 1.0F;
        targetHudBlurValue = 1.0F;
        armorBlurValue = 1.0F;
        musicBlurValue = 1.0F;
        itemHudBlurValue = 1.0F;
        staffListBlurValue = 1.0F;
        hotbarBlurValue = 1.0F;

        watermarkAlphaValue = 1.0F;
        bindsAlphaValue = 1.0F;
        potionsAlphaValue = 1.0F;
        cooldownAlphaValue = 1.0F;
        targetHudAlphaValue = 1.0F;
        armorAlphaValue = 1.0F;
        musicAlphaValue = 1.0F;
        itemHudAlphaValue = 1.0F;
        staffListAlphaValue = 1.0F;
        hotbarAlphaValue = 1.0F;

        saveHudSettings();
    }

    private void loadHudSettings() {
        try {
            java.io.File configFile = new java.io.File("config/hud_settings.txt");
            if (!configFile.exists()) return;

            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(configFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(":");
                    if (parts.length != 2) continue;

                    String key = parts[0];
                    if (key.equals("targetHudMode")) {
                        targetHudMode.set(parts[1]);
                        continue;
                    }
                    if (key.equals("targetHudArmorPos")) {
                        targetHudArmorPos.set(parts[1]);
                        continue;
                    }
                    if (key.equals("targetHudParticles")) {
                        targetHudParticles.set(Boolean.parseBoolean(parts[1]));
                        continue;
                    }
                    float value = Float.parseFloat(parts[1]);
                    if (key.endsWith("Alpha") && value < 0.7F) {
                        value = 1.0F;
                    }

                    switch (key) {
                        case "watermarkBlur" -> watermarkBlurValue = value;
                        case "watermarkAlpha" -> watermarkAlphaValue = value;
                        case "bindsBlur" -> bindsBlurValue = value;
                        case "bindsAlpha" -> bindsAlphaValue = value;
                        case "potionsBlur" -> potionsBlurValue = value;
                        case "potionsAlpha" -> potionsAlphaValue = value;
                        case "cooldownBlur" -> cooldownBlurValue = value;
                        case "cooldownAlpha" -> cooldownAlphaValue = value;
                        case "targetHudBlur" -> targetHudBlurValue = value;
                        case "targetHudAlpha" -> targetHudAlphaValue = value;
                        case "armorBlur" -> armorBlurValue = value;
                        case "armorAlpha" -> armorAlphaValue = value;
                        case "musicBlur" -> musicBlurValue = value;
                        case "musicAlpha" -> musicAlphaValue = value;
                        case "itemHudBlur" -> itemHudBlurValue = value;
                        case "itemHudAlpha" -> itemHudAlphaValue = value;
                        case "staffListBlur" -> staffListBlurValue = value;
                        case "staffListAlpha" -> staffListAlphaValue = value;
                        case "hotbarBlur" -> hotbarBlurValue = value;
                        case "hotbarAlpha" -> hotbarAlphaValue = value;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || !isEnabled()) return;
        if (element.getValue("Music Player")) musicHud.onTick();
        if (element.getValue("Notifications")) {
            notifyHud.onTick(notifyModules, notifyArmor, notifyEffects);
        }
    }

    @EventHandler
    public void onMousePress(MousePressEvent event) {
        if (!isEnabled()) return;
        if (element.getValue("Music Player")) musicHud.onMouseClick(event);
        if (element.getValue("Water mark")) waterMarkElemnt.onMouseClick(event);
        if (element.getValue("Potions")) potions.onMouseClick(event);
        if (element.getValue("Armor")) armorHud.onMouseClick(event);
        if (element.getValue("Item hud")) itemHudElement.onMouseClick(event);
        if (element.getValue("Target Hud")) targetHud.onMouseClick(event);
        if (element.getValue("Staff List")) staffList.onMouseClick(event);
        if (element.getValue("Hotbar")) hotbarElement.onMouseClick(event);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled()) return;
        if (element.getValue("Potions")) potions.onPacket(event);
    }

    public DragSetting getDragSetting(String name) {
        return switch (name) {
            case "Water mark" -> waterMark;
            case "Information" -> information;
            case "Key Binds" -> keyBind;
            case "Potions" -> potion;
            case "Armor" -> armor;
            case "Cooldowns" -> cooldowns;
            case "Music Player" -> music;
            case "ArrayList" -> arrayList;
            case "Notifications" -> notifications;
            case "Target Hud" -> targetHudDrag;
            case "Use Tracker" -> useTracker;
            case "Item hud" -> itemHud;
            case "Staff List" -> staffListDrag;
            case "Hotbar" -> hotbar;
            default -> null;
        };
    }

    private void renderElement(String name, EventDisplay eventDisplay) {
        switch (name) {
            case "Water mark" -> {
                if (element.getValue("Water mark")) {
                    waterMarkElemnt.onRender(waterMark, this);
                    Client.get().render2D().flushAll();
                }
            }
            case "Key Binds" -> {
                if (element.getValue("Key Binds")) {
                    keyBinds.onRender(keyBind, this);
                    Client.get().render2D().flushAll();
                }
            }
            case "Potions" -> {
                if (element.getValue("Potions")) {
                    potions.onRender(potion, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Armor" -> {
                if (element.getValue("Armor")) {
                    armorHud.onRender(armor, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Cooldowns" -> {
                if (element.getValue("Cooldowns")) {
                    cooldownsHud.onRender(cooldowns, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Music Player" -> {
                if (element.getValue("Music Player")) {
                    musicHud.onRender(music, this);
                    Client.get().render2D().flushAll();
                }
            }

            case "Notifications" -> {
                if (element.getValue("Notifications")) {
                    notifyHud.onRender(notifications, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Target Hud" -> {
                if (element.getValue("Target Hud")) {
                    targetHud.onRender(targetHudDrag, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }

            case "Item hud" -> {
                if (element.getValue("Item hud")) {
                    itemHudElement.onRender(itemHud, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Staff List" -> {
                if (element.getValue("Staff List")) {
                    staffList.onRender(staffListDrag, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
            case "Hotbar" -> {
                if (element.getValue("Hotbar")) {
                    hotbarElement.onRender(hotbar, this, eventDisplay);
                    Client.get().render2D().flushAll();
                }
            }
        }
    }

    @EventHandler
    public void onDisplayEvent(EventDisplay eventDisplay) {
        if (mc.player == null || mc.world == null || !isEnabled()) return;

        DragSetting selected = null;
        try {
            DragComponent dragComp = Client.get().componentManager().get(DragComponent.class);
            if (dragComp != null) {
                selected = dragComp.getSelected();
            }
        } catch (Exception ignored) {}

        String[] elements = {
                "Water mark", "Information", "Key Binds", "Potions", "Armor",
                "Cooldowns", "Music Player", "ArrayList", "Notifications",
                "Target Hud", "Use Tracker", "Item hud", "Staff List", "Hotbar"
        };

        String selectedName = null;
        for (String el : elements) {
            DragSetting ds = getDragSetting(el);
            if (selected != null && ds == selected) {
                selectedName = el;
            } else {
                renderElement(el, eventDisplay);
            }
        }

        if (selectedName != null) {
            renderElement(selectedName, eventDisplay);
        }
    }
}
