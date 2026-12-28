package daunleak.base.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import daunleak.base.Client;
import daunleak.base.module.impl.player.LockSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ContainerInput;

@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {

    @Unique private static final int BTN_W = 52;
    @Unique private static final int BTN_H = 12;
    @Unique private static final int BTN_OFFSET_X = 3;
    @Unique private static final int BTN_OFFSET_Y = -15;

    @Unique private int btnX, btnY;
    @Unique private boolean hovered = false;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void onRender(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        InventoryScreen self = (InventoryScreen) (Object) this;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int screenX = ((HandledScreenAccessor) self).getScreenX();
        int screenY = ((HandledScreenAccessor) self).getScreenY();

        btnX = screenX + BTN_OFFSET_X;
        btnY = screenY + BTN_OFFSET_Y;

        hovered = mouseX >= btnX && mouseX <= btnX + BTN_W
                && mouseY >= btnY && mouseY <= btnY + BTN_H;

        int bg = hovered ? 0xFFCC3333 : 0xFF882222;
        ctx.fill(btnX, btnY, btnX + BTN_W, btnY + BTN_H, bg);

        String label = "Выкинуть всё";
        int textW = mc.font.width(label);
        int textX = btnX + (BTN_W - textW) / 2;
        int textY = btnY + (BTN_H - mc.font.lineHeight) / 2 + 1;
        ctx.text(mc.font, label, textX, textY, 0xFFFFFFFF, false);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(MouseButtonEvent click, CallbackInfoReturnable<Boolean> cir) {
        if (click.button() != 0) return;
        if (!hovered) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null) return;

        int syncId = mc.player.containerMenu.containerId;
        int slotCount = mc.player.containerMenu.slots.size();
        LockSlot lockSlot = Client.get().moduleManager().get(LockSlot.class);

        for (int i = 0; i < slotCount; i++) {
            if (mc.player.containerMenu.slots.get(i).hasItem()
                    && (lockSlot == null || !lockSlot.isDropProtected(
                    mc.player.containerMenu.slots.get(i).getItem(),
                    toInventorySlot(i)))) {
                mc.gameMode.handleContainerInput(syncId, i, 1, ContainerInput.THROW, mc.player);
            }
        }

        cir.setReturnValue(true);
        cir.cancel();
    }

    @Unique
    private static int toInventorySlot(int screenSlot) {
        if (screenSlot >= 36 && screenSlot <= 44) return screenSlot - 36;
        if (screenSlot >= 9 && screenSlot <= 35) return screenSlot;
        return -1;
    }
}
