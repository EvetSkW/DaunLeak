package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.notification.NotificationManager;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.SoundUtil;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;

@ModuleInfo(
        name = "MaceSounds",
        desc = "Кастомные звуки ударов булавой",
        category = Category.RENDER
)
public class MaceSounds extends Module {

    public static MaceSounds getInstance() {
        return Instance.get(MaceSounds.class);
    }

    public static MaceSounds get() {
        return Instance.get(MaceSounds.class);
    }

    public ModeSetting sound = new ModeSetting(this, "Звук",
            "Меганайт", "Улетела шваль", "Кимпинтяу", "Калатушечка", "Горох", "Зусу", "Я200 нахуй", "Custom");

    public ButtonSetting loadWav = new ButtonSetting(this, "Загрузить .wav", MaceSounds::loadCustomSound);

    public SliderSetting volume = new SliderSetting(this, "Громкость", 87.0F, 0.0F, 100.0F, 1.0F);

    private static File customSoundFile = null;
    private static long lastPlayTime = 0L;

    public MaceSounds() {
        sound.onAction(this::playSelectedSound);
        initCustomSoundFile();
    }

    public static File getSoundsDir() {
        File dir = new File(Minecraft.getInstance().gameDirectory, "Exclusive/sounds");
        if (!dir.exists()) {
            File alt = new File(Minecraft.getInstance().gameDirectory, "Exclusive/sounds");
            if (alt.exists()) {
                return alt;
            }
            dir.mkdirs();
        }
        return dir;
    }

    private void initCustomSoundFile() {
        try {
            File customDir = getSoundsDir();
            File defaultCustom = new File(customDir, "mace_custom.wav");
            if (defaultCustom.exists()) {
                customSoundFile = defaultCustom;
            }
        } catch (Exception ignored) {
        }
    }

    public static void loadCustomSound() {
        CompletableFuture.runAsync(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                JFileChooser chooser = new JFileChooser();
                chooser.setDialogTitle("Выберите .wav файл для булавы");
                chooser.setFileFilter(new FileNameExtensionFilter("Аудио файлы (*.wav)", "wav"));
                chooser.setAcceptAllFileFilterUsed(false);

                File customDir = getSoundsDir();
                chooser.setCurrentDirectory(customDir);

                int result = chooser.showOpenDialog(null);
                if (result == JFileChooser.APPROVE_OPTION) {
                    File selected = chooser.getSelectedFile();
                    if (selected != null && selected.exists() && selected.getName().toLowerCase().endsWith(".wav")) {
                        File target = new File(customDir, "mace_custom.wav");
                        Files.copy(selected.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        customSoundFile = target;

                        MaceSounds inst = MaceSounds.getInstance();
                        if (inst != null) {
                            inst.sound.set("Custom");
                            NotificationManager.send("Звук булавы загружен: " + selected.getName(), NotificationManager.Type.INFO);
                            inst.playSelectedSound();
                        }
                    }
                }
            } catch (Throwable t) {
                t.printStackTrace();
                NotificationManager.send("Ошибка загрузки .wav", NotificationManager.Type.WARNING);
            }
        });
    }

    public void playMaceSound() {
        if (!isEnabled()) return;
        long now = System.currentTimeMillis();
        if (now - lastPlayTime < 75) return;
        lastPlayTime = now;

        playSelectedSound();
    }

    public void playSelectedSound() {
        float vol = Math.max(0.0f, Math.min(1.0f, volume.getValue() / 100.0F));
        String mode = sound.getValue();

        switch (mode) {
            case "Меганайт" -> SoundUtil.playSound_wav("mace/meganight", vol);
            case "Улетела шваль" -> SoundUtil.playSound_wav("mace/shval", vol);
            case "Кимпинтяу" -> SoundUtil.playSound_wav("mace/kimpintyau", vol);
            case "Калатушечка" -> SoundUtil.playSound_wav("mace/kalatushechka", vol);
            case "Горох" -> SoundUtil.playSound_wav("mace/goroh", vol);
            case "Зусу" -> SoundUtil.playSound_wav("mace/zusu", vol);
            case "Я200 нахуй" -> SoundUtil.playSound_wav("mace/200", vol);
            case "Custom" -> {
                if (customSoundFile != null && customSoundFile.exists()) {
                    SoundUtil.playFile(customSoundFile, vol);
                } else {
                    File defaultCustom = new File(getSoundsDir(), "mace_custom.wav");
                    if (defaultCustom.exists()) {
                        customSoundFile = defaultCustom;
                        SoundUtil.playFile(defaultCustom, vol);
                    } else {
                        SoundUtil.playSound_wav("mace/meganight", vol);
                    }
                }
            }
            default -> SoundUtil.playSound_wav("mace/meganight", vol);
        }
    }

    public static boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (isMace(stack)) {
            playMaceSound();
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getType() != EventPacket.Type.RECEIVE || event.getPacket() == null) return;
        if (event.getPacket() instanceof ClientboundSoundPacket soundPacket) {
            String soundId = soundPacket.getSound().value().location().getPath();
            if (isMaceSound(soundId)) {
                event.cancel();
                playMaceSound();
            }
        } else if (event.getPacket() instanceof ClientboundSoundEntityPacket entitySoundPacket) {
            String soundId = entitySoundPacket.getSound().value().location().getPath();
            if (isMaceSound(soundId)) {
                event.cancel();
                playMaceSound();
            }
        }
    }

    public static boolean isMaceSound(String soundPath) {
        if (soundPath == null) return false;
        String lower = soundPath.toLowerCase();
        return lower.contains("mace.smash") || lower.contains("mace_smash")
                || lower.equals("item.mace.smash_air")
                || lower.equals("item.mace.smash_ground")
                || lower.equals("item.mace.smash_ground_heavy");
    }
}
