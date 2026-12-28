package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.module.impl.render.Hands;
import daunleak.base.module.impl.render.SwingAnimation;
import daunleak.base.module.impl.render.ViewModel;
import daunleak.base.utils.other.Instance;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.world.level.block.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HeldItemRendererHmiMixin {

    @Shadow protected abstract void renderPlayerArm(PoseStack matrices, SubmitNodeCollector queue, int light, float equipProgress, float swingProgress, HumanoidArm arm, PlayerRenderState playerState);

    @Shadow protected abstract void renderOneHandedMap(PoseStack matrices, SubmitNodeCollector queue, int light, float equipProgress, HumanoidArm arm, float swingProgress, ItemStack stack, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state);

    @Shadow protected abstract void renderTwoHandedMap(PoseStack matrices, SubmitNodeCollector queue, int light, float pitch, float equipProgress, float swingProgress, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state);

    @Shadow protected abstract void applyItemArmTransform(PoseStack matrices, HumanoidArm arm, float equipProgress);

    @Shadow protected abstract void applyItemArmAttackTransform(PoseStack matrices, HumanoidArm arm, float swingProgress);

    @Shadow @Final private Minecraft minecraft;

    @Unique private boolean hmi$repPower = false;
    @Unique private float hmi$prevAge = 0.0F;
    @Unique private double hmi$previousRotation = 0.0;
    @Unique private float hmi$swingAngleY = 0.0F;
    @Unique private float hmi$swingAngleX = 0.0F;
    @Unique private float hmi$swingVelocityY = 0.0F;
    @Unique private float hmi$swingVelocityX = 0.0F;
    @Unique private float hmi$swingVelocityZ = 0.0F;
    @Unique private float hmi$vertAngleY = 0.0F;
    @Unique private float hmi$vertVelocityYSlime = 0.0F;
    @Unique private float hmi$vertAngleYSlime = 0.0F;
    @Unique private float hmi$riptideCounter = 0.0F;
    @Unique private float hmi$netherCounter = 0.0F;
    @Unique private float hmi$fallCounter = 0.0F;
    @Unique private float hmi$inWaterCounter = 0.0F;
    @Unique private float hmi$freezeCounter = 0.0F;
    @Unique private float hmi$clCount = 0.0F;
    @Unique private float hmi$crawlCount = 0.0F;
    @Unique private float hmi$directionalCrawlCount = 0.0F;
    @Unique private float hmi$climbCount = 0.0F;
    @Unique private final float hmi$mouseHolding = 1.0F;
    @Unique private BlockModelRenderState hmi$blockRenderState;
    @Unique private BlockModelResolver hmi$blockModelResolver;

    @Unique private boolean hmi$isAttacking = false;
    @Unique private boolean hmi$left = false;

    @Unique
    private float hmi$easeInOutBack(float x) {
        float c1 = 1.70158F;
        float c2 = c1 * 1.525F;
        return (float) ((double) x < 0.5
                ? Math.pow(2.0 * x, 2.0) * ((c2 + 1.0F) * 2.0F * x - c2) / 2.0
                : (Math.pow(2.0 * x - 2.0, 2.0) * ((c2 + 1.0F) * (x * 2.0F - 2.0F) + c2) + 2.0) / 2.0);
    }

    @Unique
    private void hmi$applyViewModel(PoseStack matrices, HumanoidArm arm, ItemStack item) {
        ViewModel viewModel = Instance.get(ViewModel.class);

        if (viewModel != null
                && viewModel.isEnabled()
                && !item.has(DataComponents.MAP_ID)) {
            viewModel.applyHandPosition(matrices, arm);
        }
    }

    @Unique
    private void hmi$applyTransforms(PoseStack matrices, HumanoidArm arm, ItemStack item, SwingAnimation config) {
        hmi$applyViewModel(matrices, arm, item);

        Hands hands = Hands.get();
        if (hands != null && hands.shouldApplyTransforms()) {
            if (!item.isEmpty()) {
                hands.applyHandTranslation(matrices, arm);
                hands.applyHandScale(matrices, arm);
            }
        } else if (config != null && config.isEnabled()) {
            config.applyHandTranslation(matrices, arm);
            config.applyHandScale(matrices, arm);
        }
    }

    @Unique
    private boolean hmi$isCustomTextureHead(ItemStack item) {
        return item.is(Items.PLAYER_HEAD);
    }

    @Unique
    private boolean hmi$isThrowableItem(ItemStack item) {
        return item.is(Items.EXPERIENCE_BOTTLE)
                || item.is(Items.SPLASH_POTION)
                || item.is(Items.LINGERING_POTION)
                || item.is(Items.ENDER_PEARL)
                || item.is(Items.ENDER_EYE)
                || item.is(Items.EGG)
                || item.is(Items.SNOWBALL)
                || item.is(Items.WIND_CHARGE);
    }

    @Unique
    private boolean hmi$isSimpleBlockModel(ItemStack item) {
        if (!(item.getItem() instanceof BlockItem blockItem)) return false;
        if (hmi$isCustomTextureHead(item)) return false;
        if (item.has(DataComponents.CUSTOM_MODEL_DATA) || item.has(DataComponents.ITEM_MODEL)) return false;
        if (item.is(ConventionalItemTags.BUCKETS) || item.getUseAnimation() == ItemUseAnimation.EAT) return false;
        if (item.is(ItemTags.BANNERS) || item.is(ItemTags.BEDS) || item.is(ItemTags.WOODEN_DOORS)) return false;
        if (item.is(Items.STRING) || item.is(Items.REDSTONE) || item.is(Items.LEVER) || item.is(Items.TRIPWIRE_HOOK)) return false;
        if (item.is(Items.CHEST) || item.is(Items.TRAPPED_CHEST) || item.is(Items.ENDER_CHEST) || item.is(Items.CONDUIT) || item.is(Items.DECORATED_POT)) return false;

        Block block = blockItem.getBlock();
        if (block instanceof ChestBlock || block instanceof ShulkerBoxBlock || block instanceof SkullBlock || block instanceof BedBlock || block instanceof BannerBlock) return false;

        BlockState blockState = block.defaultBlockState();
        if (blockState.getRenderShape() != RenderShape.MODEL) return false;
        if (blockState.is(ConventionalBlockTags.GLASS_PANES) || blockState.is(BlockTags.RAILS) || blockState.is(BlockTags.CLIMBABLE) || blockState.is(BlockTags.COMBINATION_STEP_SOUND_BLOCKS)) return false;

        return true;
    }

    @Unique
    private float hmi$getAttackDamage(ItemStack stack) {
        ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 0.0F;
        float totalDamage = 0.0F;
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE)) {
                totalDamage += (float) entry.modifier().amount();
            }
        }
        return totalDamage;
    }

    @Unique
    private void hmi$altSwing(PoseStack matrices, HumanoidArm arm, float swingProgress) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        float f = Mth.sin(swingProgress * (float) Math.PI);
        matrices.rotate(Axis.YP.rotationDegrees((float) i * (45.0F + f * 0.0F)));
        matrices.rotate(Axis.YP.rotationDegrees((float) i * -45.0F));
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void hmi$onRenderFirstPersonItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state,
                                             float tickDelta, float pitch, InteractionHand hand, float swingProgress,
                                             ItemStack item, float equipProgress, PoseStack matrices,
                                             SubmitNodeCollector vertexConsumers, int light, CallbackInfo ci) {
        if (!SwingAnimation.isCustomHandsActive()) return;

        AbstractClientPlayer player = this.minecraft.player;
        if (player == null) return;

        SwingAnimation swings = SwingAnimation.getInstance();

        boolean isMainHand = (hand == InteractionHand.MAIN_HAND);
        if (!isMainHand && item.isEmpty()) {
            ci.cancel();
            return;
        }
        HumanoidArm arm = isMainHand ? player.getMainArm() : player.getMainArm().getOpposite();

        if (swings.swapHands.getValue()) {
            arm = arm.getOpposite();
        }

        hmi$renderCustomFirstPersonItem(player, playerState, state, tickDelta, pitch, hand, arm, swingProgress, item,
                equipProgress, matrices, vertexConsumers, light);

        ci.cancel();
    }

    @Unique
    private void hmi$renderCustomFirstPersonItem(AbstractClientPlayer player, PlayerRenderState playerState,
                                                 FirstPersonHandsAndItemsRenderState state, float tickDelta, float pitch,
                                                 InteractionHand hand, HumanoidArm arm, float swingProgress, ItemStack item,
                                                 float equipProgress, PoseStack matrices,
                                                 SubmitNodeCollector vertexConsumers, int light) {
        SwingAnimation config = SwingAnimation.getInstance();
        if (config == null) return;

        boolean isUsingSpyglass = player.isUsingItem() && player.getUseItem().is(Items.SPYGLASS);
        if (isUsingSpyglass) return;

        boolean isMainHand = (hand == InteractionHand.MAIN_HAND);
        boolean rightArm = (arm == HumanoidArm.RIGHT);
        int l = rightArm ? 1 : -1;
        float sideFactor = rightArm ? 1.0F : -1.0F;

        float yaw = player.getYRot();
        double radians = Math.toRadians(yaw);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        Vec3 horizontalVelocity = player.getDeltaMovement();
        double dotProduct = horizontalVelocity.x * forwardX + horizontalVelocity.z * forwardZ;
        double crossProduct = horizontalVelocity.x * forwardZ - horizontalVelocity.z * forwardX;

        float al = (player.getXRot() != 0.0F) ? (90.0F / player.getXRot() / 10.0F) : 1.0F;
        al = Mth.clamp(al, 0.0F, 1.0F);
        if (al <= 0.0F) al = 1.0F;

        matrices.pushPose();
        matrices.pushPose();

        hmi$applyTransforms(matrices, arm, item, config);

        double tt = (1.0 / Math.max(this.minecraft.getFps(), 1)) * 30.0;
        float smoothness = config.getSmoothness();
        float hmiProgress = (float) Math.pow(Mth.clamp(swingProgress, 0.0F, 1.0F), smoothness);
        float swing_rot = (double) hmiProgress < 0.6
                ? Mth.sin(Mth.clamp(hmiProgress, 0.0F, 0.12506F) * 12.56F)
                : Mth.sin(Mth.clamp(hmiProgress, 0.62532F, 0.75038F) * 12.56F);
        float swing = Mth.sin(hmiProgress * (float) Math.PI);
        swing = hmi$easeInOutBack(swing);
        boolean sharpSword = item.is(ItemTags.SWORDS) && config.isSharpAnimation();


        if (this.minecraft.options.keyAttack.isDown() && !this.hmi$isAttacking && swingProgress == 0.0F) {
            this.hmi$left = !this.hmi$left;
        }

        // Swings and weapon movement
        if (!item.isEmpty() && item.getUseAnimation() != ItemUseAnimation.CROSSBOW && item.getUseAnimation() != ItemUseAnimation.SPEAR && item.getUseAnimation() != ItemUseAnimation.BLOCK) {
            if ((this.hmi$left || item.is(ItemTags.SWORDS) || item.is(ItemTags.AXES)) && !item.is(ItemTags.SHOVELS)) {
                if (sharpSword) {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.rotate(Axis.XN.rotationDegrees(-30.0F * swing_rot));
                    matrices.rotate(Axis.ZP.rotationDegrees(-20.0F * swing_rot * sideFactor));
                    matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                } else if (!item.is(ItemTags.SWORDS) && !item.is(ItemTags.AXES)) {
                    if (item.getUseAnimation() == ItemUseAnimation.SPEAR || item.is(Items.TRIDENT)) {
                        matrices.translate(0.0F, 0.0F, 0.45 * (double) swing_rot);
                        matrices.translate(-0.25F * (double) sideFactor * (double) swing, -0.35 * (double) swing_rot, -0.6 * (double) swing);
                        matrices.translate(0.0F, 0.1 * (double) swing, 0.0F);
                        matrices.rotate(Axis.YP.rotationDegrees(15.0F * swing_rot * sideFactor));
                        matrices.rotate(Axis.ZP.rotationDegrees(30.0F * swing_rot * sideFactor));
                    } else if (item.is(ConventionalItemTags.TOOLS) && item.getUseAnimation() != ItemUseAnimation.BLOCK && !item.is(ItemTags.SHOVELS)) {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                        matrices.rotate(Axis.XN.rotationDegrees(-30.0F * swing_rot));
                        matrices.rotate(Axis.ZP.rotationDegrees(-20.0F * swing_rot * sideFactor));
                        matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                    } else if (item.getUseAnimation() != ItemUseAnimation.BLOCK) {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.1 * (double) swing);
                        matrices.rotate(Axis.XN.rotationDegrees(-30.0F * swing_rot));
                        matrices.rotate(Axis.ZP.rotationDegrees(-10.0F * swing_rot * sideFactor));
                        matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                        matrices.rotate(Axis.YP.rotationDegrees(10.0F * swing * sideFactor));
                    } else {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.2 * (double) swing);
                        matrices.rotate(Axis.XN.rotationDegrees(-10.0F * swing_rot));
                        matrices.rotate(Axis.ZP.rotationDegrees(-10.0F * swing_rot * sideFactor));
                        matrices.rotate(Axis.XN.rotationDegrees(20.0F * swing));
                    }
                } else {
                    matrices.translate(0.8 * (double) sideFactor * (double) swing_rot, 0.3 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.rotate(Axis.YP.rotationDegrees(15.0F * swing_rot * sideFactor));
                    matrices.rotate(Axis.XN.rotationDegrees(-20.0F * swing_rot));
                    matrices.rotate(Axis.ZP.rotationDegrees(-70.0F * swing_rot * sideFactor));
                    if (item.is(ItemTags.SWORDS)) {
                        matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                    } else {
                        matrices.rotate(Axis.XN.rotationDegrees(30.0F * swing));
                    }
                }
            } else if (!item.is(ItemTags.SHOVELS)) {
                if (sharpSword || item.is(ItemTags.SWORDS)
                        || (item.is(ConventionalItemTags.TOOLS) && !item.is(ItemTags.SHOVELS))) {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.rotate(Axis.XN.rotationDegrees(-30.0F * swing_rot));
                    matrices.rotate(Axis.ZP.rotationDegrees(-20.0F * swing_rot * sideFactor));
                    matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                } else {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.1 * (double) swing);
                    matrices.rotate(Axis.XN.rotationDegrees(-30.0F * swing_rot));
                    matrices.rotate(Axis.ZP.rotationDegrees(-10.0F * swing_rot * sideFactor));
                    matrices.rotate(Axis.XN.rotationDegrees(40.0F * swing));
                    matrices.rotate(Axis.YP.rotationDegrees(10.0F * swing * sideFactor));
                }
            } else {
                matrices.translate(0.0F, 0.15 * (double) swing_rot, -0.25F * (double) swing_rot);
                matrices.translate(0.0F, 0.0F, -0.2 * (double) swing);
                matrices.rotate(Axis.YP.rotationDegrees(15.0F * swing_rot));
                matrices.rotate(Axis.XP.rotationDegrees(-35.0F * swing_rot));
                matrices.rotate(Axis.XP.rotationDegrees(30.0F * swing));
            }
        } else if (Block.byItem(item.getItem()) != Blocks.AIR
                && (!item.is(ConventionalItemTags.TOOLS) || item.is(ItemTags.TRIMMABLE_ARMOR)
                || item.is(ItemTags.BOOKSHELF_BOOKS) || item.getUseAnimation() == ItemUseAnimation.EAT || !item.isEnchantable())
                && item.getUseAnimation() != ItemUseAnimation.BOW && item.getUseAnimation() != ItemUseAnimation.SPYGLASS
                && this.hmi$getAttackDamage(item) == 0.0F && item.getUseAnimation() != ItemUseAnimation.BLOCK
                && !item.is(Items.WARPED_FUNGUS_ON_A_STICK) && !item.is(Items.CARROT_ON_A_STICK)
                && !item.is(Items.FISHING_ROD) && !item.is(Items.SHEARS)) {
            swingProgress = (float) ((double) swingProgress * 1.2);
            if (swingProgress > 1.0F) swingProgress = 0.0F;
        } else if (!item.is(ItemTags.SHOVELS)) {
            swingProgress = swingProgress * 1.5F;
            if (swingProgress > 1.0F) swingProgress = 0.0F;
        }

        if (player.getDeltaMovement().length() >= 0.08) {
            this.hmi$crawlCount = (float) ((double) this.hmi$crawlCount + 0.1 * player.getDeltaMovement().length() * 2.0 * tt);
            this.hmi$directionalCrawlCount = (float) ((double) this.hmi$directionalCrawlCount + 0.1 * dotProduct * 4.0 * tt);
            this.hmi$directionalCrawlCount = (float) ((double) this.hmi$directionalCrawlCount
                    + (dotProduct > 0.0 ? 0.1 * Math.abs(crossProduct) * 4.0 * tt : 0.1 * Math.abs(crossProduct) * -1.0 * 4.0 * tt));
        }

        if (player.getDeltaMovement().y() > 0.0) this.hmi$climbCount = (float) ((double) this.hmi$climbCount + 0.1 * tt);
        if (player.getDeltaMovement().y() < 0.0) this.hmi$climbCount = (float) ((double) this.hmi$climbCount - 0.1 * tt);

        if ((player.isVisuallyCrawling() && config.climbAndCrawl.getValue()
                || player.onClimbable() && !player.onGround() && Math.abs(player.getDeltaMovement().y()) > 0.0 && config.climbAndCrawl.getValue())
                && !player.isUsingItem() && swingProgress == 0.0F) {
            this.hmi$clCount = (float) ((double) this.hmi$clCount + 0.1 * tt);
            if (this.hmi$clCount > 1.0F) this.hmi$clCount = 1.0F;
            if (!item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN)) {
                matrices.rotate(Axis.XP.rotationDegrees(-20.0F * this.hmi$clCount));
            }
        } else {
            this.hmi$clCount = (float) ((double) this.hmi$clCount * Math.pow(0.88, tt));
        }

        if (swingProgress == 0.0F) {
            matrices.translate(isMainHand ? player.getXRot() / 650.0F * this.hmi$clCount * -1.0F : player.getXRot() / 650.0F * this.hmi$clCount, 0.0F, 0.0F);
            matrices.rotate(Axis.XP.rotationDegrees(player.getXRot() * this.hmi$clCount));
        }

        if (!item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN)) {
            matrices.translate(0.0F, 0.0F, player.getXRot() / 120.0F * this.hmi$clCount);
        } else if (swingProgress == 0.0F) {
            matrices.translate(0.0F, 0.0F, player.getXRot() / 80.0F * this.hmi$clCount);
        }

        if (player.onClimbable() && config.climbAndCrawl.getValue() && !player.onGround()
                && !item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN) && !player.isUsingItem()) {
            matrices.translate(0.0F, 0.1, -0.2);
        }

        if ((player.isInWater() || player.isInLava()) && !player.isSwimming() && !player.isUnderWater()) {
            this.hmi$inWaterCounter = (float) ((double) this.hmi$inWaterCounter + 0.1 * tt);
            if (this.hmi$inWaterCounter >= 1.0F) this.hmi$inWaterCounter = 1.0F;
        } else {
            this.hmi$inWaterCounter = (float) ((double) this.hmi$inWaterCounter * Math.pow(0.88, tt));
        }

        if (player.getPercentFrozen() > 0.1F) {
            this.hmi$freezeCounter = (float) ((double) this.hmi$freezeCounter + 0.1 * tt);
        } else {
            this.hmi$freezeCounter = (float) ((double) this.hmi$freezeCounter * Math.pow(0.88, tt));
        }

        matrices.translate(0.0F, 0.02 * (double) this.hmi$inWaterCounter, 0.0F);
        matrices.rotate(Axis.ZP.rotationDegrees(8.0F * sideFactor * this.hmi$inWaterCounter));
        matrices.rotate(Axis.XP.rotationDegrees(0.3F * Mth.sin(this.hmi$freezeCounter * 5.0F)));

        if (player.getDeltaMovement().y() < -0.85 && item.is(Items.MACE) && player.getMainHandItem() == item) {
            this.hmi$fallCounter = (float) ((double) this.hmi$fallCounter + 0.1 * tt);
            if (this.hmi$fallCounter >= 1.0F) this.hmi$fallCounter = 1.0F;
        } else {
            this.hmi$fallCounter = (float) ((double) this.hmi$fallCounter * Math.pow(0.88, tt));
        }

        if (isMainHand) {
            matrices.rotate(Axis.XP.rotationDegrees(45.0F * this.hmi$fallCounter));
            matrices.translate(0.0F, -0.2 * (double) this.hmi$fallCounter, 0.0F);
        }

        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY + player.getDeltaMovement().y() * 0.015 * tt);
        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY - (0.1F * this.hmi$vertAngleY) * tt);
        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY * Math.pow(0.88, tt));
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + player.getDeltaMovement().y() * 0.015 * tt);
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime - (0.1F * this.hmi$vertAngleYSlime) * tt);
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime * Math.pow(0.88, tt));
        this.hmi$vertAngleYSlime = (float) ((double) this.hmi$vertAngleYSlime + (double) this.hmi$vertVelocityYSlime * tt);
        matrices.translate(0.0F, this.hmi$vertAngleY * -1.0F, 0.0F);
        matrices.translate(0.0F, Math.sin((double) player.tickCount * 0.1) * 0.007 * (double) sideFactor, 0.0F);
        matrices.rotate(Axis.YP.rotationDegrees(0.15F * Mth.sin((float) player.tickCount * 0.15F) * sideFactor));

        if ((!item.isEmpty() && item.getUseAnimation() != ItemUseAnimation.CROSSBOW && item.getUseAnimation() != ItemUseAnimation.SPEAR && item.getUseAnimation() != ItemUseAnimation.BLOCK) || player.isVisuallyCrawling() || player.onClimbable() && !player.onGround() || player.isSwimming()) {
            matrices.translate(0.0F, -0.1, 0.1);
        }

        if (item.is(Items.LANTERN) || item.is(Items.SOUL_LANTERN) || item.is(ItemTags.HANGING_SIGNS)) {
            matrices.translate(0.0F, 0.1, 0.0F);
            if (player.isSwimming()) matrices.translate(0.0F, -0.1, 0.1);
        }

        // Swimming animation
        if (player.isSwimming() && swingProgress == 0.0F && config.swimmingAnimation.getValue()) {
            double distance = this.hmi$crawlCount;
            double swingAmplitude = 1.5;
            double frequency = 2.0;
            double s = distance * frequency;
            double handRotation = Math.sin(s) * swingAmplitude;
            double smoothRotation = handRotation * 0.8 + this.hmi$previousRotation * 0.2;
            matrices.rotate(Axis.YP.rotationDegrees((float) (isMainHand ? smoothRotation : -smoothRotation)));
            matrices.translate(0.0F, 0.0F, smoothRotation * 0.2);
            double k = this.hmi$crawlCount * 2.0F;
            double a = Math.cos(k);
            double b = a;
            if (a <= 0.0) b = a * 0.5;

            matrices.rotate(Axis.YN.rotationDegrees((float) (isMainHand ? b * 30.0 : b * 30.0 * -1.0)));
            matrices.translate(0.0F, 0.0F, a * 0.2);
            this.hmi$previousRotation = smoothRotation;
        }

        // Climbing and crawling
        if ((player.onClimbable() && !player.onGround() || player.isVisuallyCrawling() && swingProgress == 0.0F) && !player.isUsingItem()) {
            double s = this.hmi$climbCount;
            float a = Mth.cos((float) s * 2.0F);
            if (player.onClimbable()) {
                if (!item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN)) {
                    matrices.rotate(Axis.XP.rotationDegrees(20.0F * a * sideFactor));
                } else {
                    matrices.rotate(Axis.XP.rotationDegrees(1.0F * a * sideFactor));
                }
            }

            if (player.isVisuallyCrawling() && !player.isUsingItem() && swingProgress == 0.0F) {
                float crawlProgress = Mth.sin(this.hmi$directionalCrawlCount * 4.0F * this.hmi$mouseHolding);
                float upAndDown = Mth.cos(this.hmi$directionalCrawlCount * 4.0F * this.hmi$mouseHolding);
                if (item.is(Items.LANTERN) || item.is(Items.SOUL_LANTERN)) {
                    crawlProgress *= 0.14F;
                    upAndDown *= 0.14F;
                }

                matrices.translate(0.2 * (double) crawlProgress, 0.3 * (double) crawlProgress * (double) sideFactor,
                        -0.2 * (double) crawlProgress * (double) sideFactor * (double) al);
                matrices.rotate(Axis.YP.rotationDegrees(25.0F * crawlProgress));
                matrices.rotate(Axis.XP.rotationDegrees(Mth.clamp(20.0F * upAndDown * sideFactor, 0.0F, 20.0F)));
            }
        }

        // ================= Item and Hand rendering by type =================
        if (item.isEmpty()) {
            if (!player.isInvisible()) {
                if ((player.onGround() || !player.onClimbable()) && !player.isSwimming() && !player.isVisuallyCrawling()) {
                    matrices.translate(0.0F, 0.2 * (double) swing_rot, 0.15 * (double) swing_rot);
                    matrices.translate(0.1 * (double) sideFactor * (double) swing, 0.15 * (double) swing, -0.45 * (double) swing);
                    matrices.rotate(Axis.YP.rotationDegrees(35.0F * swing * sideFactor));
                    matrices.rotate(Axis.XP.rotationDegrees(-30.0F * swing));
                    matrices.rotate(Axis.YP.rotationDegrees(-10.0F * swing_rot * sideFactor));
                    matrices.rotate(Axis.XP.rotationDegrees(10.0F * swing_rot));
                    renderPlayerArm(matrices, vertexConsumers, light, 0.0F, 0.0F, arm, playerState);
                } else {
                    matrices.translate(1.0F * sideFactor, 0.0F - (double) equipProgress * 0.3, 0.3);
                    matrices.rotate(Axis.YP.rotationDegrees(45.0F * sideFactor));
                    matrices.rotate(Axis.ZP.rotationDegrees(-40.0F * sideFactor));
                    matrices.rotate(Axis.XP.rotationDegrees(30.0F));
                    this.hmi$altSwing(matrices, arm, swingProgress);
                    matrices.scale(0.9F, 0.9F, 0.9F);
                    renderPlayerArm(matrices, vertexConsumers, light, 0.0F, 0.0F, arm, playerState);
                }
            }
        } else if (item.has(DataComponents.MAP_ID)) {
            if (isMainHand && state.offHandItem.isEmpty()) {
                matrices.translate(0.0F, 0.1, 0.0F);
                renderTwoHandedMap(matrices, vertexConsumers, light, pitch, equipProgress, swingProgress, playerState, state);
            } else {
                matrices.translate(isMainHand ? -0.1 : 0.1, 0.1, 0.0F);
                renderOneHandedMap(matrices, vertexConsumers, light, equipProgress, arm, swingProgress, item, playerState, state);
            }
        } else if (item.getUseAnimation() == ItemUseAnimation.CROSSBOW) {
            matrices.pushPose();
            boolean charged = CrossbowItem.isCharged(item);
            if (player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand) {
                applyItemArmTransform(matrices, arm, equipProgress);
                matrices.translate((float) l * -0.4785682F, -0.094387F, 0.05731531F);
                matrices.rotate(Axis.XP.rotationDegrees(-11.935F));
                matrices.rotate(Axis.YP.rotationDegrees((float) l * 65.3F));
                matrices.rotate(Axis.ZP.rotationDegrees((float) l * -9.785F));
                float f = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                float g = f / (float) CrossbowItem.getChargeDuration(item, player);
                if (g > 1.0F) g = 1.0F;

                if (g > 0.1F) {
                    float h = Mth.sin((f - 0.1F) * 1.3F);
                    float j = g - 0.1F;
                    float k = h * j;
                    matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                }

                matrices.translate(g * 0.0F, g * 0.0F, g * 0.04F);
                matrices.scale(1.0F, 1.0F, 1.0F + g * 0.2F);
                matrices.rotate(Axis.YN.rotationDegrees((float) l * 45.0F));
            } else {
                applyItemArmTransform(matrices, arm, equipProgress);
                applyItemArmAttackTransform(matrices, arm, swingProgress);
                if (charged && swingProgress < 0.001F && isMainHand) {
                    matrices.translate((float) l * -0.641864F, 0.0F, 0.0F);
                    matrices.rotate(Axis.YP.rotationDegrees((float) l * 10.0F));
                }
            }

            hmi$renderItem(player, item, rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    matrices, vertexConsumers, light, state, isMainHand);
            matrices.popPose();

            if (player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand) {
                float f = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                float g = f / (float) CrossbowItem.getChargeDuration(item, player);
                if (g > 1.0F) g = 1.0F;

                if (g > 0.1F) {
                    float h = Mth.sin((f - 0.1F) * 1.3F);
                    float j = g - 0.1F;
                    float k = h * j;
                    matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                }

                matrices.rotate(Axis.YN.rotationDegrees((double) g <= 0.2 ? 75.0F * g * 5.0F * (float) l : (float) (75 * l)));
                matrices.rotate(Axis.XN.rotationDegrees(10.0F * g * 1.5F));
                matrices.translate(-0.37 * (double) l, 0.0F, 0.6);
                matrices.translate(0.15 * (double) g * (double) l, 0.0F, 0.0F);
                renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm.getOpposite(), playerState);
            }
        } else {
            // General items (Swords, Tools, Shields, Bows, Tridents, Throwables, Food, Blocks)
            boolean isUsingCurrentItem = player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand;

            if (isUsingCurrentItem) {
                switch (item.getUseAnimation()) {
                    case NONE -> {
                        applyItemArmTransform(matrices, arm, equipProgress);
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                    }
                    case EAT, DRINK -> {
                        float u = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                        float y = u / 5.0F;
                        if (y > 1.0F) y = 1.0F;
                        float q = Mth.sin(u / 2.0F * (float) Math.PI) / 10.0F;
                        matrices.translate(1 * l, 0.1, 0.3);
                        matrices.translate(0.2 * (double) l * (double) y, -0.7 * (double) y, -0.2 * (double) y);
                        matrices.translate(0.0F, -0.2 * (double) q, -0.2 * (double) q);
                        matrices.translate(0.0F, 0.1 * (double) hmi$easeInOutBack(Mth.sin(y * (float) Math.PI)), 0.0F);
                        matrices.rotate(Axis.YP.rotationDegrees(45 * l));
                        matrices.rotate(Axis.ZP.rotationDegrees(-40 * l));
                        matrices.rotate(Axis.XP.rotationDegrees(30.0F));
                        this.hmi$altSwing(matrices, arm, swingProgress);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                        matrices.rotate(Axis.YP.rotationDegrees(45.0F * y * (float) l));
                        renderPlayerArm(matrices, vertexConsumers, light, 0.0F, swingProgress, arm, playerState);
                    }
                    case BOW -> {
                        float m1 = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                        float f1 = Mth.clamp(m1 / 20.0F, 0.0F, 1.0F);

                        // Holding arm
                        matrices.pushPose();
                        matrices.translate(sideFactor * 0.15F, 0.0F, (double) f1 * 0.15F);
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                        matrices.popPose();

                        // String pulling arm (opposite)
                        matrices.pushPose();
                        matrices.translate(sideFactor * 0.5F, -0.45F, 0.1F);
                        matrices.rotate(Axis.XP.rotationDegrees(17.0F));
                        matrices.rotate(Axis.ZP.rotationDegrees(-17.0F * sideFactor));
                        matrices.rotate(Axis.YP.rotationDegrees(57.0F * sideFactor));
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm.getOpposite(), playerState);
                        matrices.popPose();

                        // Bow item transforms
                        matrices.translate(0.8 * (double) l, 0.0F - equipProgress * 0.3F, -0.1);
                        matrices.rotate(Axis.XN.rotationDegrees(75.0F));
                        matrices.rotate(Axis.ZN.rotationDegrees(-15 * l));
                        if (config.mb3DCompat.getValue()) {
                            matrices.rotate(Axis.YP.rotationDegrees(10 * l));
                        }
                    }
                    case BLOCK -> {
                        // Shield blocking pose
                        matrices.translate((float) l * -0.2F, 0.12F, 0.15F);
                        matrices.rotate(Axis.XP.rotationDegrees(-15.0F));
                        matrices.rotate(Axis.YP.rotationDegrees((float) l * 25.0F));
                        matrices.rotate(Axis.ZP.rotationDegrees((float) l * -10.0F));
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                    }
                    case SPEAR -> {
                        // Trident / Spear aiming pose
                        float f = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                        float g = Mth.clamp(f / 10.0F, 0.0F, 1.0F);

                        matrices.translate((float) l * -0.35F, 0.45F, 0.15F);
                        matrices.rotate(Axis.XP.rotationDegrees(-45.0F));
                        matrices.rotate(Axis.YP.rotationDegrees((float) l * 30.0F));
                        matrices.rotate(Axis.ZP.rotationDegrees((float) l * -15.0F));
                        matrices.translate(0.0F, 0.0F, (double) g * 0.2F);
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                    }
                    case BRUSH -> {
                        float f5 = (float) (player.getUseItemRemainingTicks() % 10);
                        float g5 = f5 - tickDelta + 1.0F;
                        float h5 = 1.0F - g5 / 10.0F;
                        float n = -15.0F + 75.0F * Mth.cos(h5 * 2.0F * (float) Math.PI);
                        float z = (float) item.getUseDuration(player) - ((float) player.getUseItemRemainingTicks() - tickDelta + 1.0F);
                        float x = Mth.clamp(z / 4.0F, 0.0F, 1.0F);

                        matrices.rotate(Axis.YP.rotationDegrees((float) (25 * l) * x));
                        matrices.translate(0.3F * (float) l * x, 0.3 * (double) x, 0.1 * (double) x);
                        if (x == 1.0F) matrices.rotate(Axis.YP.rotationDegrees(n / 20.0F));

                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                    }
                    case BUNDLE -> {
                        matrices.translate(1 * l, 0.0F - (double) equipProgress * 0.3, 0.3);
                        matrices.rotate(Axis.YP.rotationDegrees(45 * l));
                        matrices.rotate(Axis.ZP.rotationDegrees(-40 * l));
                        matrices.rotate(Axis.XP.rotationDegrees(30.0F));
                        this.hmi$altSwing(matrices, arm, swingProgress);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                        renderPlayerArm(matrices, vertexConsumers, light, 0.0F, 0.0F, arm, playerState);
                    }
                    default -> {
                        applyItemArmTransform(matrices, arm, equipProgress);
                        renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                    }
                }
            } else if (player.isAutoSpinAttack() && (item.getUseAnimation() == ItemUseAnimation.SPEAR || item.is(Items.TRIDENT))) {
                // Riptide animation
                this.hmi$riptideCounter = (float) ((double) this.hmi$riptideCounter + 0.15 * tt);
                matrices.rotate(Axis.XP.rotationDegrees(45.0F - this.hmi$riptideCounter * 2.0F));
                matrices.rotate(Axis.YP.rotationDegrees(25 * l));
                matrices.translate(0.2 * (double) l, 0.0F, 0.75F);
                matrices.translate(0.0F, 0.0F, 0.01 * (double) Mth.sin(this.hmi$riptideCounter * 6.28F));
                renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm, playerState);
                matrices.rotate(Axis.XP.rotationDegrees(135.0F));
                matrices.rotate(Axis.ZP.rotationDegrees(-65 * l));
                matrices.translate(0.65F * (float) l, -1.0F, -0.6);
            } else {
                // Idle arm pose
                this.hmi$riptideCounter = 0.0F;
                if (!item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN) && !item.is(ItemTags.HANGING_SIGNS)) {
                    if (item.getUseAnimation() == ItemUseAnimation.BLOCK) matrices.translate(0.0F, -0.2, 0.0F);
                } else {
                    matrices.translate(0.1 * (double) l, 0.0F, -0.1);
                    matrices.rotate(Axis.XP.rotationDegrees(10.0F));
                }

                matrices.translate(1 * l, 0.0F - (double) equipProgress * 0.3, 0.3);
                matrices.rotate(Axis.YP.rotationDegrees(45 * l));
                matrices.rotate(Axis.ZP.rotationDegrees(-40 * l));
                matrices.rotate(Axis.XP.rotationDegrees(30.0F));
                this.hmi$altSwing(matrices, arm, swingProgress);
                matrices.scale(0.9F, 0.9F, 0.9F);
                renderPlayerArm(matrices, vertexConsumers, light, 0.0F, 0.0F, arm, playerState);
            }

            // General item positioning relative to arm
            matrices.translate(-0.3 * (double) l, 0.65, -0.1);
            matrices.rotate(Axis.YP.rotationDegrees(-65 * l));
            matrices.rotate(Axis.XP.rotationDegrees(10.0F));
            if (item.is(ItemTags.WOOL_CARPETS)) matrices.translate(0.2 * (double) l, -0.1, 0.0F);

            if (Block.byItem(item.getItem()) != Blocks.AIR && item.getUseAnimation() != ItemUseAnimation.EAT
                    && !item.is(ConventionalItemTags.BUCKETS)) {
                if (item.getHoverName().getString().toLowerCase().contains("torch")) {
                    matrices.scale(1.5F, 1.5F, 1.5F);
                    matrices.rotate(Axis.YN.rotationDegrees(25 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(5.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(75 * l));
                    matrices.translate(0.2 * (double) l, 0.2, 0.05);
                } else if ((item.is(Items.STRING) || item.is(Items.REDSTONE) || item.is(Items.LEVER)
                        || item.is(Items.TRIPWIRE_HOOK)
                        || Block.byItem(item.getItem()).defaultBlockState().is(ConventionalBlockTags.GLASS_PANES)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.RAILS)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.CLIMBABLE)
                        || item.is(ItemTags.WOODEN_DOORS))
                        && !Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.LEAVES)
                        && !Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.COMBINATION_STEP_SOUND_BLOCKS)
                        && !Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.BANNERS)) {
                    matrices.translate(0.0F, 0.0F, -0.1);
                    matrices.rotate(Axis.YN.rotationDegrees(5 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(15.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(75 * l));
                } else if (!item.is(Items.LANTERN) && !item.is(Items.SOUL_LANTERN) && !item.is(ItemTags.HANGING_SIGNS)) {
                    matrices.rotate(Axis.YN.rotationDegrees(25 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(5.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(75 * l));
                    matrices.translate(0.2 * (double) l, 0.2, 0.05);
                    if (Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.BANNERS)) {
                        matrices.translate(-0.2 * (double) l, 0.0F, 0.0F);
                        matrices.scale(1.1F, 1.1F, 1.1F);
                    }
                } else {
                    float yawDelta = player.getYRot() - player.getYHeadRot();
                    this.hmi$swingVelocityY += yawDelta * 0.015F * (float) tt;
                    this.hmi$swingVelocityY += swingProgress * 2.0F * (float) tt;
                    this.hmi$swingVelocityY -= 0.1F * this.hmi$swingAngleY * (float) tt;
                    this.hmi$swingVelocityX -= 0.1F * this.hmi$swingAngleX * (float) tt;
                    this.hmi$swingVelocityY = (float) ((double) this.hmi$swingVelocityY * Math.pow(0.88, tt));
                    this.hmi$swingVelocityX = (float) ((double) this.hmi$swingVelocityX * Math.pow(0.88, tt));
                    this.hmi$swingAngleY += this.hmi$swingVelocityY * (float) tt;
                    this.hmi$swingAngleX += this.hmi$swingVelocityX * (float) tt;
                    double currentSpeed = player.getDeltaMovement().length();
                    this.hmi$swingVelocityZ = (float) ((double) this.hmi$swingVelocityZ
                            + (isMainHand ? (currentSpeed * -1.0 * 15.0 - (double) this.hmi$swingVelocityZ) * 0.1 * tt
                            : (currentSpeed * 15.0 - (double) this.hmi$swingVelocityZ) * 0.1 * tt));
                    if ((currentSpeed > 0.09 && player.onGround() || player.isSwimming()
                            || player.onClimbable() && !player.onGround()) && this.minecraft.options.bobView().get()) {
                        boolean randomBoolean = new Random().nextBoolean();
                        this.hmi$swingVelocityY += (float) (randomBoolean ? -5.5 * currentSpeed * tt : 5.5 * currentSpeed * tt);
                    }

                    matrices.translate(0.0F, 0.0F, -0.1);
                    matrices.rotate(Axis.YN.rotationDegrees((float) (35 * l) + this.hmi$swingAngleY));
                    matrices.rotate(Axis.XP.rotationDegrees(15.0F + this.hmi$swingAngleX));
                    matrices.rotate(Axis.ZP.rotationDegrees((float) (75 * l) + this.hmi$swingVelocityZ));
                    if (item.is(ItemTags.HANGING_SIGNS)) {
                        matrices.translate(0.0F, -0.1, 0.0F);
                        matrices.rotate(Axis.YP.rotationDegrees(-45 * l));
                    }

                    matrices.translate(0.3 * (double) l, -0.35, 0.0F);
                    matrices.translate(0.0F, 0.0F, 0.1);
                    matrices.scale(1.5F, 1.5F, 1.5F);
                }
            } else {
                // Non-block items
                if (hmi$isThrowableItem(item)) {
                    // Throwables (XP bottle, splash potions, ender pearl, etc.)
                    matrices.rotate(Axis.YN.rotationDegrees(10 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(20.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(65 * l));
                    matrices.translate(0.05 * (double) l, 0.05, -0.05);
                    matrices.scale(0.95F, 0.95F, 0.95F);
                } else if (item.getUseAnimation() == ItemUseAnimation.BLOCK || item.is(Items.SHIELD)) {
                    // Shield
                    matrices.rotate(Axis.ZP.rotationDegrees(160 * l));
                    matrices.rotate(Axis.YP.rotationDegrees(-60 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(-70.0F));
                    matrices.scale(0.75F, 0.75F, 0.75F);
                    matrices.translate(0.15 * (double) l, isMainHand ? 0.35 : 0.45, isMainHand ? -0.15 : -0.1);
                    matrices.translate(0.17 * (double) l, 0.0F, 0.3);
                    matrices.rotate(Axis.YP.rotationDegrees(-90 * l));
                } else if (item.getUseAnimation() == ItemUseAnimation.SPEAR || item.is(Items.TRIDENT)) {
                    // Trident / Spear
                    matrices.rotate(Axis.YN.rotationDegrees(75 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(90.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(45 * l));
                    matrices.translate(-0.3F * (float) l, 0.0F, 0.0F);
                    matrices.scale(1.2F, 1.2F, 1.2F);
                } else if ((!item.is(ConventionalItemTags.TOOLS) || item.is(ItemTags.TRIMMABLE_ARMOR)
                        || item.is(ItemTags.BOOKSHELF_BOOKS) || item.getUseAnimation() == ItemUseAnimation.EAT || !item.isEnchantable())
                        && item.getUseAnimation() != ItemUseAnimation.BOW && item.getUseAnimation() != ItemUseAnimation.SPYGLASS
                        && this.hmi$getAttackDamage(item) == 0.0F
                        && !item.is(Items.WARPED_FUNGUS_ON_A_STICK) && !item.is(Items.CARROT_ON_A_STICK)
                        && !item.is(Items.FISHING_ROD) && !item.is(Items.SHEARS) && !item.is(ItemTags.HOES)
                        && !config.mb3DCompat.getValue()) {
                    if (item.getUseAnimation() == ItemUseAnimation.BRUSH) {
                        matrices.rotate(Axis.XN.rotationDegrees(25.0F));
                        matrices.translate(isMainHand ? 0.0F : 0.35, isMainHand ? 0.0F : 0.25F, isMainHand ? 0.0F : 0.37);
                        if (!isMainHand) matrices.scale(0.75F, 0.75F, 0.75F);

                        matrices.rotate(Axis.ZN.rotationDegrees(-75 * l));
                        matrices.rotate(Axis.XN.rotationDegrees(35.0F));
                        matrices.translate(isMainHand ? -0.05 : 0.85, isMainHand ? 0.0F : 0.05, isMainHand ? 0.08 : -0.2);
                    } else {
                        matrices.rotate(Axis.YN.rotationDegrees(5 * l));
                        matrices.rotate(Axis.XP.rotationDegrees(15.0F));
                        matrices.rotate(Axis.ZP.rotationDegrees(75 * l));
                        matrices.translate(0.0F, -0.05, -0.1);
                        matrices.scale(0.7F, 0.7F, 0.7F);
                    }

                    if (item.is(Items.FEATHER) || item.is(Items.SLIME_BALL) || item.is(Items.PUFFERFISH)) {
                        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                        if ((player.getDeltaMovement().length() > 0.09 && player.onGround() || player.isSwimming()
                                || player.isVisuallyCrawling() || player.onClimbable() && !player.onGround())
                                && this.minecraft.options.bobView().get()) {
                            this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getDeltaMovement().length() * tt);
                        }

                        matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                    }
                } else {
                    // Standard weapons & tools (swords, pickaxes, axes, shovels, bows)
                    matrices.rotate(Axis.YN.rotationDegrees(75 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(70.0F));
                    matrices.rotate(Axis.ZP.rotationDegrees(45 * l));
                    matrices.scale(1.2F, 1.2F, 1.2F);

                    if (item.getUseAnimation() == ItemUseAnimation.BOW && !player.isUsingItem()) {
                        matrices.translate(-0.1 * (double) l, -0.2, 0.0F);
                    }

                    if (item.is(Items.MACE)) {
                        if (config.mb3DCompat.getValue()) {
                            matrices.translate(-0.08, 0.17, 0.0F);
                            matrices.rotate(Axis.XP.rotationDegrees(40.0F));
                        }

                        matrices.translate(0.1 * (double) l, 0.0F, 0.0F);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                    }
                }
            }

            if (hmi$isSimpleBlockModel(item)) {
                BlockItem blockItem = (BlockItem) item.getItem();
                if (this.hmi$blockModelResolver == null) {
                    this.hmi$blockModelResolver = new BlockModelResolver(this.minecraft.getModelManager());
                    this.hmi$blockRenderState = new BlockModelRenderState();
                }
                matrices.pushPose();
                if (!rightArm) matrices.translate(-0.4F, 0.0F, 0.0F);

                matrices.scale(0.4F, 0.4F, 0.4F);
                matrices.translate(-0.9 * (double) l, -0.45, -0.5F);
                if (Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.BUTTONS)) {
                    matrices.translate(0.2 * (double) l, -0.15, -0.2);
                }
                if (Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.PRESSURE_PLATES)) {
                    matrices.translate(0.0F, 0.1, 0.0F);
                }

                if (item.is(Items.SLIME_BLOCK) || item.is(Items.HONEY_BLOCK)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.FLOWERS)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.LEAVES)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.SAPLINGS)
                        || Block.byItem(item.getItem()).defaultBlockState().is(BlockTags.SWORD_EFFICIENT)) {
                    this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                    if ((player.getDeltaMovement().length() > 0.09 && player.onGround() || player.isSwimming()
                            || player.isVisuallyCrawling() || player.onClimbable() && !player.onGround())
                            && this.minecraft.options.bobView().get()) {
                        this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getDeltaMovement().length() * tt);
                    }

                    matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                }

                BlockState blockState = blockItem.getBlock().defaultBlockState();
                if ((float) player.tickCount - this.hmi$prevAge >= 100.0F) {
                    this.hmi$repPower = !this.hmi$repPower;
                    this.hmi$prevAge = player.tickCount;
                }

                if (blockItem.getBlock() == Blocks.REPEATER && this.hmi$repPower) blockState = blockState.setValue(RepeaterBlock.POWERED, true);
                if (blockItem.getBlock() == Blocks.COMPARATOR && this.hmi$repPower) blockState = blockState.setValue(ComparatorBlock.POWERED, true);
                if (blockItem.getBlock() == Blocks.REDSTONE_TORCH && player.isUnderWater()) blockState = blockState.setValue(RedstoneTorchBlock.LIT, false);
                if ((blockItem.getBlock() == Blocks.CAMPFIRE || blockItem.getBlock() == Blocks.SOUL_CAMPFIRE) && player.isUnderWater()) {
                    blockState = blockState.setValue(CampfireBlock.LIT, false);
                }

                if (item.is(ItemTags.BEDS)) {
                    if (isMainHand) matrices.translate(0.9, 0.0F, 0.8);
                    matrices.rotate(Axis.YP.rotationDegrees(90 * l));
                }

                this.hmi$blockModelResolver.update(this.hmi$blockRenderState, blockState, BlockDisplayContext.create());
                this.hmi$blockRenderState.submit(matrices, vertexConsumers, light, OverlayTexture.NO_OVERLAY, 0);
                matrices.popPose();
            } else {
                if (item.is(ConventionalItemTags.TOOLS) && !item.is(ItemTags.TRIMMABLE_ARMOR)
                        && !item.is(ItemTags.BOOKSHELF_BOOKS) && item.getUseAnimation() != ItemUseAnimation.EAT && item.isEnchantable()
                        || item.getUseAnimation() == ItemUseAnimation.BOW || item.getUseAnimation() == ItemUseAnimation.SPYGLASS
                        || this.hmi$getAttackDamage(item) != 0.0F || item.getUseAnimation() == ItemUseAnimation.BLOCK
                        || item.is(Items.WARPED_FUNGUS_ON_A_STICK) || item.is(Items.CARROT_ON_A_STICK)
                        || item.is(Items.FISHING_ROD) || item.is(Items.SHEARS)) {
                    if (item.is(ItemTags.SWORDS) && !sharpSword) {
                        matrices.rotate(Axis.XP.rotationDegrees(-60.0F * swing));
                        matrices.translate(0.0F, 0.1 * (double) swing, -0.1 * (double) swing);
                    }

                    if (item.is(ItemTags.SHOVELS)) {
                        matrices.rotate(Axis.XP.rotationDegrees(-80.0F * swing_rot));
                        matrices.rotate(Axis.XP.rotationDegrees(30.0F * swing));
                    } else if (item.getUseAnimation() == ItemUseAnimation.SPEAR || item.is(Items.TRIDENT)) {
                        matrices.rotate(Axis.XP.rotationDegrees(-40.0F * swing_rot));
                        matrices.translate(0.0F, 0.1 * (double) swing_rot, -0.1 * (double) swing_rot);
                    } else if (item.getUseAnimation() != ItemUseAnimation.BLOCK) {
                        matrices.rotate(Axis.XP.rotationDegrees(-25.0F * swing));
                        matrices.translate(0.0F, 0.05 * (double) swing, -0.05 * (double) swing);
                    }
                }

                if (!item.is(Items.NETHER_STAR) && (!item.is(Items.END_CRYSTAL) || !config.mb3DCompat.getValue())) {
                    this.hmi$netherCounter = 0.0F;
                } else {
                    this.hmi$netherCounter = (float) ((double) this.hmi$netherCounter + 0.9 * tt);
                    matrices.translate(0.0F, 0.25F + 0.02 * (double) Mth.sin(this.hmi$netherCounter * 0.1F), 0.0F);
                    matrices.rotate(Axis.XP.rotationDegrees(3.0F * Mth.sin(this.hmi$netherCounter * 0.2F)));
                    matrices.scale(1.0F + 0.01F * Mth.sin(this.hmi$netherCounter),
                            1.0F + 0.01F * Mth.sin(this.hmi$netherCounter),
                            1.0F + 0.01F * Mth.sin(this.hmi$netherCounter));
                }

                if (item.is(ItemTags.SWORDS)) {
                    if (config.swordGripFix.getValue()) {
                        matrices.translate(0.0F, 0.08F, 0.02F);
                    }
                    float sx = config.swordX.getValue();
                    float sy = config.swordY.getValue();
                    float sz = config.swordZ.getValue();
                    if (sx != 0.0F || sy != 0.0F || sz != 0.0F) {
                        matrices.translate((double) sx * l, sy, sz);
                    }
                    float sc = config.swordScale.getValue();
                    if (sc != 1.0F) {
                        matrices.scale(sc, sc, sc);
                    }
                }

                if (config.mb3DCompat.getValue()) {
                    if (item.is(ItemTags.SWORDS)) matrices.translate(0.0F, 0.2, 0.0F);

                    if (item.is(Items.FEATHER) || item.is(Items.SLIME_BALL) || item.is(Items.PUFFERFISH)) {
                        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                        if ((player.getDeltaMovement().length() > 0.09 && player.onGround() || player.isSwimming()
                                || player.isVisuallyCrawling() || player.onClimbable() && !player.onGround())
                                && this.minecraft.options.bobView().get()) {
                            this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getDeltaMovement().length() * tt);
                        }

                        matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                    }
                }

                if (item.is(ItemTags.SHOVELS)) {
                    matrices.translate(0.07 * (double) l, 0.0F, 0.05);
                    matrices.rotate(Axis.YP.rotationDegrees(90 * l));
                    matrices.rotate(Axis.XP.rotationDegrees(-15.0F));
                }

                hmi$renderItem(player, item, rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        matrices, vertexConsumers, light, state, isMainHand);
            }
        }

        matrices.popPose();
        matrices.popPose();
        this.hmi$isAttacking = this.minecraft.options.keyAttack.isDown();
    }

    @Unique
    private void hmi$renderItem(AbstractClientPlayer player, ItemStack item, ItemDisplayContext displayContext,
                                PoseStack matrices, SubmitNodeCollector vertexConsumers, int light,
                                FirstPersonHandsAndItemsRenderState state, boolean isMainHand) {
        ItemStackRenderState renderState = isMainHand ? state.mainHandRenderState : state.offHandRenderState;
        this.minecraft.getItemModelResolver().updateForLiving(renderState, item, displayContext, player);
        renderState.submit(matrices, vertexConsumers, light, OverlayTexture.NO_OVERLAY, 0);
    }
}
