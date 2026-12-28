package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Chams;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.FriendMarkers;
import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void daunleak$updateRenderState(T entity, S state, float tickDelta, CallbackInfo ci) {
        if (state instanceof AvatarRenderState playerState && entity instanceof Player player) {
            if ((Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player))
                    || (CustomCar.getInstance() != null && CustomCar.getInstance().isCarEnabled(player))) {
                Cosmetics.applySittingPose(playerState);
            }
        }
        SeeInvisibles seeInvisibles = SeeInvisibles.get();
        if (seeInvisibles != null && seeInvisibles.isEnabled() && state.isInvisible) {
            state.isInvisibleToPlayer = false;
        }
    }

    @Inject(
            method = "setupRotations",
            at = @At("TAIL")
    )
    private void daunleak$applyCustomCarTransforms(S state, PoseStack matrices, float bodyYaw, float baseScale, CallbackInfo ci) {
        Player player = daunleak$resolvePlayer(state);
        CustomCar customCar = CustomCar.getInstance();
        if (player != null && customCar != null && customCar.isCarEnabled(player)) {
            if (customCar.isPitbike()) {
                float tickProgress = (mc != null && mc.getDeltaTracker() != null) ? mc.getDeltaTracker().getGameTimeDeltaPartialTick(true) : 1.0F;
                float wheelieProgress = customCar.getWheelieProgress(player, tickProgress);

                if (wheelieProgress > 0.001F) {
                    float pitchDeg = customCar.stuntAngle.getValue() * wheelieProgress;
                    float pivotY = PitbikeModel.GROUND / 16.0F;
                    float pivotZ = PitbikeModel.REAR_AXLE_Z / 16.0F;

                    matrices.translate(0.0F, pivotY, pivotZ);
                    matrices.rotate(com.mojang.math.Axis.XP.rotationDegrees(-pitchDeg));
                    matrices.translate(0.0F, -pivotY, -pivotZ);
                }
            }
        }
    }

    @ModifyConstant(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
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
            method = "submit",
            at = @At("HEAD"),
            cancellable = true
    )
    private void daunleak$scaleFriendHeadBeforeModelRender(S state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo ci) {
        Player player = daunleak$resolvePlayer(state);

        if (player != null && Chams.get() != null && Chams.get().shouldHideBaseModel(player)) {
            ci.cancel();
            return;
        }

        FriendMarkers friendMarkers = FriendMarkers.getInstance();
        if (player != null
                && this.model instanceof HumanoidModel<?> bipedModel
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

        if (player != null && this.model instanceof HumanoidModel<?> bipedModel && Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player)) {
            bipedModel.rightLeg.xRot = -1.4137167F;
            bipedModel.rightLeg.yRot = 0.25F;
            bipedModel.rightLeg.zRot = 0.0F;

            bipedModel.leftLeg.xRot = -1.4137167F;
            bipedModel.leftLeg.yRot = -0.25F;
            bipedModel.leftLeg.zRot = 0.0F;

            matrices.pushPose();
            matrices.translate(0.0f, -0.2f, 0.0f);
        }

        CustomCar customCar = CustomCar.getInstance();
        if (player != null && customCar != null && customCar.isCarEnabled(player)) {
            if (this.model instanceof HumanoidModel<?> bipedModel) {
                if (customCar.isPitbike()) {
                    float tickProgress = (mc != null && mc.getDeltaTracker() != null) ? mc.getDeltaTracker().getGameTimeDeltaPartialTick(true) : 1.0F;
                    float wheelieProgress = customCar.getWheelieProgress(player, tickProgress);

                    // Authentic Pitbike Riding Stance: legs bent on low stunt footpegs
                    bipedModel.rightLeg.xRot = -1.35F;
                    bipedModel.rightLeg.yRot = 0.28F;
                    bipedModel.rightLeg.zRot = 0.05F;

                    bipedModel.leftLeg.xRot = -1.35F;
                    bipedModel.leftLeg.yRot = -0.28F;
                    bipedModel.leftLeg.zRot = -0.05F;

                    // Hands forward gripping high stunt handlebars
                    bipedModel.rightArm.xRot = -0.85F;
                    bipedModel.rightArm.yRot = -0.18F;
                    bipedModel.rightArm.zRot = 0.08F;

                    bipedModel.leftArm.xRot = -0.85F;
                    bipedModel.leftArm.yRot = 0.18F;
                    bipedModel.leftArm.zRot = -0.08F;

                    // Rider sporty torso posture
                    bipedModel.body.xRot = 0.18F;
                    bipedModel.head.xRot = -0.15F;

                    // Dynamic Stunt Wheelie Rider Lean
                    if (wheelieProgress > 0.001F) {
                        bipedModel.body.xRot -= 0.65F * wheelieProgress;
                        bipedModel.head.xRot += 0.45F * wheelieProgress;
                        bipedModel.rightArm.xRot += 0.35F * wheelieProgress;
                        bipedModel.leftArm.xRot += 0.35F * wheelieProgress;
                    }
                } else if (customCar.isUaz()) {
                    // Driver stance in UAZ: sitting pose with both hands holding the steering wheel
                    bipedModel.rightLeg.xRot = -1.4137167F;
                    bipedModel.rightLeg.yRot = 0.15F;
                    bipedModel.rightLeg.zRot = 0.0F;

                    bipedModel.leftLeg.xRot = -1.4137167F;
                    bipedModel.leftLeg.yRot = -0.15F;
                    bipedModel.leftLeg.zRot = 0.0F;

                    // Hands on steering wheel
                    bipedModel.rightArm.xRot = -0.95F;
                    bipedModel.rightArm.yRot = -0.25F;
                    bipedModel.rightArm.zRot = 0.0F;

                    bipedModel.leftArm.xRot = -0.95F;
                    bipedModel.leftArm.yRot = 0.25F;
                    bipedModel.leftArm.zRot = 0.0F;

                    bipedModel.body.xRot = 0.0F;
                }
            }
        }
    }

    @Inject(
            method = "submit",
            at = @At("RETURN")
    )
    private void daunleak$resetFriendHeadAfterRender(S state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo ci) {
        Player player = daunleak$resolvePlayer(state);

        FriendMarkers friendMarkers = FriendMarkers.getInstance();
        if (player != null
                && this.model instanceof HumanoidModel<?> bipedModel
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

        if (player != null && this.model instanceof HumanoidModel<?> && Cosmetics.getInstance() != null && Cosmetics.getInstance().isWheelchairEnabled(player)) {
            matrices.popPose();
        }
    }

    @Unique
    private Player daunleak$resolvePlayer(S state) {
        if (!(state instanceof AvatarRenderState playerState)) {
            return null;
        }

        if (mc.player != null && playerState.id == mc.player.getId()) {
            return mc.player;
        }

        if (mc.level == null) return null;
        Entity entity = mc.level.getEntity(playerState.id);
        return entity instanceof Player player ? player : null;
    }
}