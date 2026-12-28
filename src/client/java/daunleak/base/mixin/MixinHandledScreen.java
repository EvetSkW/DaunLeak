package daunleak.base.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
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

@Mixin(HandledScreen.class)
public abstract class MixinHandledScreen<T extends ScreenHandler> extends Screen {

    @Shadow
    @Final
    protected T handler;
    @Shadow @Nullable
    protected Slot focusedSlot;

    @Shadow protected abstract void onMouseClick(Slot slot, int slotId, int button, SlotActionType actionType);

    @Unique private Slot lastScrolledSlot = null;

    @Unique private static final int PRESET_BUTTON_SIZE = 18;
    @Unique private ButtonWidget presetButton;

    protected MixinHandledScreen(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void initPresetButton(CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen) || client == null) return;

        HandledScreenAccessor accessor = (HandledScreenAccessor) this;
        presetButton = ButtonWidget.builder(Text.empty(), button ->
                        client.setScreen(new InventoryPresetScreen((Screen) (Object) this)))
                .dimensions(accessor.getScreenX() + 151, accessor.getScreenY() - 20,
                        PRESET_BUTTON_SIZE, PRESET_BUTTON_SIZE)
                .build();
        addDrawableChild(presetButton);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void clickPresetUi(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this instanceof InventoryScreen) && client != null && click.button() == 0 && Client.get() != null) {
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
                    if (focusedSlot != null && focusedSlot.hasStack()) {
                        Item itemToMove = focusedSlot.getStack().getItem();
                        boolean isPlayerSection = focusedSlot.inventory instanceof PlayerInventory;
                        for (Slot slot : this.handler.slots) {
                            boolean slotIsPlayer = slot.inventory instanceof PlayerInventory;
                            if (slotIsPlayer == isPlayerSection && slot.hasStack() && slot.getStack().getItem() == itemToMove) {
                                this.onMouseClick(slot, slot.id, 0, SlotActionType.QUICK_MOVE);
                            }
                        }
                        cir.setReturnValue(true);
                        return;
                    }
                } else if (focusedSlot != null && focusedSlot.hasStack() && this.handler.getCursorStack().isEmpty()) {
                    if (itemScroller.canQuickMove()) {
                        this.onMouseClick(focusedSlot, focusedSlot.id, 0, SlotActionType.QUICK_MOVE);
                        lastScrolledSlot = focusedSlot;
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
            if (focusedSlot != null && focusedSlot.hasStack()) {
                if (vertical > 0) {

                    this.onMouseClick(focusedSlot, focusedSlot.id, 0, SlotActionType.QUICK_MOVE);
                    cir.setReturnValue(true);
                } else if (vertical < 0) {

                    Item targetItem = focusedSlot.getStack().getItem();
                    boolean isPlayerSection = focusedSlot.inventory instanceof PlayerInventory;
                    for (Slot slot : this.handler.slots) {
                        boolean slotIsPlayer = slot.inventory instanceof PlayerInventory;
                        if (slotIsPlayer != isPlayerSection && slot.hasStack() && slot.getStack().getItem() == targetItem) {
                            this.onMouseClick(slot, slot.id, 0, SlotActionType.QUICK_MOVE);
                            cir.setReturnValue(true);
                            return;
                        }
                    }
                }
            }
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void onMouseDragged(Click click, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller != null && itemScroller.isEnabled() && click.button() == 0 && hasShiftDown()) {
            if (focusedSlot != null && focusedSlot.hasStack() && focusedSlot != lastScrolledSlot) {
                if (this.handler.getCursorStack().isEmpty()) {
                    if (itemScroller.canQuickMove()) {
                        this.onMouseClick(focusedSlot, focusedSlot.id, 0, SlotActionType.QUICK_MOVE);
                        lastScrolledSlot = focusedSlot;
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

    @Inject(method = "render", at = @At("TAIL"))
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ItemScroller itemScroller = ItemScroller.getInstance();
        if (client == null || itemScroller == null || !itemScroller.isEnabled()) {
            lastScrolledSlot = null;
            return;
        }

        long windowHandle = this.client.getWindow().getHandle();
        boolean isLeftDown = GLFW.glfwGetMouseButton(windowHandle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean isShiftDown = hasShiftDown();

        if (!isLeftDown || !isShiftDown) {
            lastScrolledSlot = null;
            return;
        }

        if (focusedSlot != null && focusedSlot.hasStack() && focusedSlot != lastScrolledSlot) {
            if (this.handler.getCursorStack().isEmpty()) {
                if (itemScroller.canQuickMove()) {
                    this.onMouseClick(focusedSlot, focusedSlot.id, 0, SlotActionType.QUICK_MOVE);
                    lastScrolledSlot = focusedSlot;
                }
            }
        }
    }

    @Unique
    private boolean hasShiftDown() {
        if (this.client == null || this.client.getWindow() == null) return false;
        long handle = this.client.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    @Unique
    private boolean hasControlDown() {
        if (this.client == null || this.client.getWindow() == null) return false;
        long handle = this.client.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void onKeyPressed(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        if (client == null || client.player == null) {
            return;
        }

        LockSlot lockSlot = Client.get().moduleManager().get(LockSlot.class);
        if (client.options.dropKey.matchesKey(input) && focusedSlot != null && focusedSlot.hasStack()
                && lockSlot != null && lockSlot.isDropProtected(focusedSlot.getStack(), toInventorySlot(focusedSlot.id))) {
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        ItemScroller itemScroller = ItemScroller.getInstance();
        if (itemScroller == null || !itemScroller.isEnabled()) {
            return;
        }

        if (client.options.dropKey.matchesKey(input) && hasControlDown() && hasShiftDown()) {
            if (focusedSlot != null && focusedSlot.hasStack()) {
                ItemStack hoveredStack = focusedSlot.getStack();
                Item itemToDrop = hoveredStack.getItem();
                for (Slot slot : this.handler.slots) {
                    int inventorySlot = toInventorySlot(slot.id);
                    if (slot.hasStack() && slot.getStack().getItem() == itemToDrop
                            && (lockSlot == null || !lockSlot.isDropProtected(slot.getStack(), inventorySlot))) {
                        this.onMouseClick(slot, slot.id, 1, SlotActionType.THROW);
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
        if ((Object) this instanceof GenericContainerScreen screen) {
            int containerSlots = screen.getScreenHandler().getRows() * 9;
            int relative = screenSlot - containerSlots;
            if (relative >= 0 && relative < 27) return 9 + relative;
            if (relative >= 27 && relative < 36) return relative - 27;
        }
        return -1;
    }
}