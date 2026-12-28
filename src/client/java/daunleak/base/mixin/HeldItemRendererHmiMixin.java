package daunleak.base.mixin;

import daunleak.base.module.impl.render.Hands;
import daunleak.base.module.impl.render.SwingAnimation;
import daunleak.base.module.impl.render.ViewModel;
import daunleak.base.utils.other.Instance;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.block.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.*;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererHmiMixin {

    @Shadow protected abstract void renderArm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Arm arm);

    @Shadow protected abstract void renderArmHoldingItem(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float equipProgress, float swingProgress, Arm arm);

    @Shadow protected abstract void renderMapInOneHand(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float equipProgress, Arm arm, float swingProgress, ItemStack stack);

    @Shadow protected abstract void renderMapInBothHands(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float pitch, float equipProgress, float swingProgress);

    @Shadow protected abstract void applyEquipOffset(MatrixStack matrices, Arm arm, float equipProgress);

    @Shadow protected abstract void applySwingOffset(MatrixStack matrices, Arm arm, float swingProgress);

    @Shadow public abstract void renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext renderMode, MatrixStack matrices, OrderedRenderCommandQueue queue, int light);

    @Shadow private ItemStack mainHand;

    @Shadow @Final private MinecraftClient client;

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
    private void hmi$applyViewModel(MatrixStack matrices, Arm arm, ItemStack item) {
        ViewModel viewModel = Instance.get(ViewModel.class);

        if (viewModel != null
                && viewModel.isEnabled()
                && !item.contains(DataComponentTypes.MAP_ID)) {
            viewModel.applyHandPosition(matrices, arm);
        }
    }

    @Unique
    private void hmi$applyTransforms(MatrixStack matrices, Arm arm, ItemStack item, SwingAnimation config) {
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
        return item.isOf(Items.PLAYER_HEAD);
    }

    @Unique
    private boolean hmi$isThrowableItem(ItemStack item) {
        return item.isOf(Items.EXPERIENCE_BOTTLE)
                || item.isOf(Items.SPLASH_POTION)
                || item.isOf(Items.LINGERING_POTION)
                || item.isOf(Items.ENDER_PEARL)
                || item.isOf(Items.ENDER_EYE)
                || item.isOf(Items.EGG)
                || item.isOf(Items.SNOWBALL)
                || item.isOf(Items.WIND_CHARGE);
    }

    @Unique
    private boolean hmi$isSimpleBlockModel(ItemStack item) {
        if (!(item.getItem() instanceof BlockItem blockItem)) return false;
        if (hmi$isCustomTextureHead(item)) return false;
        if (item.contains(DataComponentTypes.CUSTOM_MODEL_DATA) || item.contains(DataComponentTypes.ITEM_MODEL)) return false;
        if (item.isIn(ConventionalItemTags.BUCKETS) || item.getUseAction() == UseAction.EAT) return false;
        if (item.isIn(ItemTags.BANNERS) || item.isIn(ItemTags.BEDS) || item.isIn(ItemTags.DOORS)) return false;
        if (item.isOf(Items.STRING) || item.isOf(Items.REDSTONE) || item.isOf(Items.LEVER) || item.isOf(Items.TRIPWIRE_HOOK)) return false;
        if (item.isOf(Items.CHEST) || item.isOf(Items.TRAPPED_CHEST) || item.isOf(Items.ENDER_CHEST) || item.isOf(Items.CONDUIT) || item.isOf(Items.DECORATED_POT)) return false;

        Block block = blockItem.getBlock();
        if (block instanceof ChestBlock || block instanceof ShulkerBoxBlock || block instanceof SkullBlock || block instanceof BedBlock || block instanceof BannerBlock) return false;

        BlockState blockState = block.getDefaultState();
        if (blockState.getRenderType() != BlockRenderType.MODEL) return false;
        if (blockState.isIn(ConventionalBlockTags.GLASS_PANES) || blockState.isIn(BlockTags.RAILS) || blockState.isIn(BlockTags.CLIMBABLE) || blockState.isIn(BlockTags.COMBINATION_STEP_SOUND_BLOCKS)) return false;

        return true;
    }

    @Unique
    private float hmi$getAttackDamage(ItemStack stack) {
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 0.0F;
        float totalDamage = 0.0F;
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().matches(EntityAttributes.ATTACK_DAMAGE)) {
                totalDamage += (float) entry.modifier().value();
            }
        }
        return totalDamage;
    }

    @Unique
    private void hmi$altSwing(MatrixStack matrices, Arm arm, float swingProgress) {
        int i = arm == Arm.RIGHT ? 1 : -1;
        float f = MathHelper.sin(swingProgress * (float) Math.PI);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * 0.0F)));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void hmi$onRenderFirstPersonItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                             float swingProgress, ItemStack item, float equipProgress,
                                             MatrixStack matrices, OrderedRenderCommandQueue vertexConsumers, int light,
                                             CallbackInfo ci) {
        if (!SwingAnimation.isCustomHandsActive()) return;

        SwingAnimation swings = SwingAnimation.getInstance();

        boolean isMainHand = (hand == Hand.MAIN_HAND);
        if (!isMainHand && item.isEmpty()) {
            ci.cancel();
            return;
        }
        Arm arm = isMainHand ? player.getMainArm() : player.getMainArm().getOpposite();

        if (swings.swapHands.getValue()) {
            arm = arm.getOpposite();
        }

        hmi$renderCustomFirstPersonItem(player, tickDelta, pitch, hand, arm, swingProgress, item,
                equipProgress, matrices, vertexConsumers, light);

        ci.cancel();
    }

    @Unique
    private void hmi$renderCustomFirstPersonItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                                 Arm arm, float swingProgress, ItemStack item,
                                                 float equipProgress, MatrixStack matrices,
                                                 OrderedRenderCommandQueue vertexConsumers, int light) {
        SwingAnimation config = SwingAnimation.getInstance();
        if (config == null) return;

        boolean isUsingSpyglass = player.isUsingItem() && player.getActiveItem().isOf(Items.SPYGLASS);
        if (isUsingSpyglass) return;

        boolean isMainHand = (hand == Hand.MAIN_HAND);
        boolean rightArm = (arm == Arm.RIGHT);
        int l = rightArm ? 1 : -1;
        float sideFactor = rightArm ? 1.0F : -1.0F;

        float yaw = player.getYaw();
        double radians = Math.toRadians(yaw);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        Vec3d horizontalVelocity = player.getVelocity();
        double dotProduct = horizontalVelocity.x * forwardX + horizontalVelocity.z * forwardZ;
        double crossProduct = horizontalVelocity.x * forwardZ - horizontalVelocity.z * forwardX;

        float al = (player.getPitch() != 0.0F) ? (90.0F / player.getPitch() / 10.0F) : 1.0F;
        al = MathHelper.clamp(al, 0.0F, 1.0F);
        if (al <= 0.0F) al = 1.0F;

        matrices.push();
        matrices.push();

        hmi$applyTransforms(matrices, arm, item, config);

        double tt = (1.0 / Math.max(this.client.getCurrentFps(), 1)) * 30.0;
        float smoothness = config.getSmoothness();
        float hmiProgress = (float) Math.pow(MathHelper.clamp(swingProgress, 0.0F, 1.0F), smoothness);
        float swing_rot = (double) hmiProgress < 0.6
                ? MathHelper.sin(MathHelper.clamp(hmiProgress, 0.0F, 0.12506F) * 12.56F)
                : MathHelper.sin(MathHelper.clamp(hmiProgress, 0.62532F, 0.75038F) * 12.56F);
        float swing = MathHelper.sin(hmiProgress * (float) Math.PI);
        swing = hmi$easeInOutBack(swing);
        boolean sharpSword = item.isIn(ItemTags.SWORDS) && config.isSharpAnimation();


        if (this.client.options.attackKey.isPressed() && !this.hmi$isAttacking && swingProgress == 0.0F) {
            this.hmi$left = !this.hmi$left;
        }

        // Swings and weapon movement
        if (!item.isEmpty() && item.getUseAction() != UseAction.CROSSBOW && item.getUseAction() != UseAction.SPEAR && item.getUseAction() != UseAction.BLOCK) {
            if ((this.hmi$left || item.isIn(ItemTags.SWORDS) || item.isIn(ItemTags.AXES)) && !item.isIn(ItemTags.SHOVELS)) {
                if (sharpSword) {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * swing_rot));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0F * swing_rot * sideFactor));
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                } else if (!item.isIn(ItemTags.SWORDS) && !item.isIn(ItemTags.AXES)) {
                    if (item.getUseAction() == UseAction.SPEAR || item.isOf(Items.TRIDENT)) {
                        matrices.translate(0.0F, 0.0F, 0.45 * (double) swing_rot);
                        matrices.translate(-0.25F * (double) sideFactor * (double) swing, -0.35 * (double) swing_rot, -0.6 * (double) swing);
                        matrices.translate(0.0F, 0.1 * (double) swing, 0.0F);
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * swing_rot * sideFactor));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(30.0F * swing_rot * sideFactor));
                    } else if (item.isIn(ConventionalItemTags.TOOLS) && item.getUseAction() != UseAction.BLOCK && !item.isIn(ItemTags.SHOVELS)) {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * swing_rot));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0F * swing_rot * sideFactor));
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                    } else if (item.getUseAction() != UseAction.BLOCK) {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.1 * (double) swing);
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * swing_rot));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10.0F * swing_rot * sideFactor));
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(10.0F * swing * sideFactor));
                    } else {
                        matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.2 * (double) swing);
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-10.0F * swing_rot));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10.0F * swing_rot * sideFactor));
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(20.0F * swing));
                    }
                } else {
                    matrices.translate(0.8 * (double) sideFactor * (double) swing_rot, 0.3 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * swing_rot * sideFactor));
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-20.0F * swing_rot));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-70.0F * swing_rot * sideFactor));
                    if (item.isIn(ItemTags.SWORDS)) {
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                    } else {
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(30.0F * swing));
                    }
                }
            } else if (!item.isIn(ItemTags.SHOVELS)) {
                if (sharpSword || item.isIn(ItemTags.SWORDS)
                        || (item.isIn(ConventionalItemTags.TOOLS) && !item.isIn(ItemTags.SHOVELS))) {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.5F * (double) swing);
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * swing_rot));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0F * swing_rot * sideFactor));
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                } else {
                    matrices.translate(0.1 * (double) sideFactor * (double) swing_rot, 0.1 * (double) swing_rot, -0.1 * (double) swing);
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * swing_rot));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10.0F * swing_rot * sideFactor));
                    matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * swing));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(10.0F * swing * sideFactor));
                }
            } else {
                matrices.translate(0.0F, 0.15 * (double) swing_rot, -0.25F * (double) swing_rot);
                matrices.translate(0.0F, 0.0F, -0.2 * (double) swing);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * swing_rot));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-35.0F * swing_rot));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F * swing));
            }
        } else if (Block.getBlockFromItem(item.getItem()) != Blocks.AIR
                && (!item.isIn(ConventionalItemTags.TOOLS) || item.isIn(ItemTags.TRIMMABLE_ARMOR)
                || item.isIn(ItemTags.BOOKSHELF_BOOKS) || item.getUseAction() == UseAction.EAT || !item.isEnchantable())
                && item.getUseAction() != UseAction.BOW && item.getUseAction() != UseAction.SPYGLASS
                && this.hmi$getAttackDamage(item) == 0.0F && item.getUseAction() != UseAction.BLOCK
                && !item.isOf(Items.WARPED_FUNGUS_ON_A_STICK) && !item.isOf(Items.CARROT_ON_A_STICK)
                && !item.isOf(Items.FISHING_ROD) && !item.isOf(Items.SHEARS)) {
            swingProgress = (float) ((double) swingProgress * 1.2);
            if (swingProgress > 1.0F) swingProgress = 0.0F;
        } else if (!item.isIn(ItemTags.SHOVELS)) {
            swingProgress = swingProgress * 1.5F;
            if (swingProgress > 1.0F) swingProgress = 0.0F;
        }

        if (player.getVelocity().length() >= 0.08) {
            this.hmi$crawlCount = (float) ((double) this.hmi$crawlCount + 0.1 * player.getVelocity().length() * 2.0 * tt);
            this.hmi$directionalCrawlCount = (float) ((double) this.hmi$directionalCrawlCount + 0.1 * dotProduct * 4.0 * tt);
            this.hmi$directionalCrawlCount = (float) ((double) this.hmi$directionalCrawlCount
                    + (dotProduct > 0.0 ? 0.1 * Math.abs(crossProduct) * 4.0 * tt : 0.1 * Math.abs(crossProduct) * -1.0 * 4.0 * tt));
        }

        if (player.getVelocity().getY() > 0.0) this.hmi$climbCount = (float) ((double) this.hmi$climbCount + 0.1 * tt);
        if (player.getVelocity().getY() < 0.0) this.hmi$climbCount = (float) ((double) this.hmi$climbCount - 0.1 * tt);

        if ((player.isCrawling() && config.climbAndCrawl.getValue()
                || player.isClimbing() && !player.isOnGround() && Math.abs(player.getVelocity().getY()) > 0.0 && config.climbAndCrawl.getValue())
                && !player.isUsingItem() && swingProgress == 0.0F) {
            this.hmi$clCount = (float) ((double) this.hmi$clCount + 0.1 * tt);
            if (this.hmi$clCount > 1.0F) this.hmi$clCount = 1.0F;
            if (!item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN)) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-20.0F * this.hmi$clCount));
            }
        } else {
            this.hmi$clCount = (float) ((double) this.hmi$clCount * Math.pow(0.88, tt));
        }

        if (swingProgress == 0.0F) {
            matrices.translate(isMainHand ? player.getPitch() / 650.0F * this.hmi$clCount * -1.0F : player.getPitch() / 650.0F * this.hmi$clCount, 0.0F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(player.getPitch() * this.hmi$clCount));
        }

        if (!item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN)) {
            matrices.translate(0.0F, 0.0F, player.getPitch() / 120.0F * this.hmi$clCount);
        } else if (swingProgress == 0.0F) {
            matrices.translate(0.0F, 0.0F, player.getPitch() / 80.0F * this.hmi$clCount);
        }

        if (player.isClimbing() && config.climbAndCrawl.getValue() && !player.isOnGround()
                && !item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN) && !player.isUsingItem()) {
            matrices.translate(0.0F, 0.1, -0.2);
        }

        if ((player.isTouchingWater() || player.isInLava()) && !player.isSwimming() && !player.isSubmergedInWater()) {
            this.hmi$inWaterCounter = (float) ((double) this.hmi$inWaterCounter + 0.1 * tt);
            if (this.hmi$inWaterCounter >= 1.0F) this.hmi$inWaterCounter = 1.0F;
        } else {
            this.hmi$inWaterCounter = (float) ((double) this.hmi$inWaterCounter * Math.pow(0.88, tt));
        }

        if (player.getFreezingScale() > 0.1F) {
            this.hmi$freezeCounter = (float) ((double) this.hmi$freezeCounter + 0.1 * tt);
        } else {
            this.hmi$freezeCounter = (float) ((double) this.hmi$freezeCounter * Math.pow(0.88, tt));
        }

        matrices.translate(0.0F, 0.02 * (double) this.hmi$inWaterCounter, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(8.0F * sideFactor * this.hmi$inWaterCounter));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(0.3F * MathHelper.sin(this.hmi$freezeCounter * 5.0F)));

        if (player.getVelocity().getY() < -0.85 && item.isOf(Items.MACE) && player.getMainHandStack() == item) {
            this.hmi$fallCounter = (float) ((double) this.hmi$fallCounter + 0.1 * tt);
            if (this.hmi$fallCounter >= 1.0F) this.hmi$fallCounter = 1.0F;
        } else {
            this.hmi$fallCounter = (float) ((double) this.hmi$fallCounter * Math.pow(0.88, tt));
        }

        if (isMainHand) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45.0F * this.hmi$fallCounter));
            matrices.translate(0.0F, -0.2 * (double) this.hmi$fallCounter, 0.0F);
        }

        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY + player.getVelocity().getY() * 0.015 * tt);
        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY - (0.1F * this.hmi$vertAngleY) * tt);
        this.hmi$vertAngleY = (float) ((double) this.hmi$vertAngleY * Math.pow(0.88, tt));
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + player.getVelocity().getY() * 0.015 * tt);
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime - (0.1F * this.hmi$vertAngleYSlime) * tt);
        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime * Math.pow(0.88, tt));
        this.hmi$vertAngleYSlime = (float) ((double) this.hmi$vertAngleYSlime + (double) this.hmi$vertVelocityYSlime * tt);
        matrices.translate(0.0F, this.hmi$vertAngleY * -1.0F, 0.0F);
        matrices.translate(0.0F, Math.sin((double) player.age * 0.1) * 0.007 * (double) sideFactor, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(0.15F * MathHelper.sin((float) player.age * 0.15F) * sideFactor));

        if ((!item.isEmpty() && item.getUseAction() != UseAction.CROSSBOW && item.getUseAction() != UseAction.SPEAR && item.getUseAction() != UseAction.BLOCK) || player.isCrawling() || player.isClimbing() && !player.isOnGround() || player.isSwimming()) {
            matrices.translate(0.0F, -0.1, 0.1);
        }

        if (item.isOf(Items.LANTERN) || item.isOf(Items.SOUL_LANTERN) || item.isIn(ItemTags.HANGING_SIGNS)) {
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
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (isMainHand ? smoothRotation : -smoothRotation)));
            matrices.translate(0.0F, 0.0F, smoothRotation * 0.2);
            double k = this.hmi$crawlCount * 2.0F;
            double a = Math.cos(k);
            double b = a;
            if (a <= 0.0) b = a * 0.5;

            matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees((float) (isMainHand ? b * 30.0 : b * 30.0 * -1.0)));
            matrices.translate(0.0F, 0.0F, a * 0.2);
            this.hmi$previousRotation = smoothRotation;
        }

        // Climbing and crawling
        if ((player.isClimbing() && !player.isOnGround() || player.isCrawling() && swingProgress == 0.0F) && !player.isUsingItem()) {
            double s = this.hmi$climbCount;
            float a = MathHelper.cos((float) s * 2.0F);
            if (player.isClimbing()) {
                if (!item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN)) {
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(20.0F * a * sideFactor));
                } else {
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(1.0F * a * sideFactor));
                }
            }

            if (player.isCrawling() && !player.isUsingItem() && swingProgress == 0.0F) {
                float crawlProgress = MathHelper.sin(this.hmi$directionalCrawlCount * 4.0F * this.hmi$mouseHolding);
                float upAndDown = MathHelper.cos(this.hmi$directionalCrawlCount * 4.0F * this.hmi$mouseHolding);
                if (item.isOf(Items.LANTERN) || item.isOf(Items.SOUL_LANTERN)) {
                    crawlProgress *= 0.14F;
                    upAndDown *= 0.14F;
                }

                matrices.translate(0.2 * (double) crawlProgress, 0.3 * (double) crawlProgress * (double) sideFactor,
                        -0.2 * (double) crawlProgress * (double) sideFactor * (double) al);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(25.0F * crawlProgress));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.clamp(20.0F * upAndDown * sideFactor, 0.0F, 20.0F)));
            }
        }

        // ================= Item and Hand rendering by type =================
        if (item.isEmpty()) {
            if (!player.isInvisible()) {
                if ((player.isOnGround() || !player.isClimbing()) && !player.isSwimming() && !player.isCrawling()) {
                    matrices.translate(0.0F, 0.2 * (double) swing_rot, 0.15 * (double) swing_rot);
                    matrices.translate(0.1 * (double) sideFactor * (double) swing, 0.15 * (double) swing, -0.45 * (double) swing);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35.0F * swing * sideFactor));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F * swing));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-10.0F * swing_rot * sideFactor));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10.0F * swing_rot));
                    renderArmHoldingItem(matrices, vertexConsumers, light, 0.0F, 0.0F, arm);
                } else {
                    matrices.translate(1.0F * sideFactor, 0.0F - (double) equipProgress * 0.3, 0.3);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F * sideFactor));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40.0F * sideFactor));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F));
                    this.hmi$altSwing(matrices, arm, swingProgress);
                    matrices.scale(0.9F, 0.9F, 0.9F);
                    renderArmHoldingItem(matrices, vertexConsumers, light, 0.0F, 0.0F, arm);
                }
            }
        } else if (item.contains(DataComponentTypes.MAP_ID)) {
            if (isMainHand && this.mainHand.isEmpty()) {
                matrices.translate(0.0F, 0.1, 0.0F);
                renderMapInBothHands(matrices, vertexConsumers, light, pitch, equipProgress, swingProgress);
            } else {
                matrices.translate(isMainHand ? -0.1 : 0.1, 0.1, 0.0F);
                renderMapInOneHand(matrices, vertexConsumers, light, equipProgress, arm, swingProgress, item);
            }
        } else if (item.getUseAction() == UseAction.CROSSBOW) {
            matrices.push();
            boolean charged = CrossbowItem.isCharged(item);
            if (player.isUsingItem() && player.getItemUseTimeLeft() > 0 && player.getActiveHand() == hand) {
                applyEquipOffset(matrices, arm, equipProgress);
                matrices.translate((float) l * -0.4785682F, -0.094387F, 0.05731531F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-11.935F));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) l * 65.3F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) l * -9.785F));
                float f = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                float g = f / (float) CrossbowItem.getPullTime(item, player);
                if (g > 1.0F) g = 1.0F;

                if (g > 0.1F) {
                    float h = MathHelper.sin((f - 0.1F) * 1.3F);
                    float j = g - 0.1F;
                    float k = h * j;
                    matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                }

                matrices.translate(g * 0.0F, g * 0.0F, g * 0.04F);
                matrices.scale(1.0F, 1.0F, 1.0F + g * 0.2F);
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees((float) l * 45.0F));
            } else {
                applyEquipOffset(matrices, arm, equipProgress);
                applySwingOffset(matrices, arm, swingProgress);
                if (charged && swingProgress < 0.001F && isMainHand) {
                    matrices.translate((float) l * -0.641864F, 0.0F, 0.0F);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) l * 10.0F));
                }
            }

            renderItem(player, item, rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    matrices, vertexConsumers, light);
            matrices.pop();

            if (player.isUsingItem() && player.getItemUseTimeLeft() > 0 && player.getActiveHand() == hand) {
                float f = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                float g = f / (float) CrossbowItem.getPullTime(item, player);
                if (g > 1.0F) g = 1.0F;

                if (g > 0.1F) {
                    float h = MathHelper.sin((f - 0.1F) * 1.3F);
                    float j = g - 0.1F;
                    float k = h * j;
                    matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                }

                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees((double) g <= 0.2 ? 75.0F * g * 5.0F * (float) l : (float) (75 * l)));
                matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(10.0F * g * 1.5F));
                matrices.translate(-0.37 * (double) l, 0.0F, 0.6);
                matrices.translate(0.15 * (double) g * (double) l, 0.0F, 0.0F);
                renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm.getOpposite());
            }
        } else {
            // General items (Swords, Tools, Shields, Bows, Tridents, Throwables, Food, Blocks)
            boolean isUsingCurrentItem = player.isUsingItem() && player.getItemUseTimeLeft() > 0 && player.getActiveHand() == hand;

            if (isUsingCurrentItem) {
                switch (item.getUseAction()) {
                    case NONE -> {
                        applyEquipOffset(matrices, arm, equipProgress);
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                    }
                    case EAT, DRINK -> {
                        float u = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                        float y = u / 5.0F;
                        if (y > 1.0F) y = 1.0F;
                        float q = MathHelper.sin(u / 2.0F * (float) Math.PI) / 10.0F;
                        matrices.translate(1 * l, 0.1, 0.3);
                        matrices.translate(0.2 * (double) l * (double) y, -0.7 * (double) y, -0.2 * (double) y);
                        matrices.translate(0.0F, -0.2 * (double) q, -0.2 * (double) q);
                        matrices.translate(0.0F, 0.1 * (double) hmi$easeInOutBack(MathHelper.sin(y * (float) Math.PI)), 0.0F);
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45 * l));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40 * l));
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F));
                        this.hmi$altSwing(matrices, arm, swingProgress);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F * y * (float) l));
                        renderArmHoldingItem(matrices, vertexConsumers, light, 0.0F, swingProgress, arm);
                    }
                    case BOW -> {
                        float m1 = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                        float f1 = MathHelper.clamp(m1 / 20.0F, 0.0F, 1.0F);

                        // Holding arm
                        matrices.push();
                        matrices.translate(sideFactor * 0.15F, 0.0F, (double) f1 * 0.15F);
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                        matrices.pop();

                        // String pulling arm (opposite)
                        matrices.push();
                        matrices.translate(sideFactor * 0.5F, -0.45F, 0.1F);
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(17.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-17.0F * sideFactor));
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(57.0F * sideFactor));
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm.getOpposite());
                        matrices.pop();

                        // Bow item transforms
                        matrices.translate(0.8 * (double) l, 0.0F - equipProgress * 0.3F, -0.1);
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(75.0F));
                        matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(-15 * l));
                        if (config.mb3DCompat.getValue()) {
                            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(10 * l));
                        }
                    }
                    case BLOCK -> {
                        // Shield blocking pose
                        matrices.translate((float) l * -0.2F, 0.12F, 0.15F);
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-15.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) l * 25.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) l * -10.0F));
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                    }
                    case SPEAR -> {
                        // Trident / Spear aiming pose
                        float f = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                        float g = MathHelper.clamp(f / 10.0F, 0.0F, 1.0F);

                        matrices.translate((float) l * -0.35F, 0.45F, 0.15F);
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-45.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) l * 30.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) l * -15.0F));
                        matrices.translate(0.0F, 0.0F, (double) g * 0.2F);
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                    }
                    case BRUSH -> {
                        float f5 = (float) (player.getItemUseTimeLeft() % 10);
                        float g5 = f5 - tickDelta + 1.0F;
                        float h5 = 1.0F - g5 / 10.0F;
                        float n = -15.0F + 75.0F * MathHelper.cos(h5 * 2.0F * (float) Math.PI);
                        float z = (float) item.getMaxUseTime(player) - ((float) player.getItemUseTimeLeft() - tickDelta + 1.0F);
                        float x = MathHelper.clamp(z / 4.0F, 0.0F, 1.0F);

                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (25 * l) * x));
                        matrices.translate(0.3F * (float) l * x, 0.3 * (double) x, 0.1 * (double) x);
                        if (x == 1.0F) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(n / 20.0F));

                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                    }
                    case BUNDLE -> {
                        matrices.translate(1 * l, 0.0F - (double) equipProgress * 0.3, 0.3);
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45 * l));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40 * l));
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F));
                        this.hmi$altSwing(matrices, arm, swingProgress);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                        renderArmHoldingItem(matrices, vertexConsumers, light, 0.0F, 0.0F, arm);
                    }
                    default -> {
                        applyEquipOffset(matrices, arm, equipProgress);
                        renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                    }
                }
            } else if (player.isUsingRiptide() && (item.getUseAction() == UseAction.SPEAR || item.isOf(Items.TRIDENT))) {
                // Riptide animation
                this.hmi$riptideCounter = (float) ((double) this.hmi$riptideCounter + 0.15 * tt);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45.0F - this.hmi$riptideCounter * 2.0F));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(25 * l));
                matrices.translate(0.2 * (double) l, 0.0F, 0.75F);
                matrices.translate(0.0F, 0.0F, 0.01 * (double) MathHelper.sin(this.hmi$riptideCounter * 6.28F));
                renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(135.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-65 * l));
                matrices.translate(0.65F * (float) l, -1.0F, -0.6);
            } else {
                // Idle arm pose
                this.hmi$riptideCounter = 0.0F;
                if (!item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN) && !item.isIn(ItemTags.HANGING_SIGNS)) {
                    if (item.getUseAction() == UseAction.BLOCK) matrices.translate(0.0F, -0.2, 0.0F);
                } else {
                    matrices.translate(0.1 * (double) l, 0.0F, -0.1);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10.0F));
                }

                matrices.translate(1 * l, 0.0F - (double) equipProgress * 0.3, 0.3);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45 * l));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40 * l));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F));
                this.hmi$altSwing(matrices, arm, swingProgress);
                matrices.scale(0.9F, 0.9F, 0.9F);
                renderArmHoldingItem(matrices, vertexConsumers, light, 0.0F, 0.0F, arm);
            }

            // General item positioning relative to arm
            matrices.translate(-0.3 * (double) l, 0.65, -0.1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-65 * l));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10.0F));
            if (item.isIn(ItemTags.WOOL_CARPETS)) matrices.translate(0.2 * (double) l, -0.1, 0.0F);

            if (Block.getBlockFromItem(item.getItem()) != Blocks.AIR && item.getUseAction() != UseAction.EAT
                    && !item.isIn(ConventionalItemTags.BUCKETS)) {
                if (item.getName().getString().toLowerCase().contains("torch")) {
                    matrices.scale(1.5F, 1.5F, 1.5F);
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(25 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(5.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75 * l));
                    matrices.translate(0.2 * (double) l, 0.2, 0.05);
                } else if ((item.isOf(Items.STRING) || item.isOf(Items.REDSTONE) || item.isOf(Items.LEVER)
                        || item.isOf(Items.TRIPWIRE_HOOK)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(ConventionalBlockTags.GLASS_PANES)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.RAILS)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.CLIMBABLE)
                        || item.isIn(ItemTags.DOORS))
                        && !Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.LEAVES)
                        && !Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.COMBINATION_STEP_SOUND_BLOCKS)
                        && !Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.BANNERS)) {
                    matrices.translate(0.0F, 0.0F, -0.1);
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(5 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75 * l));
                } else if (!item.isOf(Items.LANTERN) && !item.isOf(Items.SOUL_LANTERN) && !item.isIn(ItemTags.HANGING_SIGNS)) {
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(25 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(5.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75 * l));
                    matrices.translate(0.2 * (double) l, 0.2, 0.05);
                    if (Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.BANNERS)) {
                        matrices.translate(-0.2 * (double) l, 0.0F, 0.0F);
                        matrices.scale(1.1F, 1.1F, 1.1F);
                    }
                } else {
                    float yawDelta = player.getYaw() - player.getHeadYaw();
                    this.hmi$swingVelocityY += yawDelta * 0.015F * (float) tt;
                    this.hmi$swingVelocityY += swingProgress * 2.0F * (float) tt;
                    this.hmi$swingVelocityY -= 0.1F * this.hmi$swingAngleY * (float) tt;
                    this.hmi$swingVelocityX -= 0.1F * this.hmi$swingAngleX * (float) tt;
                    this.hmi$swingVelocityY = (float) ((double) this.hmi$swingVelocityY * Math.pow(0.88, tt));
                    this.hmi$swingVelocityX = (float) ((double) this.hmi$swingVelocityX * Math.pow(0.88, tt));
                    this.hmi$swingAngleY += this.hmi$swingVelocityY * (float) tt;
                    this.hmi$swingAngleX += this.hmi$swingVelocityX * (float) tt;
                    double currentSpeed = player.getVelocity().length();
                    this.hmi$swingVelocityZ = (float) ((double) this.hmi$swingVelocityZ
                            + (isMainHand ? (currentSpeed * -1.0 * 15.0 - (double) this.hmi$swingVelocityZ) * 0.1 * tt
                            : (currentSpeed * 15.0 - (double) this.hmi$swingVelocityZ) * 0.1 * tt));
                    if ((currentSpeed > 0.09 && player.isOnGround() || player.isSwimming()
                            || player.isClimbing() && !player.isOnGround()) && this.client.options.getBobView().getValue()) {
                        boolean randomBoolean = new Random().nextBoolean();
                        this.hmi$swingVelocityY += (float) (randomBoolean ? -5.5 * currentSpeed * tt : 5.5 * currentSpeed * tt);
                    }

                    matrices.translate(0.0F, 0.0F, -0.1);
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees((float) (35 * l) + this.hmi$swingAngleY));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F + this.hmi$swingAngleX));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (75 * l) + this.hmi$swingVelocityZ));
                    if (item.isIn(ItemTags.HANGING_SIGNS)) {
                        matrices.translate(0.0F, -0.1, 0.0F);
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-45 * l));
                    }

                    matrices.translate(0.3 * (double) l, -0.35, 0.0F);
                    matrices.translate(0.0F, 0.0F, 0.1);
                    matrices.scale(1.5F, 1.5F, 1.5F);
                }
            } else {
                // Non-block items
                if (hmi$isThrowableItem(item)) {
                    // Throwables (XP bottle, splash potions, ender pearl, etc.)
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(10 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(20.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(65 * l));
                    matrices.translate(0.05 * (double) l, 0.05, -0.05);
                    matrices.scale(0.95F, 0.95F, 0.95F);
                } else if (item.getUseAction() == UseAction.BLOCK || item.isOf(Items.SHIELD)) {
                    // Shield
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(160 * l));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-60 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-70.0F));
                    matrices.scale(0.75F, 0.75F, 0.75F);
                    matrices.translate(0.15 * (double) l, isMainHand ? 0.35 : 0.45, isMainHand ? -0.15 : -0.1);
                    matrices.translate(0.17 * (double) l, 0.0F, 0.3);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90 * l));
                } else if (item.getUseAction() == UseAction.SPEAR || item.isOf(Items.TRIDENT)) {
                    // Trident / Spear
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(75 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45 * l));
                    matrices.translate(-0.3F * (float) l, 0.0F, 0.0F);
                    matrices.scale(1.2F, 1.2F, 1.2F);
                } else if ((!item.isIn(ConventionalItemTags.TOOLS) || item.isIn(ItemTags.TRIMMABLE_ARMOR)
                        || item.isIn(ItemTags.BOOKSHELF_BOOKS) || item.getUseAction() == UseAction.EAT || !item.isEnchantable())
                        && item.getUseAction() != UseAction.BOW && item.getUseAction() != UseAction.SPYGLASS
                        && this.hmi$getAttackDamage(item) == 0.0F
                        && !item.isOf(Items.WARPED_FUNGUS_ON_A_STICK) && !item.isOf(Items.CARROT_ON_A_STICK)
                        && !item.isOf(Items.FISHING_ROD) && !item.isOf(Items.SHEARS) && !item.isIn(ItemTags.HOES)
                        && !config.mb3DCompat.getValue()) {
                    if (item.getUseAction() == UseAction.BRUSH) {
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(25.0F));
                        matrices.translate(isMainHand ? 0.0F : 0.35, isMainHand ? 0.0F : 0.25F, isMainHand ? 0.0F : 0.37);
                        if (!isMainHand) matrices.scale(0.75F, 0.75F, 0.75F);

                        matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(-75 * l));
                        matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(35.0F));
                        matrices.translate(isMainHand ? -0.05 : 0.85, isMainHand ? 0.0F : 0.05, isMainHand ? 0.08 : -0.2);
                    } else {
                        matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(5 * l));
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F));
                        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75 * l));
                        matrices.translate(0.0F, -0.05, -0.1);
                        matrices.scale(0.7F, 0.7F, 0.7F);
                    }

                    if (item.isOf(Items.FEATHER) || item.isOf(Items.SLIME_BALL) || item.isOf(Items.PUFFERFISH)) {
                        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                        if ((player.getVelocity().length() > 0.09 && player.isOnGround() || player.isSwimming()
                                || player.isCrawling() || player.isClimbing() && !player.isOnGround())
                                && this.client.options.getBobView().getValue()) {
                            this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getVelocity().length() * tt);
                        }

                        matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                    }
                } else {
                    // Standard weapons & tools (swords, pickaxes, axes, shovels, bows)
                    matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(75 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(70.0F));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45 * l));
                    matrices.scale(1.2F, 1.2F, 1.2F);

                    if (item.getUseAction() == UseAction.BOW && !player.isUsingItem()) {
                        matrices.translate(-0.1 * (double) l, -0.2, 0.0F);
                    }

                    if (item.isOf(Items.MACE)) {
                        if (config.mb3DCompat.getValue()) {
                            matrices.translate(-0.08, 0.17, 0.0F);
                            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(40.0F));
                        }

                        matrices.translate(0.1 * (double) l, 0.0F, 0.0F);
                        matrices.scale(0.9F, 0.9F, 0.9F);
                    }
                }
            }

            if (hmi$isSimpleBlockModel(item)) {
                BlockItem blockItem = (BlockItem) item.getItem();
                BlockRenderManager blockRenderManager = this.client.getBlockRenderManager();
                matrices.push();
                if (!rightArm) matrices.translate(-0.4F, 0.0F, 0.0F);

                matrices.scale(0.4F, 0.4F, 0.4F);
                matrices.translate(-0.9 * (double) l, -0.45, -0.5F);
                if (Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.BUTTONS)) {
                    matrices.translate(0.2 * (double) l, -0.15, -0.2);
                }
                if (Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.PRESSURE_PLATES)) {
                    matrices.translate(0.0F, 0.1, 0.0F);
                }

                if (item.isOf(Items.SLIME_BLOCK) || item.isOf(Items.HONEY_BLOCK)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.FLOWERS)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.LEAVES)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.SAPLINGS)
                        || Block.getBlockFromItem(item.getItem()).getDefaultState().isIn(BlockTags.SWORD_EFFICIENT)) {
                    this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                    if ((player.getVelocity().length() > 0.09 && player.isOnGround() || player.isSwimming()
                            || player.isCrawling() || player.isClimbing() && !player.isOnGround())
                            && this.client.options.getBobView().getValue()) {
                        this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getVelocity().length() * tt);
                    }

                    matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                }

                BlockState blockState = blockItem.getBlock().getDefaultState();
                if ((float) player.age - this.hmi$prevAge >= 100.0F) {
                    this.hmi$repPower = !this.hmi$repPower;
                    this.hmi$prevAge = player.age;
                }

                if (blockItem.getBlock() == Blocks.REPEATER && this.hmi$repPower) blockState = blockState.with(RepeaterBlock.POWERED, true);
                if (blockItem.getBlock() == Blocks.COMPARATOR && this.hmi$repPower) blockState = blockState.with(ComparatorBlock.POWERED, true);
                if (blockItem.getBlock() == Blocks.REDSTONE_TORCH && player.isSubmergedInWater()) blockState = blockState.with(RedstoneTorchBlock.LIT, false);
                if ((blockItem.getBlock() == Blocks.CAMPFIRE || blockItem.getBlock() == Blocks.SOUL_CAMPFIRE) && player.isSubmergedInWater()) {
                    blockState = blockState.with(CampfireBlock.LIT, false);
                }

                if (item.isIn(ItemTags.BEDS)) {
                    if (isMainHand) matrices.translate(0.9, 0.0F, 0.8);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90 * l));
                }

                blockRenderManager.renderBlockAsEntity(blockState, matrices, this.client.getBufferBuilders().getEntityVertexConsumers(), light, OverlayTexture.DEFAULT_UV);
                matrices.pop();
            } else {
                if (item.isIn(ConventionalItemTags.TOOLS) && !item.isIn(ItemTags.TRIMMABLE_ARMOR)
                        && !item.isIn(ItemTags.BOOKSHELF_BOOKS) && item.getUseAction() != UseAction.EAT && item.isEnchantable()
                        || item.getUseAction() == UseAction.BOW || item.getUseAction() == UseAction.SPYGLASS
                        || this.hmi$getAttackDamage(item) != 0.0F || item.getUseAction() == UseAction.BLOCK
                        || item.isOf(Items.WARPED_FUNGUS_ON_A_STICK) || item.isOf(Items.CARROT_ON_A_STICK)
                        || item.isOf(Items.FISHING_ROD) || item.isOf(Items.SHEARS)) {
                    if (item.isIn(ItemTags.SWORDS) && !sharpSword) {
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F * swing));
                        matrices.translate(0.0F, 0.1 * (double) swing, -0.1 * (double) swing);
                    }

                    if (item.isIn(ItemTags.SHOVELS)) {
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F * swing_rot));
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F * swing));
                    } else if (item.getUseAction() == UseAction.SPEAR || item.isOf(Items.TRIDENT)) {
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-40.0F * swing_rot));
                        matrices.translate(0.0F, 0.1 * (double) swing_rot, -0.1 * (double) swing_rot);
                    } else if (item.getUseAction() != UseAction.BLOCK) {
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-25.0F * swing));
                        matrices.translate(0.0F, 0.05 * (double) swing, -0.05 * (double) swing);
                    }
                }

                if (!item.isOf(Items.NETHER_STAR) && (!item.isOf(Items.END_CRYSTAL) || !config.mb3DCompat.getValue())) {
                    this.hmi$netherCounter = 0.0F;
                } else {
                    this.hmi$netherCounter = (float) ((double) this.hmi$netherCounter + 0.9 * tt);
                    matrices.translate(0.0F, 0.25F + 0.02 * (double) MathHelper.sin(this.hmi$netherCounter * 0.1F), 0.0F);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(3.0F * MathHelper.sin(this.hmi$netherCounter * 0.2F)));
                    matrices.scale(1.0F + 0.01F * MathHelper.sin(this.hmi$netherCounter),
                            1.0F + 0.01F * MathHelper.sin(this.hmi$netherCounter),
                            1.0F + 0.01F * MathHelper.sin(this.hmi$netherCounter));
                }

                if (item.isIn(ItemTags.SWORDS)) {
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
                    if (item.isIn(ItemTags.SWORDS)) matrices.translate(0.0F, 0.2, 0.0F);

                    if (item.isOf(Items.FEATHER) || item.isOf(Items.SLIME_BALL) || item.isOf(Items.PUFFERFISH)) {
                        this.hmi$vertVelocityYSlime = (float) ((double) this.hmi$vertVelocityYSlime + (double) swingProgress * 0.03 * tt);
                        if ((player.getVelocity().length() > 0.09 && player.isOnGround() || player.isSwimming()
                                || player.isCrawling() || player.isClimbing() && !player.isOnGround())
                                && this.client.options.getBobView().getValue()) {
                            this.hmi$vertVelocityYSlime += (float) (-0.05 * player.getVelocity().length() * tt);
                        }

                        matrices.scale(1.0F, 1.0F + this.hmi$vertAngleYSlime * -2.0F, 1.0F);
                    }
                }

                if (item.isIn(ItemTags.SHOVELS)) {
                    matrices.translate(0.07 * (double) l, 0.0F, 0.05);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90 * l));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-15.0F));
                }

                renderItem(player, item, rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        matrices, vertexConsumers, light);
            }
        }

        matrices.pop();
        matrices.pop();
        this.hmi$isAttacking = this.client.options.attackKey.isPressed();
    }
}
