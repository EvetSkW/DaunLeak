package daunleak.base.mixin;

import daunleak.base.api.utils.render.item.ItemRenderStateAccessor;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelManager.class)
public class ItemModelManagerMixin {

    @Inject(method = "update", at = @At("HEAD"))
    private void onUpdateItemModel(ItemRenderState renderState, ItemStack stack, ItemDisplayContext displayContext, World world, HeldItemContext heldItemContext, int seed, CallbackInfo ci) {
        if (renderState instanceof ItemRenderStateAccessor accessor) {
            Entity entity = heldItemContext != null ? heldItemContext.getEntity() : null;
            accessor.itemReplacer$set(stack, displayContext, entity);
        }
    }

    @Inject(method = "clearAndUpdate", at = @At("HEAD"))
    private void onClearAndUpdate(ItemRenderState renderState, ItemStack stack, ItemDisplayContext displayContext, World world, HeldItemContext heldItemContext, int seed, CallbackInfo ci) {
        if (renderState instanceof ItemRenderStateAccessor accessor) {
            Entity entity = heldItemContext != null ? heldItemContext.getEntity() : null;
            accessor.itemReplacer$set(stack, displayContext, entity);
        }
    }
}
