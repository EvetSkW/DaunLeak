package daunleak.base.api.utils.render.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public interface ItemRenderStateAccessor {
    void itemReplacer$set(ItemStack stack, ItemDisplayContext transformType, Entity entity);
    ItemStack itemReplacer$getStack();
    ItemDisplayContext itemReplacer$getTransformType();
    Entity itemReplacer$getEntity();
}
