package daunleak.base.api.utils.render.item;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;

public interface ItemRenderStateAccessor {
    void itemReplacer$set(ItemStack stack, ItemDisplayContext transformType, Entity entity);
    ItemStack itemReplacer$getStack();
    ItemDisplayContext itemReplacer$getTransformType();
    Entity itemReplacer$getEntity();
}
