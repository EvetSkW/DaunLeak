package daunleak.base.mixin;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.event_impl.EventLook;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.manager.event_impl.MouseReleaseEvent;
import daunleak.base.screen.editor.OverlayEditor;
import daunleak.base.screen.editor.OverlayEditors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import daunleak.base.utils.math.InputCodes;
import daunleak.base.utils.math.ScrollUtil;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(MouseHandler.class)
public class MouseMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "onButton", at = @At("HEAD"))
    private void onMouseButton(long window, MouseButtonInfo input, int action, CallbackInfo ci) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null && (action == InputCodes.PRESS || action == InputCodes.RELEASE)) {
            editor.rawMouseButton(editorMouseX(minecraft.mouseHandler.xpos()), editorMouseY(minecraft.mouseHandler.ypos()),
                    input.button(), action == InputCodes.PRESS);
        }

        boolean isInvMove = daunleak.base.module.impl.movement.InventoryMove.getInstance() != null && daunleak.base.module.impl.movement.InventoryMove.getInstance().isEnabled();
        boolean allowScreen = minecraft.gui.screen() == null || (isInvMove && (minecraft.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen || minecraft.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen)) || minecraft.gui.screen() instanceof ChatScreen;
        if (action == 1 && allowScreen) {
            EventKey event = new EventKey(input.button());
            event.hook();
        }

        if (action == 1 && minecraft.gui.screen() == null || action == 1 && minecraft.gui.screen() instanceof ChatScreen) {

            double mouseX = minecraft.mouseHandler.xpos();
            double mouseY = minecraft.mouseHandler.ypos();

            double d0 = mouseX * minecraft.getWindow().getGuiScaledWidth()
                    / minecraft.getWindow().getScreenWidth();

            double d1 = mouseY * minecraft.getWindow().getGuiScaledHeight()
                    / minecraft.getWindow().getScreenHeight();

            Screen screen = minecraft.gui.screen();
            MousePressEvent event = new MousePressEvent(input.button(), action, input.modifiers(), screen,d0,d1);

            event.hook();
        }

        if (action != 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() == null) return;

        double x = mc.mouseHandler.xpos()
                * mc.getWindow().getGuiScaledWidth()
                / mc.getWindow().getScreenWidth();

        double y = mc.mouseHandler.ypos()
                * mc.getWindow().getGuiScaledHeight()
                / mc.getWindow().getScreenHeight();

        new MouseReleaseEvent(x, y, input.button(), mc.gui.screen()).hook();

    }

    @Inject(method = "onScroll", at = @At("HEAD"))
    private void onMouseScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        ScrollUtil.onScroll(xOffset, yOffset);
    }

    @Inject(method = "onMove", at = @At("TAIL"))
    private void onEditorCursorPos(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) {
            editor.rawMouseMoved(editorMouseX(x), editorMouseY(y));
        }
    }

    @Unique
    private float editorMouseX(double rawX) {
        float scaleFix = 2F / (float) minecraft.getWindow().getGuiScale();
        return (float) (MouseHandler.getScaledXPos(minecraft.getWindow(), rawX) / scaleFix);
    }

    @Unique
    private float editorMouseY(double rawY) {
        float scaleFix = 2F / (float) minecraft.getWindow().getGuiScale();
        return (float) (MouseHandler.getScaledYPos(minecraft.getWindow(), rawY) / scaleFix);
    }

    @Inject(
            method = "turnPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
            ),
            locals = LocalCapture.CAPTURE_FAILHARD,
            cancellable = true
    )
    private void onLook(double timeDelta, CallbackInfo ci, double i, double j) {
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {

            EventLook event = new EventLook(i, j);
            event.hook();
            if (!event.isCancelled()) {
                client.player.turn(event.yaw, event.pitch);
            }
            ci.cancel();
        }
    }

}
