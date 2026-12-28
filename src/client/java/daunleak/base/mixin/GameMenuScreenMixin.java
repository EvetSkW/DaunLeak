package daunleak.base.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public class GameMenuScreenMixin {

    @Shadow
    private Button disconnectButton;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void pvpSafe$disableExit(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (disconnectButton != null) {
        }
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void cancelBackgroundBlur(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ci.cancel();
    }
}
