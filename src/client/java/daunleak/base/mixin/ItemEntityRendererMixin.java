package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.api.utils.render.item.ItemEntityRenderStateAccessor;
import daunleak.base.module.impl.render.ItemPhysics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
    private RandomSource random;

    protected ItemEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("RETURN"))
    private void onUpdateRenderState(ItemEntity itemEntity, ItemEntityRenderState itemEntityRenderState, float f, CallbackInfo ci) {
        if (itemEntityRenderState instanceof ItemEntityRenderStateAccessor accessor) {
            Vec3 velocity = itemEntity.getDeltaMovement();
            boolean onGround = itemEntity.onGround() || itemEntity.verticalCollisionBelow;

            if (!onGround && itemEntity.level() != null) {
                // If the entity is resting on a block/surface even if onGround wasn't updated this frame
                if (velocity.y <= 0.05 && velocity.y >= -0.15) {
                    AABB boxBelow = itemEntity.getBoundingBox().move(0.0, -0.06, 0.0);
                    if (!itemEntity.level().noCollision(itemEntity, boxBelow)) {
                        onGround = true;
                    }
                }
            }

            accessor.itemPhysics$setOnGround(onGround);
            accessor.itemPhysics$setStack(itemEntity.getItem());
            accessor.itemPhysics$setVelocity(velocity);
            accessor.itemPhysics$setSubmergedInWater(itemEntity.isUnderWater());
        }
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onRender(ItemEntityRenderState state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        ItemPhysics itemPhysics = ItemPhysics.get();
        if (itemPhysics == null || !itemPhysics.isEnabled()) {
            return;
        }

        if (state.item.isEmpty()) {
            return;
        }

        matrices.pushPose();

        AABB box = state.item.getModelBoundingBox();
        boolean is3DBlock = (box.maxZ - box.minZ) > 0.1 || state.item.usesBlockLight();

        boolean onGround = false;
        Vec3 velocity = Vec3.ZERO;
        if (state instanceof ItemEntityRenderStateAccessor accessor) {
            onGround = accessor.itemPhysics$isOnGround();
            velocity = accessor.itemPhysics$getVelocity();
        }

        if (itemPhysics.size.getValue()) {
            matrices.scale(0.5F, 0.5F, 0.5F);
        }

        boolean isStationary = onGround || (velocity == null || (velocity.horizontalDistanceSqr() < 0.001 && Math.abs(velocity.y) < 0.05));

        if (isStationary) {
            if (is3DBlock) {
                float groundY = (float) -box.minY + 0.02F;
                matrices.translate(0.0F, groundY, 0.0F);
                float yaw = (float) (Math.abs(state.seed % 360));
                matrices.rotate(Axis.YP.rotationDegrees(yaw));
            } else {
                float groundY = (float) Math.max(0.03F, -box.minZ + 0.01F);
                matrices.translate(0.0F, groundY, 0.0F);
                float yaw = (float) (Math.abs(state.seed % 360));
                matrices.rotate(Axis.YP.rotationDegrees(yaw));
                matrices.rotate(Axis.XP.rotationDegrees(90.0F));
            }
        } else {
            float f = (float) -box.minY + 0.0625F;
            matrices.translate(0.0F, f + 0.05F, 0.0F);

            double speed = velocity != null ? velocity.length() : 0.0;
            float speedMultiplier = (float) Math.min(3.0, 1.0 + speed * 4.0);

            float rot = (state.ageInTicks * 12.0F * speedMultiplier) + state.bobOffset * 60.0F;
            matrices.rotate(Axis.YP.rotationDegrees(rot * 0.8F));
            matrices.rotate(Axis.XP.rotationDegrees(rot));
            matrices.rotate(Axis.ZP.rotationDegrees(rot * 0.5F));
        }

        ItemEntityRenderer.submitMultipleFromCount(matrices, queue, state.lightCoords, state, this.random, box);
        matrices.popPose();

        super.submit(state, matrices, queue, cameraRenderState);
        ci.cancel();
    }
}
