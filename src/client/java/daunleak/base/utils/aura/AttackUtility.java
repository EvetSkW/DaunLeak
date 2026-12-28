package daunleak.base.utils.aura;

import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.player.SimulatedPlayer;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.UtilityClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.function.Predicate;

@Setter
@Getter
@UtilityClass
public class AttackUtility implements IMinecraft {

    private int count = 0;

    public void attackEntity(Entity entity) {
        mc.gameMode.attack(mc.player, entity);
        mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

        count++;

    }

    public boolean hasMovementRestrictions() {
        return mc.player.hasEffect(MobEffects.BLINDNESS)
                || mc.player.hasEffect(MobEffects.LEVITATION)
                || isPlayerInBlock(Blocks.COBWEB)
                || mc.player.isUnderWater()
                || mc.player.isInLava()
                || mc.player.onClimbable()
                || !canChangeIntoPose(Pose.STANDING) && mc.player.isCrouching()
                || mc.player.getAbilities().flying
                || (daunleak.base.module.impl.movement.AirStuck.getInstance() != null && daunleak.base.module.impl.movement.AirStuck.getInstance().isEnabled());
    }

    public boolean hasPreMovementRestrictions(SimulatedPlayer simulatedPlayer) {
        return simulatedPlayer.hasStatusEffect(MobEffects.BLINDNESS)
                || simulatedPlayer.hasStatusEffect(MobEffects.LEVITATION)
                || isBoxInBlock(simulatedPlayer.boundingBox, Blocks.COBWEB)
                || simulatedPlayer.isSubmergedInWater()
                || simulatedPlayer.isInLava()
                || simulatedPlayer.isClimbing()
                || !canChangeIntoPose(Pose.STANDING) && mc.player.isCrouching()
                || mc.player.getAbilities().flying;
    }

    public boolean canChangeIntoPose(Pose pose) {
        return mc.player.level().noCollision(mc.player, mc.player.getDimensions(pose).makeBoundingBox(mc.player.position()).deflate(1.0E-7));
    }

    public boolean isPlayerInBlock(Block block) {
        return isBoxInBlock(mc.player.getBoundingBox().inflate(-1e-3), block);
    }
    public boolean isBoxInBlock(AABB box, Block block) {
        return isBox(box,pos -> mc.level.getBlockState(pos).getBlock().equals(block));
    }    public boolean isBox(AABB box, Predicate<BlockPos> pos) {
        return BlockPos.betweenClosedStream(box).anyMatch(pos);
    }

    public boolean isPlayerInCriticalState() {
        boolean crit = mc.player.fallDistance > ((ServerUtil.isCopyTime() || ServerUtil.isFunTime())
                ? MathUtil.random(0.01F,0.08F) : 0) && (mc.player.fallDistance < 0.08 || !SimulatedPlayer.simulateLocalPlayer(1).onGround);
        return !mc.player.onGround() && (crit );
    }

    public boolean isPrePlayerInCriticalState(  SimulatedPlayer simulatedPlayer) {
        boolean crit = simulatedPlayer.fallDistance > 0 && (simulatedPlayer.fallDistance < 0.08 || !SimulatedPlayer.simulateLocalPlayer(2).onGround);
        return !simulatedPlayer.onGround && (crit );
    }

}
