package daunleak.base.mixin;

import org.jetbrains.annotations.Nullable;
import daunleak.base.utils.math.InputCodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import daunleak.base.Client;
import daunleak.base.inventorypreset.InventoryPresetManager;
import daunleak.base.module.impl.player.LockSlot;
import daunleak.base.module.impl.utils.ItemScroller;
import daunleak.base.screen.InventoryPresetScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

@Mixin(AbstractContainerScreen.class)
public abstract class MixinHandledScreen<T extends AbstractContainerMenu> extends Screen {

    @Shadow
    @Final
    protected T menu;
    @Shadow @Nullable
    protected Slot hoveredSlot;

    @Shadow protected abstract void slotClicked(Slot slot, int slotId, int button, ContainerInput actionType);

    @Unique private Slot lastScrolledSlot = null;

    @Unique private static final int PRESET_BUTTON_SIZE = 18;
    @Unique private Button presetButton;

    protected MixinHandledScreen(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void initPresetButton(CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen) || minecraft == null) return;

        HandledScreenAccessor accessor = (HandledScreenAccessor) this;
        presetButton = Button.builder(Component.empty(), button ->
                        minecraft.gui.setScreen(new InventoryPresetScreen((Screen) (Object) this)))
                .bounds(accessor.getScreenX() + 151, accessor.getScreenY() - 20,
                        PRESET_BUTTON_SIZE, PRESET_BUTTON_SIZE)
                .build();
        addRenderableWidget(presetButton);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void clickPresetUi(MouseButtonEvent click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this instanceof InventoryScreen) && minecraft != null && click.button() == 0 && Client.get() != null) {
            InventoryPresetManager manager = Client.get().inventoryPresetManager();
            if (manager != null && !manager.activePreset().isEmpty()) {
                HandledScreenAccessor accessor = (HandledScreenAccessor) this;
                int guiX = accessor.getScreenX();
                int guiY = accessor.getScreenY();
                double mouseX = click.x();
                double mouseY = click.y();

                Map<String, InventoryPresetManager.MissingItem> missing = manager.missingItems();
                List<InventoryPresetManager.MissingItem> missingItems = new ArrayList<>(missing.values());
                int visibleRows = Math.min(8, Math.max(1, missingItems.size()));
                int missingScroll = manager.missingScroll(missingItems.size(), visibleRows);
                int panelX = guiX + 182;
                int panelY = guiY + 8;
                int panelW = 118;
                int rowH = 21;
                int rowY = panelY + 25;

                for (int index = missingScroll; index < Math.min(missingItems.size(), missingScroll + visibleRows); index++) {
                    InventoryPresetManager.MissingItem item = missingItems.get(index);
                    if (inside(mouseX, mouseY, panelX + 4, rowY, panelW - 8, rowH - 2)) {
                        manager.searchAuction(item);
                        cir.setReturnValue(true);
                        return;
                    }
                    rowY += rowH;
                }

                if (missing.isEmpty()) rowY += rowH;

                int panelH = 31 + visibleRows * rowH + 27;
                int arrangeY = panelY + panelH - 23;
                if (inside(mouseX, mouseY, panelX + 5, arrangeY, panelW - 10, 18)) {
                    if (manager.isArranging()) manager.cancelArrange(true);
                    else manager.startArrange();
                    cir.setReturnValue(true);
                    return;
                }
            }
        }

        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller != null && itemScroller.isEnabled()) {
            if (click.button() == 0 && hasShiftDown()) {
                if (hasControlDown()) {
                    if (hoveredSlot != null && hoveredSlot.hasItem()) {
                        Item itemToMove = hoveredSlot.getItem().getItem();
                        boolean isPlayerSection = hoveredSlot.container instanceof Inventory;
                        for (Slot slot : this.menu.slots) {
                            boolean slotIsPlayer = slot.container instanceof Inventory;
                            if (slotIsPlayer == isPlayerSection && slot.hasItem() && slot.getItem().getItem() == itemToMove) {
                                this.slotClicked(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
                            }
                        }
                        cir.setReturnValue(true);
                        return;
                    }
                } else if (hoveredSlot != null && hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
                    if (itemScroller.canQuickMove()) {
                        this.slotClicked(hoveredSlot, hoveredSlot.index, 0, ContainerInput.QUICK_MOVE);
                        lastScrolledSlot = hoveredSlot;
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void scrollPresetMissing(double mouseX, double mouseY, double horizontal, double vertical,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this instanceof InventoryScreen) && Client.get() != null) {
            InventoryPresetManager manager = Client.get().inventoryPresetManager();
            if (manager != null && !manager.activePreset().isEmpty()) {
                int size = manager.missingItems().size();
                if (size > 8) {
                    HandledScreenAccessor accessor = (HandledScreenAccessor) this;
                    int panelX = accessor.getScreenX() + 182;
                    int panelY = accessor.getScreenY() + 8;
                    int panelH = 31 + 8 * 21 + 27;
                    if (inside(mouseX, mouseY, panelX, panelY, 118, panelH)) {
                        manager.scrollMissing(vertical < 0 ? 1 : -1, size, 8);
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        }

        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller != null && itemScroller.isEnabled()) {
            if (hoveredSlot != null && hoveredSlot.hasItem()) {
                if (vertical > 0) {

                    this.slotClicked(hoveredSlot, hoveredSlot.index, 0, ContainerInput.QUICK_MOVE);
                    cir.setReturnValue(true);
                } else if (vertical < 0) {

                    Item targetItem = hoveredSlot.getItem().getItem();
                    boolean isPlayerSection = hoveredSlot.container instanceof Inventory;
                    for (Slot slot : this.menu.slots) {
                        boolean slotIsPlayer = slot.container instanceof Inventory;
                        if (slotIsPlayer != isPlayerSection && slot.hasItem() && slot.getItem().getItem() == targetItem) {
                            this.slotClicked(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
                            cir.setReturnValue(true);
                            return;
                        }
                    }
                }
            }
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void onMouseDragged(MouseButtonEvent click, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller != null && itemScroller.isEnabled() && click.button() == 0 && hasShiftDown()) {
            if (hoveredSlot != null && hoveredSlot.hasItem() && hoveredSlot != lastScrolledSlot) {
                if (this.menu.getCarried().isEmpty()) {
                    if (itemScroller.canQuickMove()) {
                        this.slotClicked(hoveredSlot, hoveredSlot.index, 0, ContainerInput.QUICK_MOVE);
                        lastScrolledSlot = hoveredSlot;
                        cir.setReturnValue(true);
                    }
                }
            }
        }
    }

    @Unique
    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void onRender(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ItemScroller itemScroller = ItemScroller.getInstance();
        if (minecraft == null || itemScroller == null || !itemScroller.isEnabled()) {
            lastScrolledSlot = null;
            return;
        }

        long windowHandle = this.minecraft.getWindow().handle();
        boolean isLeftDown = InputCodes.getMouseButtonState(windowHandle, InputCodes.MOUSE_BUTTON_LEFT) == InputCodes.PRESS;
        boolean isShiftDown = hasShiftDown();

        if (!isLeftDown || !isShiftDown) {
            lastScrolledSlot = null;
            return;
        }

        if (hoveredSlot != null && hoveredSlot.hasItem() && hoveredSlot != lastScrolledSlot) {
            if (this.menu.getCarried().isEmpty()) {
                if (itemScroller.canQuickMove()) {
                    this.slotClicked(hoveredSlot, hoveredSlot.index, 0, ContainerInput.QUICK_MOVE);
                    lastScrolledSlot = hoveredSlot;
                }
            }
        }
    }

    @Unique
    private boolean hasShiftDown() {
        if (this.minecraft == null || this.minecraft.getWindow() == null) return false;
        long handle = this.minecraft.getWindow().handle();
        return InputCodes.getKeyState(handle, InputCodes.KEY_LEFT_SHIFT) == InputCodes.PRESS
                || InputCodes.getKeyState(handle, InputCodes.KEY_RIGHT_SHIFT) == InputCodes.PRESS;
    }

    @Unique
    private boolean hasControlDown() {
        if (this.minecraft == null || this.minecraft.getWindow() == null) return false;
        long handle = this.minecraft.getWindow().handle();
        return InputCodes.getKeyState(handle, InputCodes.KEY_LEFT_CONTROL) == InputCodes.PRESS
                || InputCodes.getKeyState(handle, InputCodes.KEY_RIGHT_CONTROL) == InputCodes.PRESS;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void onKeyPressed(KeyEvent input, CallbackInfoReturnable<Boolean> cir) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }

        LockSlot lockSlot = Client.get().moduleManager().get(LockSlot.class);
        if (minecraft.options.keyDrop.matches(input) && hoveredSlot != null && hoveredSlot.hasItem()
                && lockSlot != null && lockSlot.isDropProtected(hoveredSlot.getItem(), toInventorySlot(hoveredSlot.index))) {
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller == null || !itemScroller.isEnabled()) {
            return;
        }

        if (minecraft.options.keyDrop.matches(input) && hasControlDown() && hasShiftDown()) {
            if (hoveredSlot != null && hoveredSlot.hasItem()) {
                ItemStack hoveredStack = hoveredSlot.getItem();
                Item itemToDrop = hoveredStack.getItem();
                for (Slot slot : this.menu.slots) {
                    int inventorySlot = toInventorySlot(slot.index);
                    if (slot.hasItem() && slot.getItem().getItem() == itemToDrop
                            && (lockSlot == null || !lockSlot.isDropProtected(slot.getItem(), inventorySlot))) {
                        this.slotClicked(slot, slot.index, 1, ContainerInput.THROW);
                    }
                }

                cir.setReturnValue(true);
                cir.cancel();
            }
        }
    }

    @Unique
    private int toInventorySlot(int screenSlot) {
        if ((Object) this instanceof InventoryScreen) {
            return InventoryPresetManager.screenToLogicalSlot(screenSlot);
        }
        if ((Object) this instanceof ContainerScreen screen) {
            int containerSlots = screen.getMenu().getRowCount() * 9;
            int relative = screenSlot - containerSlots;
            if (relative >= 0 && relative < 27) return 9 + relative;
            if (relative >= 27 && relative < 36) return relative - 27;
        }
        return -1;
    }
}