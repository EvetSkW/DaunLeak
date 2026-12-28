package daunleak.base.module.impl.utils;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.SoundUtil;

@ModuleInfo(
        name = "Client Sounds",
        desc = "Настройка звуков включения и выключения модулей",
        category = Category.OTHER,
        autoEnabled = true
)
public class ClientSounds extends Module {

    public static ClientSounds getInstance() {
        return Instance.get(ClientSounds.class);
    }

    public ModeSetting soundMode = new ModeSetting(this, "Звук",
            "Первый", "Второй", "Третий");

    public SliderSetting volume = new SliderSetting(this, "Громкость", 0.5F, 0.1F, 1.0F, 0.1F);

    /**
     * Возвращает имя звукового файла для включения модуля в зависимости от текущего режима.
     */
    public String getEnableSound() {
        if (soundMode.is("Первый")) {
            return "tone_enable";
        } else if (soundMode.is("Второй")) {
            return "notify_enable";
        } else if (soundMode.is("Третий")) {
            return "akrien_enable";
        } else if (soundMode.is("Четвертый")) {
            return "enable3";
        } else if (soundMode.is("Пятый")) {
            return "enable4";
        } else if (soundMode.is("Шестой")) {
            return "module_enable";
        }
        return "tone_enable";
    }

    /**
     * Возвращает имя звукового файла для выключения модуля в зависимости от текущего режима.
     */
    public String getDisableSound() {
        if (soundMode.is("Первый")) {
            return "tone_disable";
        } else if (soundMode.is("Второй")) {
            return "notify_disable";
        } else if (soundMode.is("Третий")) {
            return "akrien_disable";
        } else if (soundMode.is("Четвертый")) {
            return "disable3";
        } else if (soundMode.is("Пятый")) {
            return "disable4";
        } else if (soundMode.is("Шестой")) {
            return "module_disable";
        }
        return "tone_disable";
    }

    /**
     * Воспроизводит звук включения модуля.
     */
    public void playEnableSound() {
        if (!isEnabled()) return;
        SoundUtil.playSound_wav(getEnableSound(), volume.getValue());
    }

    /**
     * Воспроизводит звук выключения модуля.
     */
    public void playDisableSound() {
        if (!isEnabled()) return;
        SoundUtil.playSound_wav(getDisableSound(), volume.getValue());
    }
}
