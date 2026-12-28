package daunleak.base.mixin;

import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemCooldowns.CooldownInstance.class)
public interface ItemCooldownEntryAccessor {
    @Accessor("startTime")
    int getStartTick();

    @Accessor("endTime")
    int getEndTick();
}
