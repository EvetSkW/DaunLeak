package daunleak.base.mixin;

import daunleak.base.api.utils.render.item.ItemEntityRenderStateAccessor;
import daunleak.base.module.impl.render.ItemPhysics;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin extends EntityRenderer<ItemEntity, ItemEntityRenderState> {

    @Shadow
    @Final
    private Random random;

    protected ItemEntityRendererMixin(EntityRendererFactory.Context context) {
        super(context);
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("RETURN"))
    private void onUpdateRenderState(ItemEntity itemEntity, ItemEntityRenderState itemEntityRenderState, float f, CallbackInfo ci) {
        if (itemEntityRenderState instanceof ItemEntityRenderStateAccessor accessor) {
            Vec3d velocity = itemEntity.getVelocity();
            boolean onGround = itemEntity.isOnGround() || itemEntity.groundCollision;

            if (!onGround && itemEntity.getEntityWorld() != null) {
                // If the entity is resting on a block/surface even if onGround wasn't updated this frame
                if (velocity.y <= 0.05 && velocity.y >= -0.15) {
                    Box boxBelow = itemEntity.getBoundingBox().offset(0.0, -0.06, 0.0);
                    if (!itemEntity.getEntityWorld().isSpaceEmpty(itemEntity, boxBelow)) {
                        onGround = true;
                    }
                }
            }

            accessor.itemPhysics$setOnGround(onGround);
            accessor.itemPhysics$setStack(itemEntity.getStack());
            accessor.itemPhysics$setVelocity(velocity);
            accessor.itemPhysics$setSubmergedInWater(itemEntity.isSubmergedInWater());
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onRender(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        ItemPhysics itemPhysics = ItemPhysics.get();
        if (itemPhysics == null || !itemPhysics.isEnabled()) {
            return;
        }

        if (state.itemRenderState.isEmpty()) {
            return;
        }

        matrices.push();

        Box box = state.itemRenderState.getModelBoundingBox();
        boolean is3DBlock = (box.maxZ - box.minZ) > 0.1 || state.itemRenderState.isSideLit();

        boolean onGround = false;
        Vec3d velocity = Vec3d.ZERO;
        if (state instanceof ItemEntityRenderStateAccessor accessor) {
            onGround = accessor.itemPhysics$isOnGround();
            velocity = accessor.itemPhysics$getVelocity();
        }

        if (itemPhysics.size.getValue()) {
            matrices.scale(0.5F, 0.5F, 0.5F);
        }

        boolean isStationary = onGround || (velocity == null || (velocity.horizontalLengthSquared() < 0.001 && Math.abs(velocity.y) < 0.05));

        if (isStationary) {
            if (is3DBlock) {
                float groundY = (float) -box.minY + 0.02F;
                matrices.translate(0.0F, groundY, 0.0F);
                float yaw = (float) (Math.abs(state.seed % 360));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
            } else {
                float groundY = (float) Math.max(0.03F, -box.minZ + 0.01F);
                matrices.translate(0.0F, groundY, 0.0F);
                float yaw = (float) (Math.abs(state.seed % 360));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
            }
        } else {
            float f = (float) -box.minY + 0.0625F;
            matrices.translate(0.0F, f + 0.05F, 0.0F);

            double speed = velocity != null ? velocity.length() : 0.0;
            float speedMultiplier = (float) Math.min(3.0, 1.0 + speed * 4.0);

            float rot = (state.age * 12.0F * speedMultiplier) + state.uniqueOffset * 60.0F;
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rot * 0.8F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rot));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot * 0.5F));
        }

        ItemEntityRenderer.render(matrices, queue, state.light, state, this.random, box);
        matrices.pop();

        super.render(state, matrices, queue, cameraRenderState);
        ci.cancel();
    }
}
