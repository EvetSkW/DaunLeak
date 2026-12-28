package daunleak.base.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HeldItemRenderer.class)
public interface HeldItemRendererAccessor {

    @Invoker("renderArm")
    void invokeRenderArm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Arm arm);

    @Invoker("renderArmHoldingItem")
    void invokeRenderArmHoldingItem(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                    float equipProgress, float swingProgress, Arm arm);

    @Invoker("renderMapInBothHands")
    void invokeRenderMapInBothHands(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                    float pitch, float equipProgress, float swingProgress);

    @Invoker("renderMapInOneHand")
    void invokeRenderMapInOneHand(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                  float equipProgress, Arm arm, float swingProgress, ItemStack stack);

    @Invoker("applyEquipOffset")
    void invokeApplyEquipOffset(MatrixStack matrices, Arm arm, float equipProgress);

    @Invoker("applySwingOffset")
    void invokeApplySwingOffset(MatrixStack matrices, Arm arm, float swingProgress);

    @Invoker("renderItem")
    void invokeRenderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext renderMode,
                          MatrixStack matrices, OrderedRenderCommandQueue queue, int light);
}
