package daunleak.base.mixin;

import daunleak.base.Client;
import daunleak.base.module.impl.utils.UnHook;
import daunleak.base.screen.MainMenuScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public class TitleScreenMixin {
    private static boolean welcomed = false;

    @Inject(method = "init", at = @At("HEAD"))
    private void onInit(CallbackInfo ci) {
        if (Client.get().moduleManager().get(UnHook.class).isEnabled()) {
        } else {
            if (!welcomed) {
                welcomed = true;
            } else {
                MinecraftClient.getInstance().setScreen(new MainMenuScreen());
            }
        }
    }
}
