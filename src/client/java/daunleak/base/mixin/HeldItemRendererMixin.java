package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.manager.event_impl.GlassHandsRenderEvent;
import daunleak.base.manager.event_impl.HandAnimationEvent;
import daunleak.base.manager.event_impl.RenderItemEvent;
import daunleak.base.module.impl.render.GlassHands;
import daunleak.base.module.impl.render.SwingAnimation;
import daunleak.base.module.impl.render.Hands;
import daunleak.base.screen.HandsEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import daunleak.base.module.impl.render.NoRender;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HeldItemRendererMixin {

    @WrapWithCondition(
        method = "renderOneHandedMap",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 1)
    )
    private boolean cancelMapRotationX(PoseStack matrices, Axis axis, float angle) {
        return false;
    }

    @WrapWithCondition(
        method = "renderOneHandedMap",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 2)
    )
    private boolean cancelMapRotationY(PoseStack matrices, Axis axis, float angle) {
        return false;
    }

    @WrapOperation(
        method = "submitHandsWithItems",
        at = @At(value = "INVOKE",
                target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V",
                ordinal = 0)
    )
    private void replacePitchRotation(PoseStack matrices, Axis axis, float angle, Operation<Void> original,
            @Local(argsOnly = true) FirstPersonHandsAndItemsRenderState state) {
        if (!NoRender.getInstance().removeCamreZalupa.getValue()) {
            float cameraPitch = Minecraft.getInstance().gameRenderer.mainCamera().xRot();
            matrices.rotateDegrees(Axis.XP, (cameraPitch - state.xBob) * 0.1F);
        }
    }

    @WrapOperation(
        method = "submitHandsWithItems",
        at = @At(value = "INVOKE",
                target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V",
                ordinal = 1)
    )
    private void replaceYawRotation(PoseStack matrices, Axis axis, float angle, Operation<Void> original,
            @Local(argsOnly = true) FirstPersonHandsAndItemsRenderState state) {
        if (!NoRender.getInstance().removeCamreZalupa.getValue()) {
            float cameraYaw = Minecraft.getInstance().gameRenderer.mainCamera().yRot();
            matrices.rotateDegrees(Axis.YP, (cameraYaw - state.yBob) * 0.1F);
        }
    }

    @ModifyExpressionValue(
            method = "submitHandsWithItems",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState$HandRenderSelection;renderMainHand:Z")
    )
    private boolean white$showEditorMainHand(boolean original) {
        return HandsEditor.getInstance().isActive() || original;
    }

    @ModifyExpressionValue(
            method = "submitHandsWithItems",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState$HandRenderSelection;renderOffHand:Z")
    )
    private boolean white$showEditorOffHand(boolean original) {
        return HandsEditor.getInstance().isActive() || original;
    }

    @ModifyArg(
            method = "submitHandsWithItems",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitArmWithItem(Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
                    ordinal = 0),
            index = 6
    )
    private ItemStack white$useEditorMainHandItem(ItemStack original) {
        if (!HandsEditor.getInstance().isActive()) return original;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return original;
        return HandsEditor.getInstance().previewStackFor(player.getMainArm());
    }

    @ModifyArg(
            method = "submitHandsWithItems",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitArmWithItem(Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
                    ordinal = 1),
            index = 6
    )
    private ItemStack white$useEditorOffHandItem(ItemStack original) {
        if (!HandsEditor.getInstance().isActive()) return original;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return original;
        return HandsEditor.getInstance().previewStackFor(player.getMainArm().getOpposite());
    }

    @Inject(
            method = "submitHandsWithItems",
            at = @At("HEAD")
    )
    private void onRenderItemPre(float tickProgress, PoseStack matrices, SubmitNodeCollector queue,
            PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && mc.options.getCameraType() != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        HandsEditor editor = HandsEditor.getInstance();
        if (editor.isActive()) {
            editor.captureBeforeHands();
            return;
        }

        GlassHands glassHands = GlassHands.getInstance();
        if (glassHands != null && glassHands.isEnabled()) {
            new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.PRE, matrices, tickProgress).hook();
        }
    }

    @Inject(
            method = "submitHandsWithItems",
            at = @At("TAIL")
    )
    private void onRenderItemPost(float tickProgress, PoseStack matrices, SubmitNodeCollector queue,
            PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        if (HandsEditor.getInstance().isActive()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && mc.options.getCameraType() != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        GlassHands glassHands = GlassHands.getInstance();
        if (glassHands != null && glassHands.isEnabled()) {
            new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.POST, matrices, tickProgress).hook();
        }
    }

    @Inject(
            method = "submitArmWithItem",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, ordinal = 0)
    )
    private void onRenderFirstPersonItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
            float tickProgress, float pitch, InteractionHand hand, float swingProgress, ItemStack item,
            float equipProgress, PoseStack matrices, SubmitNodeCollector queue, int light, CallbackInfo ci) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        RenderItemEvent event = new RenderItemEvent(matrices, hand, arm);
        event.hook();

        Hands hands = Hands.get();
        if (hands != null && hands.shouldApplyTransforms()) {
            if (!item.isEmpty()) {
                hands.applyHandTranslation(matrices, arm);
                hands.applyHandScale(matrices, arm);
            }
        } else {
            SwingAnimation swing = SwingAnimation.get();
            if (swing != null && swing.isEnabled()) {
                swing.applyHandTranslation(matrices, arm);
                swing.applyHandScale(matrices, arm);
            }
        }
    }

    @WrapWithCondition(
            method = "submitArmWithItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V", ordinal = 4)
    )
    private boolean cancelEquipOffsetForCustomAnim(FirstPersonHandsAndItemsRenderer instance, PoseStack matrices, HumanoidArm arm, float equipProgress) {
        if (Minecraft.getInstance().player == null || arm != Minecraft.getInstance().player.getMainArm()) return true;
        SwingAnimation hands = SwingAnimation.get();
        if (hands == null || !hands.isEnabled() || !hands.auraCheck()) return true;
        return hands.swingMode.is("Отключено");
    }

    @WrapOperation(
            method = "submitArmWithItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V")
    )
    private void handAnimationHook(FirstPersonHandsAndItemsRenderer instance, float swingProgress, PoseStack matrices, int armX, HumanoidArm arm, Operation<Void> original,
                                   @Local(argsOnly = true) InteractionHand hand,
                                   @Local(ordinal = 3, argsOnly = true) float equipProgress,
                                   @Local(argsOnly = true) ItemStack itemStack) {
        if (itemStack.getItem() instanceof CrossbowItem) {
            original.call(instance, swingProgress, matrices, armX, arm);
            return;
        }
        HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress, equipProgress, arm);
        event.hook();
        if (!event.isCancelled()) {
            original.call(instance, swingProgress, matrices, armX, arm);
        }
    }

    @Inject(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
                    ordinal = 0
            )
    )
    public void injectBeforeRenderCrossBowItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
            float tickDelta, float pitch, InteractionHand hand, float swingProgress, ItemStack item,
            float equipProgress, PoseStack matrices, SubmitNodeCollector queue, int light, CallbackInfo ci) {
        applyHandItemTransform(hand, matrices);
    }

    @Inject(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
                    ordinal = 1
            )
    )
    public void injectBeforeRenderItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
            float tickDelta, float pitch, InteractionHand hand, float swingProgress, ItemStack item,
            float equipProgress, PoseStack matrices, SubmitNodeCollector queue, int light, CallbackInfo ci) {
        applyHandItemTransform(hand, matrices);
    }

    @Inject(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IFFLnet/minecraft/world/entity/HumanoidArm;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;)V"
            )
    )
    public void injectBeforeRenderArmHoldingItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
            float tickDelta, float pitch, InteractionHand hand, float swingProgress, ItemStack item,
            float equipProgress, PoseStack matrices, SubmitNodeCollector queue, int light, CallbackInfo ci) {
        applyHandItemTransform(hand, matrices);
    }

    private void applyHandItemTransform(InteractionHand hand, PoseStack matrices) {
        Hands viewModel = Hands.get();
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND
                ? Minecraft.getInstance().player.getMainArm()
                : Minecraft.getInstance().player.getMainArm().getOpposite();
        if (viewModel != null && viewModel.shouldApplyTransforms()) {
            viewModel.applyHandScale(matrices, arm);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
        } else {
            SwingAnimation swing = SwingAnimation.get();
            if (swing != null) {
                swing.applyHandScale(matrices, arm);
            }
        }
    }
}
