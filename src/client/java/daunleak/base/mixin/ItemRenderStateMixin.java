package daunleak.base.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import daunleak.base.api.utils.render.item.ItemRenderStateAccessor;
import daunleak.base.module.impl.render.ItemReplacer;

@Mixin(ItemRenderState.class)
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

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(MatrixStack matrices, OrderedRenderCommandQueue commandQueue, int light, int overlay, int seed, CallbackInfo ci) {
        ItemRenderState self = (ItemRenderState) (Object) this;
        if (self.isEmpty() || this.itemReplacer$stack == null || this.itemReplacer$stack.isEmpty()) {
            return;
        }
        if (this.itemReplacer$transformType == ItemDisplayContext.GUI) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        VertexConsumerProvider bufferProvider = mc.getBufferBuilders().getEntityVertexConsumers();
        if (ItemReplacer.renderState(this.itemReplacer$stack, this.itemReplacer$transformType, this.itemReplacer$entity, matrices, bufferProvider, light, overlay)) {
            ci.cancel();
        }
    }
}
