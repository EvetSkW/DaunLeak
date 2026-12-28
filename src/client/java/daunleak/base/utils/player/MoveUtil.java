package daunleak.base.utils.player;

import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.annotation.IMinecraft;
import lombok.experimental.UtilityClass;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

import static net.minecraft.util.math.MathHelper.wrapDegrees;

@UtilityClass
public class MoveUtil implements IMinecraft {

    public static boolean isMoving() {
        if (mc.player == null) return false;

        return mc.player.input.getMovementInput().y != 0 || mc.player.input.getMovementInput().x != 0;
    }
    public static float getDirection() {
        float rotationYaw = mc.player.getYaw();
        float strafeFactor = 0f;

        if (mc.player.input.playerInput.forward())
            strafeFactor = 1;
        if (mc.player.input.playerInput.backward())
            strafeFactor = -1;

        if (strafeFactor == 0) {
            if (mc.player.input.playerInput.left())
                rotationYaw -= 90;

            if (mc.player.input.playerInput.right())
                rotationYaw += 90;
        } else {
            if (mc.player.input.playerInput.left())
                rotationYaw -= 45 * strafeFactor;

            if (mc.player.input.playerInput.right())
                rotationYaw += 45 * strafeFactor;
        }

        if (strafeFactor < 0)
            rotationYaw -= 180;

        return (float) Math.toRadians(rotationYaw);
    }
    public double getDegreesRelativeToView(
            Vec3d positionRelativeToPlayer,
            float yaw) {

        float optimalYaw =
                (float) Math.atan2(-positionRelativeToPlayer.x, positionRelativeToPlayer.z);
        double currentYaw = Math.toRadians(wrapDegrees(yaw));

        return Math.toDegrees(wrapDegrees((optimalYaw - currentYaw)));
    }

