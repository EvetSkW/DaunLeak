package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public interface HeldItemRendererAccessor {

    @Invoker("renderMapHand")
    void invokeRenderArm(PoseStack matrices, SubmitNodeCollector queue, int light, HumanoidArm arm,
                         PlayerRenderState playerState);

    @Invoker("renderPlayerArm")
    void invokeRenderArmHoldingItem(PoseStack matrices, SubmitNodeCollector queue, int light,
                                    float equipProgress, float swingProgress, HumanoidArm arm,
                                    PlayerRenderState playerState);

    @Invoker("renderTwoHandedMap")
    void invokeRenderMapInBothHands(PoseStack matrices, SubmitNodeCollector queue, int light,
                                    float pitch, float equipProgress, float swingProgress,
                                    PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state);

    @Invoker("renderOneHandedMap")
    void invokeRenderMapInOneHand(PoseStack matrices, SubmitNodeCollector queue, int light,
                                  float equipProgress, HumanoidArm arm, float swingProgress, ItemStack stack,
                                  PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state);

    @Invoker("applyItemArmTransform")
    void invokeApplyEquipOffset(PoseStack matrices, HumanoidArm arm, float equipProgress);

    @Invoker("applyItemArmAttackTransform")
    void invokeApplySwingOffset(PoseStack matrices, HumanoidArm arm, float swingProgress);
}
