package daunleak.base.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.api.utils.render.item.ItemRenderStateAccessor;
import daunleak.base.module.impl.render.ItemReplacer;
import net.minecraft.client.Minecraft;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemStackRenderState.class)
public class ItemRenderStateMixin implements ItemRenderStateAccessor {

    @Unique
    private ItemStack itemReplacer$stack = ItemStack.EMPTY;
    @Unique
    private ItemDisplayContext itemReplacer$transformType;
    @Unique
    private Entity itemReplacer$entity;

    @Override
    public void itemReplacer$set(ItemStack stack, ItemDisplayContext transformType, Entity entity) {
        this.itemReplacer$stack = stack != null ? stack : ItemStack.EMPTY;
        this.itemReplacer$transformType = transformType;
        this.itemReplacer$entity = entity;
    }

    @Override
    public ItemStack itemReplacer$getStack() {
        return this.itemReplacer$stack;
    }

    @Override
    public ItemDisplayContext itemReplacer$getTransformType() {
        return this.itemReplacer$transformType;
    }

    @Override
    public Entity itemReplacer$getEntity() {
        return this.itemReplacer$entity;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void onClear(CallbackInfo ci) {
        this.itemReplacer$stack = ItemStack.EMPTY;
        this.itemReplacer$transformType = null;
        this.itemReplacer$entity = null;
    }

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void onRender(PoseStack matrices, SubmitNodeCollector commandQueue, int light, int overlay, int seed, CallbackInfo ci) {
        ItemStackRenderState self = (ItemStackRenderState) (Object) this;
        if (self.isEmpty() || this.itemReplacer$stack == null || this.itemReplacer$stack.isEmpty()) {
            return;
        }
        if (this.itemReplacer$transformType == ItemDisplayContext.GUI) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource bufferProvider = MultiBufferSource.from(commandQueue);
        boolean replaced = ItemReplacer.renderState(this.itemReplacer$stack, this.itemReplacer$transformType, this.itemReplacer$entity, matrices, bufferProvider, light, overlay);
        bufferProvider.endBatch();
        if (replaced) {
            ci.cancel();
        }
    }
}
