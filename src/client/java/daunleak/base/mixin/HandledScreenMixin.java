package daunleak.base.mixin;

import daunleak.base.Client;
import daunleak.base.inventorypreset.InventoryPreset;
import daunleak.base.inventorypreset.InventoryPresetManager;
import daunleak.base.module.impl.player.AuctionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.jetbrains.annotations.Nullable;

@Mixin(AbstractContainerScreen.class)
public abstract class HandledScreenMixin {

    @Shadow
    @Final
    protected AbstractContainerMenu menu;

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    protected int imageWidth;

    @Shadow
    @Nullable
    protected Slot hoveredSlot;

    @Shadow
    public abstract AbstractContainerMenu getMenu();

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void onDrawMouseoverTooltip(GuiGraphicsExtractor context, int x, int y, CallbackInfo ci) {

    }

    @Unique @Mutable private Slot ahSlot1 = null;
    @Unique @Mutable private Slot ahSlot2 = null;
    @Unique @Mutable private Slot ahSlot3 = null;

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        AuctionHelper mod = AuctionHelper.get();
        if (mod == null || !mod.isEnabled()) {
            ahSlot1 = ahSlot2 = ahSlot3 = null;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() == null) return;

        String title = mc.gui.screen().getTitle().getString();
        if (!isAuctionScreen(title)) {
            ahSlot1 = ahSlot2 = ahSlot3 = null;
            return;
        }

        ahSlot1 = ahSlot2 = ahSlot3 = null;
        long p1 = Long.MAX_VALUE, p2 = Long.MAX_VALUE, p3 = Long.MAX_VALUE;

        for (Slot slot : getMenu().slots) {
            if (!slot.hasItem()) continue;
            int total = AuctionHelper.getPrice(slot);
            if (total <= 0) continue;

            long perOne = (long) total / Math.max(slot.getItem().getCount(), 1);

            if (perOne < p1) {
                p3 = p2; ahSlot3 = ahSlot2;
                p2 = p1; ahSlot2 = ahSlot1;
                p1 = perOne; ahSlot1 = slot;
            } else if (perOne < p2) {
                p3 = p2; ahSlot3 = ahSlot2;
                p2 = perOne; ahSlot2 = slot;
            } else if (perOne < p3) {
                p3 = perOne; ahSlot3 = slot;
            }
        }
    }

    @Inject(
            method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V",
            at = @At("HEAD")
    )
    private void onDrawSlot(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        AuctionHelper mod = AuctionHelper.get();
        if (mod == null || !mod.isEnabled()) return;

        if (slot == ahSlot1) mod.renderSlot(context, slot, 1);
        else if (slot == ahSlot2) mod.renderSlot(context, slot, 2);
        else if (slot == ahSlot3) mod.renderSlot(context, slot, 3);
    }

    @Inject(
            method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V",
            at = @At("TAIL")
    )
    private void onDrawPresetSlot(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen) || Client.get() == null
                || Client.get().inventoryPresetManager() == null) return;

        InventoryPresetManager manager = Client.get().inventoryPresetManager();
        InventoryPreset preset = manager.activePreset().orElse(null);
        if (preset == null) return;

        int logical = InventoryPresetManager.screenToLogicalSlot(slot.index);
        if (logical < 0) return;

        InventoryPreset.Entry expected = preset.slot(logical);
        if (expected.isEmpty()) return;

        InventoryPresetManager.SlotState state = manager.stateFor(logical);
        int color = switch (state) {
            case CORRECT -> 0xFF42C96B;
            case WRONG_SLOT -> 0xFFE4B94F;
            case MISSING -> 0xFFE05C61;
            default -> 0;
        };

        if (state != InventoryPresetManager.SlotState.CORRECT) {
            if (!slot.hasItem()) {
                ItemStack ghost = expected.toStack();
                if (!ghost.isEmpty()) {
                    context.item(ghost, slot.x, slot.y);
                    context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x650A0A0A);
                    context.itemDecorations(Minecraft.getInstance().font, ghost, slot.x, slot.y);
                }
            }
        }

        if (color != 0) {
            context.fill(slot.x, slot.y, slot.x + 16, slot.y + 1, color);
            context.fill(slot.x, slot.y + 15, slot.x + 16, slot.y + 16, color);
            context.fill(slot.x, slot.y, slot.x + 1, slot.y + 16, color);
            context.fill(slot.x + 15, slot.y, slot.x + 16, slot.y + 16, color);
        }
    }

    @Unique
    private boolean isAuctionScreen(String title) {
        return title.contains("Аукцион") || title.contains("Auction")  || title.contains("Маркет") || title.contains("ꈁꀀꈂꌲꈂꀁ") || title.contains("Аукционы") || title.contains("Поиск:") || title.contains("Аукцион") || title.contains("Аукционы ") || title.equals("☃️ Аукцион") || title.startsWith("☃️ П:") || title.startsWith("☃️ Поиск:") || title.startsWith("0A2z") || title.contains("Поиск: ");
    }
}