    public PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs) {
        return getDirectionalInputForDegrees(input, dgs, 20.0F);
    }

    public static void setSpeed(double speed) {
        if (mc.player == null) return;

        float yaw = mc.player.getYaw();
        double rad = Math.toRadians(yaw);

        double x = 0;
        double z = 0;

        Vec2f move = mc.player.input.getMovementInput();
        float forward = move.y;
        float strafe  = move.x;

        if (forward > 0) {
            x -= Math.sin(rad) * speed;
            z += Math.cos(rad) * speed;
        }
        if (forward < 0) {
            x += Math.sin(rad) * speed;
            z -= Math.cos(rad) * speed;
        }
        if (strafe > 0) {
            x += Math.cos(rad) * speed;
            z += Math.sin(rad) * speed;
        }
        if (strafe < 0) {
            x -= Math.cos(rad) * speed;
            z -= Math.sin(rad) * speed;
        }

        if (strafe > 0 && forward > 0) {
            x = Math.cos(Math.toRadians(yaw + 45)) * speed;
            z = Math.sin(Math.toRadians(yaw + 45)) * speed;
        }
        if (strafe < 0 && forward > 0) {
            x = -Math.cos(Math.toRadians(yaw - 45)) * speed;
            z = -Math.sin(Math.toRadians(yaw - 45)) * speed;
        }
        if (strafe > 0 && forward < 0) {
            x = -Math.cos(Math.toRadians(yaw + 135)) * speed;
            z = -Math.sin(Math.toRadians(yaw + 135)) * speed;
        }
        if (strafe < 0 && forward < 0) {
            x = Math.cos(Math.toRadians(yaw - 135)) * speed;
            z = Math.sin(Math.toRadians(yaw - 135)) * speed;
        }

        mc.player.setVelocity(x, mc.player.getVelocity().y, z);
    }

    public static void setMotion(double speed) {
        setSpeed(speed);
    }

    public static void setMoveMotion(MoveEvent event, double speed) {
        if (mc.player == null) return;

        if (!isMoving()) {
            event.setMovement(new Vec3d(0, event.getMovement().y, 0));
            return;
        }

        float forward = mc.player.input.getMovementInput().y;
        float strafe = mc.player.input.getMovementInput().x;
        float yaw = mc.player.getYaw();

        if (forward != 0.0f) {
            if (strafe > 0.0f) {
                yaw += (forward > 0.0f ? -45.0f : 45.0f);
            } else if (strafe < 0.0f) {
                yaw += (forward > 0.0f ? 45.0f : -45.0f);
            }
            strafe = 0.0f;
            if (forward > 0.0f) {
                forward = 1.0f;
            } else if (forward < 0.0f) {
                forward = -1.0f;
            }
        }

        double sin = Math.sin(Math.toRadians(yaw + 90.0f));
        double cos = Math.cos(Math.toRadians(yaw + 90.0f));

        double motionX = forward * speed * cos + strafe * speed * sin;
        double motionZ = forward * speed * sin - strafe * speed * cos;

        event.setMovement(new Vec3d(motionX, event.getMovement().y, motionZ));
    }

    public PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs, float deadAngle) {
        boolean forwards = input.forward();
        boolean backwards = input.backward();
        boolean left = input.left();
        boolean right = input.right();

        if (dgs >= (-90.0F + deadAngle) && dgs <= (90.0F - deadAngle)) {
            forwards = true;
        } else if (dgs < (-90.0F - deadAngle) || dgs > (90.0F + deadAngle)) {
            backwards = true;
        }

        if (dgs >= (0.0F + deadAngle) && dgs <= (180.0F - deadAngle)) {
            right = true;
        } else if (dgs >= (-180.0F + deadAngle) && dgs <= (0.0F - deadAngle)) {
            left = true;
        }

        return new PlayerInput(forwards, backwards, left, right, input.jump(), input.sneak(), input.sprint());
    }

    public void targetMovement() {
        float[] movement = getMovementFromKeys();
        final float forward = movement[0];
        final float strafe = movement[1];

        if (forward == 0 && strafe == 0) {
            return;
        }

        Box box = AttackAura.target.getBoundingBox();

        double randX = MathHelper.lerp(Math.random(), box.minX, box.maxX);
        double randY = MathHelper.lerp(Math.random(), box.minY, box.maxY);
        double randZ = MathHelper.lerp(Math.random(), box.minZ, box.maxZ);

        randY = MathHelper.clamp(
                randY,
                AttackAura.target.getY() + 0.2,
                AttackAura.target.getY() + AttackAura.target.getHeight() - 0.2
        );

        Vec3d randomHitVec = new Vec3d(randX, randY, randZ);

        Vec3d direction = randomHitVec
                .subtract(mc.player.getEyePos())
                .normalize();
        float targetYaw = (float) wrapDegrees(
                Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90F
        );

        final double angle = wrapDegrees(Math.toDegrees(direction(
                mc.player.isFlyingVehicle() ? mc.player.getYaw() : targetYaw,
                forward,
                strafe
        )));

        float closestForward = 0, closestStrafe = 0, closestDifference = Float.MAX_VALUE;
        for (float predictedForward = -1F; predictedForward <= 1F; predictedForward += 1F) {
            for (float predictedStrafe = -1F; predictedStrafe <= 1F; predictedStrafe += 1F) {
                if (predictedStrafe == 0 && predictedForward == 0) continue;
                final double predictedAngle = wrapDegrees(Math.toDegrees(direction(mc.player.getYaw(), predictedForward, predictedStrafe)));
                final double difference = Math.abs(angle - predictedAngle);
                if (difference < closestDifference) {
                    closestDifference = (float) difference;
                    closestForward = predictedForward;
                    closestStrafe = predictedStrafe;
                }
            }
        }

        mc.options.forwardKey.setPressed(closestForward > 0);
        mc.options.backKey.setPressed(closestForward < 0);
        mc.options.leftKey.setPressed(closestStrafe > 0);
        mc.options.rightKey.setPressed(closestStrafe < 0);
    }

    public float[] getMovementFromKeys() {
        float forward = 0;
        float strafe = 0;

        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.forwardKey.getDefaultKey().getCode())) {
            forward += 1.0F;
        }
        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.backKey.getDefaultKey().getCode())) {
            forward -= 1.0F;
        }
        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.leftKey.getDefaultKey().getCode())) {
            strafe += 1.0F;
        }
        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.rightKey.getDefaultKey().getCode())) {
            strafe -= 1.0F;
        }

        return new float[]{forward, strafe};
    }
    public double[] calculateDirection(double distance) {
        float[] movement = MoveUtil.getMovementFromKeys();
        return calculateDirection(
                movement[0],
                movement[1],
                distance
        );
    }
    public double[] calculateDirection(float forward, float sideways, double distance) {
        float yaw = mc.player.getYaw();
        if (forward != 0.0f) {
            if (sideways > 0.0f) {
                yaw += (forward > 0.0f) ? -45 : 45;
            } else if (sideways < 0.0f) {
                yaw += (forward > 0.0f) ? 45 : -45;
            }
            sideways = 0.0f;
            forward = (forward > 0.0f) ? 1.0f : -1.0f;
        }

        double sinYaw = Math.sin(Math.toRadians(yaw + 90.0f));
        double cosYaw = Math.cos(Math.toRadians(yaw + 90.0f));
        double xMovement = forward * distance * cosYaw + sideways * distance * sinYaw;
        double zMovement = forward * distance * sinYaw - sideways * distance * cosYaw;

        return new double[]{xMovement, zMovement};
    }

    public static void fixMovementTest(EventMoveInput event, float yaw, float targetYaw) {
        float forward = event.getForward();
        float strafe = event.getStrafe();

        double angle = wrapDegrees(Math.toDegrees(direction(mc.player.isGliding() ? yaw : targetYaw, forward, strafe)));

        if (forward == 0 && strafe == 0) {
            return;
        }

        float closestForward = 0, closestStrafe = 0, closestDifference = Float.MAX_VALUE;

        for (float predictedForward = -1F; predictedForward <= 1F; predictedForward += 1F) {
            for (float predictedStrafe = -1F; predictedStrafe <= 1F; predictedStrafe += 1F) {
                if (predictedStrafe == 0 && predictedForward == 0) continue;

                final double predictedAngle = wrapDegrees(Math.toDegrees(direction(yaw, predictedForward, predictedStrafe)));
                final double difference = Math.abs(angle - predictedAngle);

                if (difference < closestDifference) {
                    closestDifference = (float) difference;
                    closestForward = predictedForward;
                    closestStrafe = predictedStrafe;
                }
            }
        }

        event.setForward(closestForward);
        event.setStrafe(closestStrafe);
    }
    public static void fixMovement(EventMoveInput event, float yaw, float targetYaw) {
        float forward = event.getForward();
        float strafe = event.getStrafe();

        double angle = wrapDegrees(Math.toDegrees(direction(mc.player.isGliding() ? yaw : targetYaw, forward, strafe)));

        if (forward == 0 && strafe == 0) {
            return;
        }

        float closestForward = 0, closestStrafe = 0, closestDifference = Float.MAX_VALUE;

        for (float predictedForward = -1F; predictedForward <= 1F; predictedForward += 1F) {
            for (float predictedStrafe = -1F; predictedStrafe <= 1F; predictedStrafe += 1F) {
                if (predictedStrafe == 0 && predictedForward == 0) continue;

                final double predictedAngle = wrapDegrees(Math.toDegrees(direction(yaw, predictedForward, predictedStrafe)));
                final double difference = Math.abs(angle - predictedAngle);

                if (difference < closestDifference) {
                    closestDifference = (float) difference;
                    closestForward = predictedForward;
                    closestStrafe = predictedStrafe;
                }
            }
        }

        event.setForward(closestForward);
        event.setStrafe(closestStrafe);
    }
    public double direction(float rotationYaw, final float moveForward, final float moveStrafing) {
        if (moveForward < 0F) rotationYaw += 180F;
        float forward = 1F;
        if (moveForward < 0F) forward = -0.5F;
        if (moveForward > 0F) forward = 0.5F;
        if (moveStrafing > 0F) rotationYaw -= 90F * forward;
        if (moveStrafing < 0F) rotationYaw += 90F * forward;
        return Math.toRadians(rotationYaw);
    }

    public static double getBaseMoveSpeed() {
        double baseSpeed = 0.2873D;
        if (mc.player != null) {
            if (mc.player.hasStatusEffect(StatusEffects.SPEED)) {
                var effect = mc.player.getStatusEffect(StatusEffects.SPEED);
                if (effect != null) {
                    baseSpeed *= 1.0D + 0.2D * (effect.getAmplifier() + 1);
                }
            }
            if (mc.player.hasStatusEffect(StatusEffects.SLOWNESS)) {
                var effect = mc.player.getStatusEffect(StatusEffects.SLOWNESS);
                if (effect != null) {
                    baseSpeed *= 1.0D - 0.15D * (effect.getAmplifier() + 1);
                }
            }
        }
        return baseSpeed;
    }

    public static class StrafeMovement {
        public static double oldSpeed;
        public static double contextFriction;
        public static boolean needSwap;
        public static boolean needSprintState;

        public static double calculateSpeed(MoveEvent eventMove, boolean damageBoost, boolean isNormalDamage, float damageSpeed) {
            boolean isJump = mc.options.jumpKey.isPressed();

            if (mc.player.isOnGround()) {
                needSprintState = false;
                contextFriction = mc.world.getBlockState(mc.player.getVelocityAffectingPos()).getBlock().getSlipperiness() * 0.91F;
                double baseSpeed = getBaseMoveSpeed();
                if (isJump) {
                    oldSpeed = baseSpeed * 1.4;
                } else {
                    oldSpeed = baseSpeed;
                }
                return oldSpeed;
            } else {
                if (needSwap) {
                    needSprintState = !needSprintState;
                    needSwap = false;
                }
                double baseSpeed = getBaseMoveSpeed();
                double speed = oldSpeed - (oldSpeed - baseSpeed) / 159.0D;
                if (damageBoost && isNormalDamage) {
                    speed += damageSpeed;
                }
                return speed;
            }
        }

        public static void postMove(double horizontalMove) {
            if (mc.player == null || mc.world == null) return;
            contextFriction = mc.player.isOnGround() ? mc.world.getBlockState(mc.player.getVelocityAffectingPos()).getBlock().getSlipperiness() * 0.91F : 0.91F;
            oldSpeed = horizontalMove * contextFriction;
        }
    }

}
