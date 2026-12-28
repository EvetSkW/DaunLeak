package daunleak.base.mixin;

import daunleak.base.api.utils.render.item.ItemRenderStateAccessor;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
public class ItemModelManagerMixin {

    @Inject(method = "appendItemLayers", at = @At("HEAD"))
    private void onUpdateItemModel(ItemStackRenderState renderState, ItemStack stack, ItemDisplayContext displayContext, Level world, ItemOwner heldItemContext, int seed, CallbackInfo ci) {
        if (renderState instanceof ItemRenderStateAccessor accessor) {
            Entity entity = heldItemContext != null ? heldItemContext.asLivingEntity() : null;
            accessor.itemReplacer$set(stack, displayContext, entity);
        }
    }

    @Inject(method = "updateForTopItem", at = @At("HEAD"))
    private void onClearAndUpdate(ItemStackRenderState renderState, ItemStack stack, ItemDisplayContext displayContext, Level world, ItemOwner heldItemContext, int seed, CallbackInfo ci) {
        if (renderState instanceof ItemRenderStateAccessor accessor) {
            Entity entity = heldItemContext != null ? heldItemContext.asLivingEntity() : null;
            accessor.itemReplacer$set(stack, displayContext, entity);
        }
    }
}
