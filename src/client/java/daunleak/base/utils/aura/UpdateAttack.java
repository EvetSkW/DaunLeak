package daunleak.base.utils.aura;

import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.annotation.IMinecraft;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.security.SecureRandom;

@UtilityClass
public class UpdateAttack implements IMinecraft {

    private static final SecureRandom secureRandom = new SecureRandom();
    private static final Minecraft mc = Minecraft.getInstance();
    public static long hitCounterCPSBypass;

    public static void hitCounterCPSBypassNext() {
        ++hitCounterCPSBypass;
    }

    public static void hitCounterCPSBypassReset() {
        hitCounterCPSBypass = 0;
    }

    public static boolean cpsBypassTrigger() {
        return hitCounterCPSBypass % 7 == 3;
    }

    public static Player getSelf() {
        return mc.player;
    }

    public static Level getWorld() {
        return mc.level;
    }

    public static float applyGaussianJitter(float rotation) {
        final float strength = .2F;
        return (float) (rotation + (secureRandom.nextGaussian() * strength * 2.F - strength));
    }

    public static boolean randomBoolean(int chance010) {
        return secureRandom.nextInt(chance010 + 1) >= 1 * (1.F / Math.max(chance010, 1.F));
    }

    public static boolean randomBoolean() {
        return secureRandom.nextInt(2) == 1;
    }

    public static float randomFloat(float min, float max) {
        return secureRandom.nextFloat(min, max);
    }

    public static float randomFloat() {
        return randomFloat(.0F, 1.F);
    }

    public static int randomInt1PosibleOrNot() {
        return randomBoolean() ? 1 : -1;
    }

