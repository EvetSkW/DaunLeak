package daunleak.base.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameMenuScreen.class)
public class GameMenuScreenMixin {

    @Shadow
    private ButtonWidget exitButton;

    @Inject(method = "render", at = @At("HEAD"))
    private void pvpSafe$disableExit(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (exitButton != null) {
        }
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void cancelBackgroundBlur(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ci.cancel();
    }
}
