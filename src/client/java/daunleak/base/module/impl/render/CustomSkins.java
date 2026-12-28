package daunleak.base.module.impl.render;

import com.mojang.blaze3d.platform.NativeImage;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.utils.other.Instance;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

@ModuleInfo(
        name = "Custom Skins",
        desc = "Установка кастомного скина на головы игроков (PLAYER_HEAD)",
        category = Category.RENDER
)
public class CustomSkins extends Module {

    private static final Path SAVED_CUSTOM_IMAGE = Path.of("C:/Exclsuive/client1_21_11/custom_skin.png");

    public final BooleanSetting playerHead = new BooleanSetting(this, "Голова игрока", true);

    public final ButtonSetting loadCustomImage = new ButtonSetting(this, "Загрузить PNG", this::openFileChooser);
    public final ButtonSetting deleteCustomImage = new ButtonSetting(this, "Удалить скин", this::deleteCustomImage);

    private Identifier customSkinIdentifier = null;
    private boolean customSkinLoaded = false;
    private String customSkinPath = null;

    public CustomSkins() {
        loadSavedCustomImage();
    }

    public static CustomSkins get() {
        return Instance.get(CustomSkins.class);
    }

    public static CustomSkins getInstance() {
        return Instance.get(CustomSkins.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (!customSkinLoaded && Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadSavedCustomImage();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (!customSkinLoaded && Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadSavedCustomImage();
        }
    }

    public boolean hasCustomSkin() {
        return customSkinLoaded && customSkinIdentifier != null;
    }

    public Identifier getSkinIdentifier() {
        return customSkinIdentifier;
    }

    public boolean shouldApplyToHead() {
        return isEnabled() && playerHead.getValue() && hasCustomSkin();
    }

    public void loadSavedCustomImage() {
        if (Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadCustomImageFromFile(SAVED_CUSTOM_IMAGE.toFile(), false);
        } else {
            customSkinLoaded = false;
            customSkinIdentifier = null;
        }
    }

    public void loadCustomImageFromFile(File file, boolean copyToDefault) {
        if (file == null || !file.exists()) {
            customSkinLoaded = false;
            customSkinIdentifier = null;
            return;
        }

        new Thread(() -> {
            try {
                File targetFile = file;
                if (copyToDefault) {
                    if (SAVED_CUSTOM_IMAGE.getParent() != null) {
                        Files.createDirectories(SAVED_CUSTOM_IMAGE.getParent());
                    }
                    Files.copy(file.toPath(), SAVED_CUSTOM_IMAGE, StandardCopyOption.REPLACE_EXISTING);
                    targetFile = SAVED_CUSTOM_IMAGE.toFile();
                }

                final File finalFile = targetFile;
                mc.execute(() -> {
                    try {
                        if (customSkinIdentifier != null && customSkinLoaded) {
                            try {
                                mc.getTextureManager().release(customSkinIdentifier);
                            } catch (Exception ignored) {}
                        }

                        customSkinIdentifier = Identifier.fromNamespaceAndPath("client", "custom/skin_" + System.currentTimeMillis());

                        try (InputStream stream = new FileInputStream(finalFile)) {
                            NativeImage image = NativeImage.read(stream);
                            DynamicTexture texture = new DynamicTexture(
                                    () -> "custom_skin",
                                    image
                            );

                            mc.getTextureManager().register(customSkinIdentifier, texture);
                            customSkinPath = finalFile.getAbsolutePath();
                            customSkinLoaded = true;

                            if (copyToDefault && mc.player != null) {
                                mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aКастомный скин загружен: " + finalFile.getName()));
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        customSkinLoaded = false;
                        customSkinIdentifier = null;
                        if (copyToDefault && mc.player != null) {
                            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cОшибка при загрузке скина: " + e.getMessage()));
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                customSkinLoaded = false;
                customSkinIdentifier = null;
                if (copyToDefault) {
                    mc.execute(() -> {
                        if (mc.player != null) {
                            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cОшибка при сохранении скина: " + e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void deleteCustomImage() {
        try {
            Files.deleteIfExists(SAVED_CUSTOM_IMAGE);
            if (customSkinIdentifier != null && customSkinLoaded) {
                try {
                    mc.getTextureManager().release(customSkinIdentifier);
                } catch (Exception ignored) {}
            }
            customSkinLoaded = false;
            customSkinIdentifier = null;
            customSkinPath = null;
            if (mc.player != null) {
                mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cКастомный скин удален"));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void openFileChooser() {
        new Thread(() -> {
            try {
                FileDialog fileDialog = new FileDialog((Frame) null, "Выберите PNG скин", FileDialog.LOAD);
                fileDialog.setFile("*.png");
                fileDialog.setFilenameFilter((dir, name) -> name.toLowerCase().endsWith(".png"));
                fileDialog.setVisible(true);

                String directory = fileDialog.getDirectory();
                String filename = fileDialog.getFile();

                if (directory != null && filename != null) {
                    File selectedFile = new File(directory, filename);

                    if (selectedFile.exists() && selectedFile.getName().toLowerCase().endsWith(".png")) {
                        loadCustomImageFromFile(selectedFile, true);
                    } else {
                        mc.execute(() -> {
                            if (mc.player != null) {
                                mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cОшибка: выберите PNG файл"));
                            }
                        });
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                mc.execute(() -> {
                    if (mc.player != null) {
                        mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cОшибка при открытии проводника: " + e.getMessage()));
                    }
                });
            }
        }).start();
    }
}
