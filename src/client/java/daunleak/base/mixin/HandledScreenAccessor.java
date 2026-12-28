package daunleak.base.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int getScreenX();

    @Accessor("y")
    int getScreenY();

    @Accessor("focusedSlot")
    net.minecraft.screen.slot.Slot getFocusedSlot();
}