    public static int getAxeSlot() {
        if (mc.player == null)
            return -1;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(ItemTags.AXES)) {
                return i;
            }
        }
        return -1;
    }

    public static Runnable[] hitShieldBreakTaskForUse(LivingEntity livingIn, boolean enabled) {
        final Runnable[] pre$post = new Runnable[] { () -> {
        }, () -> {
        } };

        if (!enabled || mc.player == null)
            return pre$post;

        if (livingIn instanceof Player player) {

            if (!player.isBlocking())
                return pre$post;

            final ItemStack main = player.getMainHandItem();
            final ItemStack off = player.getOffhandItem();
            final Item mainItem = main.isEmpty() ? null : main.getItem();
            final Item offItem = off.isEmpty() ? null : off.getItem();

            if (mainItem == Items.SHIELD || offItem == Items.SHIELD) {
                final int axeSlot = getAxeSlot();
                final int handSlot = mc.player.getInventory().getSelectedSlot();

                if (axeSlot != -1 && axeSlot != handSlot) {

                    pre$post[0] = () -> {
                        if (mc.getConnection() != null) {
                            mc.getConnection().send(new ServerboundSetCarriedItemPacket(axeSlot));
                        }
                    };

                    pre$post[1] = () -> {
                        if (mc.getConnection() != null) {
                            mc.getConnection().send(new ServerboundSetCarriedItemPacket(handSlot));
                        }
                    };
                }
            }
        }

        return pre$post;
    }

    public static Runnable[] resetShieldSilentTaskForUse(boolean enabled) {
        final Runnable[] pre$post = new Runnable[] { () -> {
        }, () -> {
        } };
        if (!enabled || mc.player == null)
            return pre$post;

        if (mc.player.isBlocking()) {
            InteractionHand active = mc.player.getUsedItemHand();

            if (active == null)
                return pre$post;

            pre$post[0] = () -> mc.getConnection().send(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));

            pre$post[1] = () -> mc.getConnection()
                    .send(new ServerboundUseItemPacket(active, 0, mc.player.getYRot(), mc.player.getXRot()));
        }
        return pre$post;
    }

    public static Runnable[] skipSilentSprintingTaskForUse(boolean enabled) {
        final Runnable[] pre$post = new Runnable[] { () -> {
        }, () -> {
        } };
        if (!enabled || mc.player == null)
            return pre$post;

        if (mc.player.isSprinting() && !mc.player.onGround()  && !AttackUtility.hasMovementRestrictions()) {
            pre$post[0] = () -> {

                if(AttackAura.get().typeSprint.is("Silent")) {
                    mc.options.keySprint.setDown(false);

                } else {
                    mc.options.keySprint.setDown(false);
                    mc.player.setSprinting(false);

                }

            };
            pre$post[1] = () -> {

                mc.options.keySprint.setDown(true);
                mc.player.setSprinting(true);

            };
        }
        return pre$post;
    }

    public static boolean isBestMomentToHit(boolean fallCheck) {
        if (mc.player == null)
            return true;

        ItemStack mainHand = mc.player.getMainHandItem();
        if (isMace(mainHand)) {
            daunleak.base.module.impl.movement.MaceHelper maceHelper = daunleak.base.module.impl.movement.MaceHelper.get();
            if (maceHelper != null && maceHelper.isEnabled()) {
                if (maceHelper.shouldWaitMaceCharge()) {
                    return false;
                }
                if (maceHelper.isMaceStrikeReady()) {
                    return true;
                }
            }

            if (mc.player.getCooldowns().getCooldownPercent(mainHand, 0.0F) > 0.0F) {
                return false;
            }

            float chargeRequired = (maceHelper != null && maceHelper.isEnabled()) ? maceHelper.chargeThreshold.getValue() : 0.9F;
            if (mc.player.getAttackStrengthScale(0.5F) < chargeRequired) {
                return false;
            }

            if (!mc.player.onGround()) {
                if (mc.player.getDeltaMovement().y > 0.05 && mc.player.fallDistance < 1.5F) {
                    return false;
                }
                if (mc.player.fallDistance < 1.5F && !AttackUtility.hasMovementRestrictions()) {
                    return false;
                }
            }
            return true;
        }

        if (!fallCheck) return true;

        if (AttackUtility.isPlayerInCriticalState()) return true;

        boolean isCritState = AttackUtility.isPlayerInCriticalState();
        boolean isSmartCrit = AttackAura.get().smartcriticals.getValue() && !mc.options.keyJump.isDown();

        final boolean skipFallCheck = isSmartCrit || isCritState || AttackUtility.hasMovementRestrictions();

        return skipFallCheck;
    }

    public static boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof net.minecraft.world.item.MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    public static boolean useEntity(LivingEntity livingIn, Runnable preHit, Runnable postHit, InteractionHand hand,
                                    boolean cpsBypass) {
        if (preHit != null)
            preHit.run();
        if (livingIn != null && mc.gameMode != null && mc.player != null) {

            mc.gameMode.attack(mc.player, livingIn);

            if (hand != null)
                mc.player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            if (cpsBypass)
                hitCounterCPSBypassNext();
            else
                hitCounterCPSBypassReset();

            cooldownTimer.reset();

        }
        if (postHit != null)
            postHit.run();
        return livingIn != null;
    }

    @Getter
    private static final StopWatch cooldownTimer = new StopWatch();

    public static long getMsCooldown() {
        if (mc.player == null)
            return 500L;

        double attackSpeed = mc.player.getAttributeValue(Attributes.ATTACK_SPEED);

        long msCooldown;

        float maxDeviation = .2F;
        msCooldown = (long) ((1.F / attackSpeed) * 1000.F * (1.F - Math.min(maxDeviation, 1.F)));

        if (attackSpeed == 4.D || attackSpeed == 4.4000000059604645 || attackSpeed == 4.800000011920929)
            msCooldown = 450L;
        msCooldown = Math.max(msCooldown, 450L);

        return msCooldown;
    }

    public static boolean msCooldownReached(long msOffset) {
        return cooldownTimer.finished(getMsCooldown() + msOffset);
    }

    public static boolean msCooldownReached() {
        return msCooldownReached(0);
    }

    public static boolean msCooldownHasMs(long ms) {
        return cooldownTimer.finished(ms);
    }

    public static float msCooldownPC01() {
        return Math.min(cooldownTimer.elapsedTime() / (float) getMsCooldown(), 1.F);
    }

    public static float msCooldownReach() {
        return cooldownTimer.elapsedTime();
    }

    public static boolean anyEntityOnRay(LivingEntity livingIn, double range) {
        if (livingIn == null || mc.player == null) return false;
        daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        if (aura != null && aura.isEnabled() && aura.attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled()) {
            daunleak.base.module.impl.combat.Backtrack.Position pos = backtrack.getBestPosition(livingIn);
            if (pos != null && pos.box != null) {
                Vec3 eye = mc.player.getEyePosition();
                Vec3 look = mc.player.getViewVector(1.0F).scale(range);
                if (pos.box.clip(eye, eye.add(look)).isPresent()) {
                    return true;
                }
            }
        }
        return RayTraceUtils.rayTraceEntity(Mth.wrapDegrees(mc.player.getYRot()),
                mc.player.getXRot(), (float) range, livingIn);
    }

    public static boolean shouldAttack(LivingEntity livingTarget, boolean rayCast, boolean distanceCheck,
                                       boolean fallCheck, long cooldownMSOffset, float[] ranges) {

        if (distanceCheck && livingTarget != null && !AuraUtility.validDistance(livingTarget, ranges[0], true))
            return false;

        daunleak.base.module.impl.movement.MaceHelper maceHelper = daunleak.base.module.impl.movement.MaceHelper.get();
        boolean isMace = mc.player != null && isMace(mc.player.getMainHandItem());

        if (isMace) {
            if (maceHelper != null && maceHelper.isEnabled()) {
                if (maceHelper.shouldWaitMaceCharge()) return false;
                if (maceHelper.isMaceStrikeReady()) {
                    // Удар булавой готов: обходим таймер обычной задержки
                    boolean validNext = true;
                    if (rayCast) {
                        AttackAura aura = AttackAura.get();
                        if (aura != null && aura.isEnabled()) {
                            if (!aura.isCurrentAimOnTarget()) {
                                validNext = false;
                            }
                        } else if (!anyEntityOnRay(livingTarget, ranges[0])) {
                            validNext = false;
                        }
                    }
                    return validNext;
                }
            }
            if (mc.player.getCooldowns().getCooldownPercent(mc.player.getMainHandItem(), 0.0F) > 0.0F) {
                return false;
            }
            float chargeReq = (maceHelper != null && maceHelper.isEnabled()) ? maceHelper.chargeThreshold.getValue() : 0.9F;
            if (mc.player.getAttackStrengthScale(0.5F) < chargeReq) {
                return false;
            }
        }

        if (!UpdateAttack.msCooldownReached(cooldownMSOffset))
            return false;

        boolean validNext = UpdateAttack.isBestMomentToHit(fallCheck);

        if (validNext && rayCast) {
            AttackAura aura = AttackAura.get();
            if (aura != null && aura.isEnabled()) {
                if (!aura.isCurrentAimOnTarget()) {
                    validNext = false;
                }
            } else if (!anyEntityOnRay(livingTarget, ranges[0])) {
                validNext = false;
            }
        }

        return validNext;
    }

    public static boolean shouldAttack(LivingEntity livingTarget, boolean rayCast, boolean fallCheck,
                                       long cooldownMSOffset, float[] ranges) {
        return shouldAttack(livingTarget, rayCast, true, fallCheck, cooldownMSOffset, ranges);
    }

    public static boolean resetSprintTickP(LivingEntity targetIn, float[] ranges) {
        if (targetIn != null && shouldAttack(targetIn, false, false, -20L, ranges)
                && !mc.player.onGround()
                && !mc.player.isEyeInFluid(FluidTags.WATER)
                && mc.player.getDeltaMovement().y <= 0.0030162615090425808) {
            return true;
        }
        return false;
    }

    public static boolean resetSprintTick(LivingEntity targetIn, float[] ranges) {
        if (targetIn != null && shouldAttack(targetIn, false, false, -50L, ranges)) {
            if (!mc.player.onGround() && !mc.player.isEyeInFluid(FluidTags.WATER)) {
                if (mc.player.getDeltaMovement().y <= .0030162615090425808)
                    return true;
            }
        }
        return false;
    }

    private static boolean missDetected;
    private static int counterTo0PostMissHits;

    private static int maxHitsCountOnMiss() {
        return 3;
    }

    public static void antiMissesHittingReset() {
        missDetected = false;
        counterTo0PostMissHits = 0;
    }

    public static void antiMissesHittingUpdate(LivingEntity targetIn, boolean cpsBypass, boolean rayCastCheck,
                                               boolean enabled) {
        if (targetIn == null || counterTo0PostMissHits == 0 || !enabled || targetIn.hurtTime != 0)
            antiMissesHittingReset();

        if (enabled && targetIn != null && UpdateAttack.msCooldownHasMs(cpsBypassTrigger() ? 250 : 150)
                && mc.player.isSwinging()) {
            if (!missDetected && counterTo0PostMissHits == 0 && targetIn.hurtTime == 0) {
                missDetected = true;
                counterTo0PostMissHits = maxHitsCountOnMiss();
            }
            if (missDetected && counterTo0PostMissHits > 0 && targetIn != null) {
                if ((!rayCastCheck || anyEntityOnRay(targetIn, 6.F)) && useEntity(targetIn, () -> {
                }, () -> {
                }, InteractionHand.MAIN_HAND, cpsBypass))
                    --counterTo0PostMissHits;
            }
        }
    }
}