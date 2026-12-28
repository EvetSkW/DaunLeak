package daunleak.base.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface HandledScreenAccessor {
    @Accessor("leftPos")
    int getScreenX();

    @Accessor("topPos")
    int getScreenY();

    @Accessor("hoveredSlot")
    net.minecraft.world.inventory.Slot getFocusedSlot();
}
