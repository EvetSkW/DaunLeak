package daunleak.base.mixin;

import daunleak.base.module.impl.utils.UnHook;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.File;
import java.nio.file.Path;

@Mixin(PackSelectionScreen.class)
public abstract class PackScreenMixin {

    @Unique
    private static final Logger LOGGER = LoggerFactory.getLogger(PackScreenMixin.class);
    @Unique
    private static final Component OPEN_FOLDER = Component.translatable("pack.openFolder");
    @Unique
    private static final Component FOLDER_INFO = Component.translatable("pack.folderInfo");

    @Shadow
    private Path packDir;

    @Redirect(
            method = "init",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/Button$Builder;build()Lnet/minecraft/client/gui/components/Button;"
            )
    )
    private Button redirectOpenFolderButton(Button.Builder builder) {
        Component builderMessage = ((MessageAccessor) builder).getMessage();

        if (builderMessage != null && (builderMessage.equals(OPEN_FOLDER) || builderMessage.getString().equals(OPEN_FOLDER.getString()))) {
            return Button.builder(OPEN_FOLDER, (button) -> {
                File folderToOpen;

                if (UnHook.unhooked && UnHook.resourcePackFolder != null) {
                    folderToOpen = UnHook.resourcePackFolder;
                } else {
                    folderToOpen = packDir.toFile();
                }

                if (!folderToOpen.exists()) {
                    folderToOpen.mkdirs();
                }

                LOGGER.info("Opening folder: {}", folderToOpen.getPath());
                try {
                    java.awt.Desktop.getDesktop().open(folderToOpen);
                } catch (Exception e) {
                    LOGGER.warn("Could not open folder", e);
                }
            }).tooltip(Tooltip.create(FOLDER_INFO)).build();
        }
        return builder.build();
    }
}