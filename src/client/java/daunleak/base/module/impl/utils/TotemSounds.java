package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.notification.NotificationManager;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.SoundUtil;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

@ModuleInfo(
        name = "TotemSounds",
        desc = "Воспроизводит звук при снятии тотема у таргета",
        category = Category.OTHER
)
public class TotemSounds extends Module {

    private static final Path SAVED_CUSTOM_SOUND = Path.of("C:/Exclusive/client1_21_11/custom_totem_sound.wav");

    public static TotemSounds getInstance() {
        return Instance.get(TotemSounds.class);
    }

    public static TotemSounds get() {
        return Instance.get(TotemSounds.class);
    }

    public ModeSetting sound = new ModeSetting(this, "Звук", "uwu", "выстрел", "200", "Кастом");
    public SliderSetting volume = new SliderSetting(this, "Громкость", 100.0F, 0.0F, 100.0F, 1.0F);
    public BooleanSetting onlyTarget = new BooleanSetting(this, "Только таргет", true);

    public ButtonSetting loadWav = new ButtonSetting(this, "Загрузить .wav", this::openFileChooser)
            .setVisible(() -> sound.is("Кастом") || sound.is("Custom"));
    public ButtonSetting deleteWav = new ButtonSetting(this, "Удалить звук", this::deleteCustomSound)
            .setVisible(() -> sound.is("Кастом") || sound.is("Custom"));

    private static File customSoundFile = null;
    private LivingEntity lastTarget = null;
    private long lastAttackTime = 0L;
    private long lastPlayTime = 0L;

