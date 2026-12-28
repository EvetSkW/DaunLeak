package daunleak.base.mixin;

import daunleak.base.manager.event_impl.EventKey;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void onKey(long window, int action, KeyEvent input, CallbackInfo ci) {
        Screen screen = minecraft.gui.screen();

        int key = input.key();

        if (key == -1 || key == 0) return;

        if (key >= 0 && key <= 7) return;

        boolean isInvMove = daunleak.base.module.impl.movement.InventoryMove.getInstance() != null && daunleak.base.module.impl.movement.InventoryMove.getInstance().isEnabled();
        boolean allowScreen = screen == null || (isInvMove && (screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen || screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen));

        if (action == 1 && allowScreen) {
            EventKey event = new EventKey(key);
            event.hook();
        }
    }
}

