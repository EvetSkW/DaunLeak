package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.SoundUtil;
import net.minecraft.client.MinecraftClient;

import java.io.File;

@ModuleInfo(
        name = "HitSound",
        desc = "Кастомные звуки попадания по врагам",
        category = Category.OTHER
)
public class HitSound extends Module {

    public static HitSound getInstance() {
        return Instance.get(HitSound.class);
    }

    public SliderSetting volume = new SliderSetting(this, "Громкость", 100.0F, 0.0F, 100.0F, 1.0F);

    @EventHandler
    public void onEvent(AttackEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (event.getTarget() == null) return;

        float vol = volume.getValue() / 100.0F;
        playHitSound(vol);
    }

    private void playHitSound(float volume) {
        File soundsDir = getSoundsDir();
        File critFile = new File(soundsDir, "crit.wav");
        if (critFile.exists()) {
            SoundUtil.playFile(critFile, volume);
        } else {
            SoundUtil.playSound_wav("crit", volume);
        }
    }

    public static File getSoundsDir() {
        File dir = new File(MinecraftClient.getInstance().runDirectory, "Exclusive/sounds");
        if (!dir.exists()) {
            File alt = new File(MinecraftClient.getInstance().runDirectory, "Exclusive/sounds");
            if (alt.exists()) {
                return alt;
            }
            dir.mkdirs();
        }
        return dir;
    }
}