    public TotemSounds() {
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
            if (Files.exists(SAVED_CUSTOM_SOUND)) {
                customSoundFile = SAVED_CUSTOM_SOUND.toFile();
                return;
            }
            File customDir = getSoundsDir();
            File defaultCustom = new File(customDir, "totem_custom.wav");
            if (defaultCustom.exists()) {
                customSoundFile = defaultCustom;
            }
        } catch (Exception ignored) {
        }
    }

    public void openFileChooser() {
        new Thread(() -> {
            try {
                FileDialog fileDialog = new FileDialog((Frame) null, "Выберите .wav звук", FileDialog.LOAD);
                fileDialog.setFile("*.wav");
                fileDialog.setFilenameFilter((dir, name) -> name.toLowerCase().endsWith(".wav"));
                fileDialog.setVisible(true);

                String directory = fileDialog.getDirectory();
                String filename = fileDialog.getFile();

                if (directory != null && filename != null) {
                    File selectedFile = new File(directory, filename);
                    if (selectedFile.exists() && selectedFile.getName().toLowerCase().endsWith(".wav")) {
                        loadCustomSoundFromFile(selectedFile, true);
                    } else {
                        mc.execute(() -> {
                            if (mc.player != null) {
                                mc.player.sendSystemMessage(Component.literal("§cОшибка: выберите .wav файл"));
                            }
                        });
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                mc.execute(() -> {
                    if (mc.player != null) {
                        mc.player.sendSystemMessage(Component.literal("§cОшибка при открытии проводника: " + e.getMessage()));
                    }
                });
            }
        }).start();
    }

    public void loadCustomSoundFromFile(File file, boolean copyToDefault) {
        if (file == null || !file.exists()) {
            return;
        }

        new Thread(() -> {
            try {
                File targetFile = file;
                if (copyToDefault) {
                    if (SAVED_CUSTOM_SOUND.getParent() != null) {
                        Files.createDirectories(SAVED_CUSTOM_SOUND.getParent());
                    }
                    Files.copy(file.toPath(), SAVED_CUSTOM_SOUND, StandardCopyOption.REPLACE_EXISTING);
                    targetFile = SAVED_CUSTOM_SOUND.toFile();

                    File soundsDir = getSoundsDir();
                    File defaultSound = new File(soundsDir, "totem_custom.wav");
                    Files.copy(file.toPath(), defaultSound.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }

                customSoundFile = targetFile;
                sound.set("Кастом");

                mc.execute(() -> {
                    NotificationManager.send("Звук тотема загружен: " + file.getName(), NotificationManager.Type.INFO);
                    if (mc.player != null) {
                        mc.player.sendSystemMessage(Component.literal("§aКастомный звук тотема загружен: " + file.getName()));
                    }
                    playSelectedSound();
                });
            } catch (Exception e) {
                e.printStackTrace();
                mc.execute(() -> {
                    NotificationManager.send("Ошибка загрузки .wav", NotificationManager.Type.WARNING);
                    if (mc.player != null) {
                        mc.player.sendSystemMessage(Component.literal("§cОшибка при сохранении звука: " + e.getMessage()));
                    }
                });
            }
        }).start();
    }

    public void deleteCustomSound() {
        try {
            Files.deleteIfExists(SAVED_CUSTOM_SOUND);
            File defaultSound = new File(getSoundsDir(), "totem_custom.wav");
            if (defaultSound.exists()) {
                defaultSound.delete();
            }
            customSoundFile = null;
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("§cКастомный звук тотема удален"));
            }
            NotificationManager.send("Кастомный звук удален", NotificationManager.Type.INFO);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void playTotemSound() {
        if (!isEnabled()) return;
        long now = System.currentTimeMillis();
        if (now - lastPlayTime < 50) return;
        lastPlayTime = now;

        playSelectedSound();
    }

    public void playSelectedSound() {
        float vol = Math.max(0.0f, Math.min(1.0f, volume.getValue() / 100.0F));
        String mode = sound.getValue();

        switch (mode) {
            case "uwu" -> {
                File soundsDir = getSoundsDir();
                File f = new File(soundsDir, "uwu.wav");
                if (f.exists()) {
                    SoundUtil.playFile(f, vol);
                } else {
                    SoundUtil.playSound_wav("uwu", vol);
                }
            }
            case "выстрел" -> {
                File soundsDir = getSoundsDir();
                File f = new File(soundsDir, "выстрел.wav");
                if (f.exists()) {
                    SoundUtil.playFile(f, vol);
                } else {
                    SoundUtil.playSound_wav("выстрел", vol);
                }
            }
            case "200" -> {
                File soundsDir = getSoundsDir();
                File f = new File(soundsDir, "200.wav");
                if (f.exists()) {
                    SoundUtil.playFile(f, vol);
                } else {
                    SoundUtil.playSound_wav("200", vol);
                }
            }
            case "Кастом", "Custom" -> {
                if (customSoundFile != null && customSoundFile.exists()) {
                    SoundUtil.playFile(customSoundFile, vol);
                } else {
                    initCustomSoundFile();
                    if (customSoundFile != null && customSoundFile.exists()) {
                        SoundUtil.playFile(customSoundFile, vol);
                    } else {
                        SoundUtil.playSound_wav("uwu", vol);
                    }
                }
            }
            default -> SoundUtil.playSound_wav("uwu", vol);
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player == null) return;
        if (event.getTarget() instanceof LivingEntity living && living != mc.player) {
            lastTarget = living;
            lastAttackTime = System.currentTimeMillis();
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getType() != EventPacket.Type.RECEIVE || event.getPacket() == null) return;
        if (!(event.getPacket() instanceof ClientboundEntityEventPacket packet)) return;
        if (packet.getEventId() != 35 || mc.level == null || mc.player == null) return;

        Entity entity = packet.getEntity(mc.level);
        if (entity == null || entity == mc.player) return;

        boolean isTarget = (AttackAura.target != null && AttackAura.target == entity)
                || (lastTarget != null && lastTarget == entity && System.currentTimeMillis() - lastAttackTime < 5000L);

        if (onlyTarget.getValue()) {
            if (!isTarget) return;
        } else {
            if (!(entity instanceof LivingEntity)) return;
        }

        playTotemSound();
    }
}
