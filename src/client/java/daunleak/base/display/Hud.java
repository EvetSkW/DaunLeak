package daunleak.base.display;

import daunleak.base.module.api.settings.impl.*;
import daunleak.base.utils.animation.satoshi.Animation;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.render.GifTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.*;

@ModuleInfo(
        name = "Hud",
        desc = "У модуля нету описания",

        category = Category.RENDER
)
public class Hud extends Module {

    public BooleanSetting waterMark = new BooleanSetting("Лого клиента", true);

    public BooleanSetting cortds = new BooleanSetting("Координаты", true);

    public BooleanSetting bpstps = new BooleanSetting("BPS и TPS", true);

    public BooleanSetting porionList = new BooleanSetting("Активные эффекты", true);

    public BooleanSetting keybindslist = new BooleanSetting("Активные клавиши", true);

    public BooleanSetting arrayListHude = new BooleanSetting("Аррай лист", false);
    public BooleanSetting armorHud = new BooleanSetting("Armor", true);
    public BooleanSetting inventoryHud = new BooleanSetting("Inventory", true);

    public MultiBooleanSetting elempt = new MultiBooleanSetting(this, "Отображать", waterMark, keybindslist, porionList, bpstps, cortds, arrayListHude, armorHud, inventoryHud);

    public SliderSetting volume = new SliderSetting(this, "Громкость уведомления", 0.5F, 0.1F, 1.0F, 0.1F);
    public ModeSetting typeNotify = new ModeSetting(this, "Тип уведомления",
            "Первый", "Второй", "Третий");

    public daunleak.base.utils.animation.Animation withpan = new daunleak.base.utils.animation.Animation();

    public static boolean getShadow() {
        return false;
    }

    public static int getVisualsColor() {

        return ThemeColor.getVisualColor();
    }

    public static int getHudColor() {

        return ThemeColor.getHudColor();
    }

    public DragSetting watermark_drag = new DragSetting(this, "watermark_draggings");
    public DragSetting keybinds_drag = new DragSetting(this, "Keybinds_dragings");
    public DragSetting potions_drag = new DragSetting(this, "Potions_dragings");
    public DragSetting clickbinds_drag = new DragSetting(this, "ClickBinds_dragings", new org.joml.Vector2f(8, 100));
    public DragSetting arraylist_drag = new DragSetting(this, "ArrayList_dragings", new org.joml.Vector2f(10000, 4));
    public DragSetting armor_drag = new DragSetting(this, "Armor_dragings", new org.joml.Vector2f(160, 90));
    public DragSetting inventory_drag = new DragSetting(this, "Inventory_dragings", new org.joml.Vector2f(160, 170));

    public DragSetting cords_drag = new DragSetting(this, "Cords_dragings", new org.joml.Vector2f(-999, -999));
    public DragSetting bps_drag = new DragSetting(this, "Bps_dragings", new org.joml.Vector2f(-999, -999));
    public DragSetting tps_drag = new DragSetting(this, "Tps_dragings", new org.joml.Vector2f(-999, -999));

    public static float getAlpha() {
        return ThemeColor.getOpacity() < 0.98f ? ThemeColor.getOpacity() : 0.98F;
    }

    private float smoothMaxKeyWidth = -1f;
    public daunleak.base.utils.animation.Animation mainAnim = new daunleak.base.utils.animation.Animation();

    private static class EffectData {
        String name;
        String duration;
        daunleak.base.utils.animation.Animation animation;
        boolean active;
        boolean negative;
        int durationTicks;
        int lvl;
        StatusEffectInstance effectInstance;

        public EffectData(String name, String duration, int lvl, boolean negative, int durationTicks, StatusEffectInstance effectInstance) {
            this.name = name;
            this.duration = duration;
            this.lvl = lvl;
            this.negative = negative;
            this.durationTicks = durationTicks;
            this.animation = new daunleak.base.utils.animation.Animation();
            this.active = true;
            this.effectInstance = effectInstance;
        }
    }

    public daunleak.base.utils.animation.Animation keybindsWidthAnim = new daunleak.base.utils.animation.Animation();
    public daunleak.base.utils.animation.Animation keybindsMaxKeyWidthAnim = new daunleak.base.utils.animation.Animation();
    private final Map<String, EffectData> displayedEffects = new LinkedHashMap<>();

    Animation animation = new EaseInOutQuad(200, 1);
    public MinecraftClient mc = MinecraftClient.getInstance();

    private double prevX, prevY, prevZ;
    private long prevTime;
    private float bps;

    private GifTexture testGif;
    private boolean gifLoaded = false;
}
