package daunleak.base.mixin;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Chams;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.FriendMarkers;
import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import daunleak.base.module.impl.render.CustomCar;
import daunleak.base.module.impl.render.models.PitbikeModel;
import daunleak.base.module.impl.render.SeeInvisibles;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> implements IMinecraft {

    @Shadow
    protected M model;

    @Inject(
            method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void daunleak$updateRenderState(T entity, S state, float tickDelta, CallbackInfo ci) {
        if (state instanceof PlayerEntityRenderState playerState && entity instanceof PlayerEntity player) {
            if ((Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player))
                    || (CustomCar.getInstance() != null && CustomCar.getInstance().isCarEnabled(player))) {
                Cosmetics.applySittingPose(playerState);
            }
        }
        SeeInvisibles seeInvisibles = SeeInvisibles.get();
        if (seeInvisibles != null && seeInvisibles.isEnabled() && state.invisible) {
            state.invisibleToPlayer = false;
        }
    }

    @Inject(
            method = "setupTransforms",
            at = @At("TAIL")
    )
    private void daunleak$applyCustomCarTransforms(S state, MatrixStack matrices, float bodyYaw, float baseScale, CallbackInfo ci) {
        PlayerEntity player = daunleak$resolvePlayer(state);
        CustomCar customCar = CustomCar.getInstance();
        if (player != null && customCar != null && customCar.isCarEnabled(player)) {
            if (customCar.isPitbike()) {
                float tickProgress = (mc != null && mc.getRenderTickCounter() != null) ? mc.getRenderTickCounter().getTickProgress(true) : 1.0F;
                float wheelieProgress = customCar.getWheelieProgress(player, tickProgress);

                if (wheelieProgress > 0.001F) {
                    float pitchDeg = customCar.stuntAngle.getValue() * wheelieProgress;
                    float pivotY = PitbikeModel.GROUND / 16.0F;
                    float pivotZ = PitbikeModel.REAR_AXLE_Z / 16.0F;

                    matrices.translate(0.0F, pivotY, pivotZ);
                    matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-pitchDeg));
                    matrices.translate(0.0F, -pivotY, -pivotZ);
                }
            }
        }
    }

    @ModifyConstant(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            constant = @Constant(intValue = 654311423)
    )
    private int daunleak$modifyInvisibleAlpha(int original) {
        SeeInvisibles seeInvisibles = SeeInvisibles.get();
        if (seeInvisibles != null && seeInvisibles.isEnabled()) {
            int alpha = Math.clamp(Math.round(seeInvisibles.alpha.getValue() * 255.0f), 0, 255);
            return (alpha << 24) | 0x00FFFFFF;
        }
        return original;
    }

    @Inject(
            method = "render",
            at = @At("HEAD"),
            cancellable = true
    )
    private void daunleak$scaleFriendHeadBeforeModelRender(S state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState, CallbackInfo ci) {
        PlayerEntity player = daunleak$resolvePlayer(state);

        if (player != null && Chams.get() != null && Chams.get().shouldHideBaseModel(player)) {
            ci.cancel();
            return;
        }

        FriendMarkers friendMarkers = FriendMarkers.getInstance();
        if (player != null
                && this.model instanceof BipedEntityModel<?> bipedModel
                && friendMarkers != null
                && friendMarkers.shouldScaleHead()
                && Client.get() != null
                && Client.get().friendManager() != null
                && Client.get().friendManager().isFriend(player.getName().getString())) {

            float scale = 1.09f;
            bipedModel.head.xScale *= scale;
            bipedModel.head.yScale *= scale;
            bipedModel.head.zScale *= scale;
        }

        if (player != null && this.model instanceof BipedEntityModel<?> bipedModel && Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player)) {
            bipedModel.rightLeg.pitch = -1.4137167F;
            bipedModel.rightLeg.yaw = 0.25F;
            bipedModel.rightLeg.roll = 0.0F;

            bipedModel.leftLeg.pitch = -1.4137167F;
            bipedModel.leftLeg.yaw = -0.25F;
            bipedModel.leftLeg.roll = 0.0F;

            matrices.push();
            matrices.translate(0.0f, -0.2f, 0.0f);
        }

        CustomCar customCar = CustomCar.getInstance();
        if (player != null && customCar != null && customCar.isCarEnabled(player)) {
            if (this.model instanceof BipedEntityModel<?> bipedModel) {
                if (customCar.isPitbike()) {
                    float tickProgress = (mc != null && mc.getRenderTickCounter() != null) ? mc.getRenderTickCounter().getTickProgress(true) : 1.0F;
                    float wheelieProgress = customCar.getWheelieProgress(player, tickProgress);

                    // Authentic Pitbike Riding Stance: legs bent on low stunt footpegs
                    bipedModel.rightLeg.pitch = -1.35F;
                    bipedModel.rightLeg.yaw = 0.28F;
                    bipedModel.rightLeg.roll = 0.05F;

                    bipedModel.leftLeg.pitch = -1.35F;
                    bipedModel.leftLeg.yaw = -0.28F;
                    bipedModel.leftLeg.roll = -0.05F;

                    // Hands forward gripping high stunt handlebars
                    bipedModel.rightArm.pitch = -0.85F;
                    bipedModel.rightArm.yaw = -0.18F;
                    bipedModel.rightArm.roll = 0.08F;

                    bipedModel.leftArm.pitch = -0.85F;
                    bipedModel.leftArm.yaw = 0.18F;
                    bipedModel.leftArm.roll = -0.08F;

                    // Rider sporty torso posture
                    bipedModel.body.pitch = 0.18F;
                    bipedModel.head.pitch = -0.15F;

                    // Dynamic Stunt Wheelie Rider Lean
                    if (wheelieProgress > 0.001F) {
                        bipedModel.body.pitch -= 0.65F * wheelieProgress;
                        bipedModel.head.pitch += 0.45F * wheelieProgress;
                        bipedModel.rightArm.pitch += 0.35F * wheelieProgress;
                        bipedModel.leftArm.pitch += 0.35F * wheelieProgress;
                    }
                } else if (customCar.isUaz()) {
                    // Driver stance in UAZ: sitting pose with both hands holding the steering wheel
                    bipedModel.rightLeg.pitch = -1.4137167F;
                    bipedModel.rightLeg.yaw = 0.15F;
                    bipedModel.rightLeg.roll = 0.0F;

                    bipedModel.leftLeg.pitch = -1.4137167F;
                    bipedModel.leftLeg.yaw = -0.15F;
                    bipedModel.leftLeg.roll = 0.0F;

                    // Hands on steering wheel
                    bipedModel.rightArm.pitch = -0.95F;
                    bipedModel.rightArm.yaw = -0.25F;
                    bipedModel.rightArm.roll = 0.0F;

                    bipedModel.leftArm.pitch = -0.95F;
                    bipedModel.leftArm.yaw = 0.25F;
                    bipedModel.leftArm.roll = 0.0F;

                    bipedModel.body.pitch = 0.0F;
                }
            }
        }
    }

    @Inject(
            method = "render",
            at = @At("RETURN")
    )
    private void daunleak$resetFriendHeadAfterRender(S state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState, CallbackInfo ci) {
        PlayerEntity player = daunleak$resolvePlayer(state);

        FriendMarkers friendMarkers = FriendMarkers.getInstance();
        if (player != null
                && this.model instanceof BipedEntityModel<?> bipedModel
                && friendMarkers != null
                && friendMarkers.shouldScaleHead()
                && Client.get() != null
                && Client.get().friendManager() != null
                && Client.get().friendManager().isFriend(player.getName().getString())) {

            float scale = 1.09f;
            float resetScale = 1.0f / scale;
            bipedModel.head.xScale *= resetScale;
            bipedModel.head.yScale *= resetScale;
            bipedModel.head.zScale *= resetScale;
        }

        if (player != null && this.model instanceof BipedEntityModel<?> && Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player)) {
            matrices.pop();
        }
    }

    @Unique
    private PlayerEntity daunleak$resolvePlayer(S state) {
        if (!(state instanceof PlayerEntityRenderState playerState)) {
            return null;
        }

        if (mc.player != null && playerState.id == mc.player.getId()) {
            return mc.player;
        }

        if (mc.world == null) return null;
        Entity entity = mc.world.getEntityById(playerState.id);
        return entity instanceof PlayerEntity player ? player : null;
    }
}