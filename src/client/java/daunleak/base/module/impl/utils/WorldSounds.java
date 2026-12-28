package daunleak.base.module.impl.utils;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;

@ModuleInfo(
        name = "WorldSounds",
        desc = "Настройка громкости и отключения звуков мира",
        category = Category.OTHER
)
public class WorldSounds extends Module {

    public static WorldSounds getInstance() {
        return Instance.get(WorldSounds.class);
    }

    public static WorldSounds get() {
        return Instance.get(WorldSounds.class);
    }

    public final MultiBooleanSetting items = new MultiBooleanSetting(
            this,
            "Убирать звуки",
            BooleanSetting.of("Трезубец", true),
            BooleanSetting.of("Пузырек опыта", true),
            BooleanSetting.of("Фейерверк", true)
    );

    public final SliderSetting volume = new SliderSetting(
            this,
            "Громкость",
            100.0F,
            0.0F,
            100.0F,
            1.0F
    );

    public float getVolumeMultiplier() {
        if (!isEnabled()) return 1.0F;
        return Math.max(0.0F, Math.min(1.0F, volume.getValue() / 100.0F));
    }

    public boolean shouldCancelSound(String soundPath) {
        if (!isEnabled() || soundPath == null) return false;
        String lower = soundPath.toLowerCase();

        if (items.getValue("Трезубец") && lower.contains("trident")) {
            return true;
        }

        if (items.getValue("Пузырек опыта") && (lower.contains("experience_bottle") || lower.contains("experience_orb"))) {
            return true;
        }

        if ((items.getValue("Фейерверк") || items.getValue("Фейрверк")) && lower.contains("firework")) {
            return true;
        }

        return false;
    }
}
