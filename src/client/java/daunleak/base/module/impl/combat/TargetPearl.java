package daunleak.base.module.impl.combat;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.math.InvUtil;
import daunleak.base.utils.notification.NotificationManager;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "TargetPearl",
        desc = "Бросает жемчуг Края в цель",
        category = Category.COMBAT
)
public class TargetPearl extends Module {

    public static TargetPearl INSTANCE = new TargetPearl();

    private final Set<Integer> handledPearls = new HashSet<>();

    private Vec3 targetLandingPos = null;
    private int pendingDelayTicks = 0;
    private boolean triggerThrow = false;

    private int activeStage = 0;
    private InteractionHand activeHand = null;
    private int activeInventorySlot = -1;
    private int activeHotbarSlot = -1;
    private int activePreviousSlot = -1;
    private int slowingTicks = 0;

    private float targetYaw = 0f;
    private float targetPitch = 0f;

    public TargetPearl() {
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        handledPearls.clear();
        targetLandingPos = null;
        pendingDelayTicks = 0;
        triggerThrow = false;
        slowingTicks = 0;
        resetState();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        handledPearls.clear();
        targetLandingPos = null;
        pendingDelayTicks = 0;
        triggerThrow = false;
        slowingTicks = 0;
        resetState();
        super.onDisable();
    }

    @EventHandler
    public void onInput(final EventMoveInput e) {
        if (slowingTicks > 0) {
            slowingTicks--;
            if (mc.player != null) {
                mc.player.setSprinting(false);
            }
            e.setForward(0);
            e.setStrafe(0);
            e.setInput(new Input(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onUpdate(final EventUpdate event) {
        if (mc.player == null || mc.level == null) {
            triggerThrow = false;
            resetState();
            return;
        }

        if (activeStage > 0) {
            processLegitUse();
            return;
        }

        detectTargetPearls();

        if (triggerThrow) {
            if (pendingDelayTicks > 0) {
                pendingDelayTicks--;
                return;
            }

            if (targetLandingPos != null) {
                Rotation aim = calculatePearlAim(mc.player.getEyePosition(), targetLandingPos);
                if (aim != null) {
                    targetYaw = aim.yaw;
                    targetPitch = aim.pitch;
                    startLegitPearl();
                } else {
                    NotificationManager.send("Цель вне зоны досягаемости жемчуга!", NotificationManager.Type.WARNING, getCategory().getIcon());
                }
            }
            triggerThrow = false;
        }
    }

    private void detectTargetPearls() {
        if (mc.level == null || mc.player == null) return;

        LivingEntity currentTarget = AttackAura.target;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ThrownEnderpearl pearl)) continue;
            if (handledPearls.contains(pearl.getId())) continue;

            boolean isFromTarget = false;

            if (pearl.getOwner() instanceof Player owner) {
                if (owner == mc.player) {
                    handledPearls.add(pearl.getId());
                    continue;
                }
                if (Client.get().friendManager().isFriend(owner.getName().getString())) {
                    handledPearls.add(pearl.getId());
                    continue;
                }
                if (currentTarget != null && currentTarget.isAlive()) {
                    if (owner == currentTarget) {
                        isFromTarget = true;
                    }
                } else {
                    isFromTarget = true;
                }
            } else if (pearl.tickCount <= 3) {

                if (currentTarget != null && currentTarget.isAlive() && pearl.distanceToSqr(currentTarget.getEyePosition()) < 9.0) {
                    isFromTarget = true;
                } else {
                    for (Player player : mc.level.players()) {
                        if (player == mc.player || !player.isAlive()) continue;
                        if (Client.get().friendManager().isFriend(player.getName().getString())) continue;
                        if (pearl.distanceToSqr(player.getEyePosition()) < 9.0) {
                            isFromTarget = true;
                            break;
                        }
                    }
                }
            }

            if (isFromTarget) {
                handledPearls.add(pearl.getId());
                Vec3 landing = predictPearlLanding(pearl.position(), pearl.getDeltaMovement(), pearl);
                if (landing != null) {
                    targetLandingPos = landing;
                    pendingDelayTicks = 1;
                    triggerThrow = true;
                }
                break;
            }
        }
    }

    private Vec3 predictPearlLanding(Vec3 startPos, Vec3 velocity, Entity ignoreEntity) {
        Vec3 pos = startPos;
        Vec3 vel = velocity;
        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = 0.03 * step;

        for (int tick = 0; tick < 200; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3 next = pos.add(vel.scale(step));
                HitResult blockHit = mc.level.clip(new ClipContext(
                        pos, next,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        ignoreEntity));

                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    return ((BlockHitResult) blockHit).getLocation();
                }

                pos = next;
                vel = vel.scale(drag).subtract(0, stepGravity, 0);

                if (mc.level != null && pos.y < mc.level.getMinY() - 16) {
                    return null;
                }
            }
        }
        return pos;
    }

    private Rotation calculatePearlAim(Vec3 eyePos, Vec3 targetPos) {
        double dx = targetPos.x - eyePos.x;
        double dz = targetPos.z - eyePos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));

        double ux = horizDist > 0.001 ? dx / horizDist : 0.0;
        double uz = horizDist > 0.001 ? dz / horizDist : 1.0;

        float bestPitch = 0f;
        double bestDistSq = Double.MAX_VALUE;

        for (float pitch = -85.0f; pitch <= 85.0f; pitch += 1.0f) {
            Vec3 simulatedLanding = simulateThrowLanding(eyePos, ux, uz, pitch);
            if (simulatedLanding == null) continue;

            double distSq = simulatedLanding.distanceToSqr(targetPos);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestPitch = pitch;
            }
        }

        float fineStart = Math.max(-89.0f, bestPitch - 1.0f);
        float fineEnd = Math.min(89.0f, bestPitch + 1.0f);
        for (float pitch = fineStart; pitch <= fineEnd; pitch += 0.1f) {
            Vec3 simulatedLanding = simulateThrowLanding(eyePos, ux, uz, pitch);
            if (simulatedLanding == null) continue;

            double distSq = simulatedLanding.distanceToSqr(targetPos);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestPitch = pitch;
            }
        }

        if (bestDistSq > 36.0) {
            return null;
        }

        return new Rotation(yaw, bestPitch);
    }

    private Vec3 simulateThrowLanding(Vec3 eyePos, double ux, double uz, float pitch) {
        double pitchRad = Math.toRadians(-pitch);
        double cosPitch = Math.cos(pitchRad);
        double sinPitch = Math.sin(pitchRad);

        double speed = 1.5;
        Vec3 pVel = mc.player != null ? mc.player.getDeltaMovement() : Vec3.ZERO;
        boolean onGround = mc.player != null && mc.player.onGround();

        double vx = ux * cosPitch * speed + pVel.x;
        double vy = sinPitch * speed + (onGround ? 0.0 : pVel.y);
        double vz = uz * cosPitch * speed + pVel.z;

        Vec3 pos = eyePos;
        Vec3 vel = new Vec3(vx, vy, vz);

        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = 0.03 * step;

        for (int tick = 0; tick < 160; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3 next = pos.add(vel.scale(step));
                HitResult blockHit = mc.level.clip(new ClipContext(
                        pos, next,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        mc.player));

                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    return ((BlockHitResult) blockHit).getLocation();
                }

                pos = next;
                vel = vel.scale(drag).subtract(0, stepGravity, 0);

                if (pos.y < mc.level.getMinY() - 16) {
                    return null;
                }
            }
        }

        return null;
    }

    private void startLegitPearl() {
        if (mc.player == null) return;

        if (mc.player.getCooldowns().isOnCooldown(Items.ENDER_PEARL.getDefaultInstance())) {
            NotificationManager.send("У жемчуга есть кд!", NotificationManager.Type.WARNING, getCategory().getIcon());
            return;
        }

        if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
            startLegitUse(InteractionHand.MAIN_HAND, -1);
            return;
        }

        if (mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
            startLegitUse(InteractionHand.OFF_HAND, -1);
            return;
        }

        int hotbarSlot = InvUtil.findnew(Items.ENDER_PEARL, 0, 9);
        if (hotbarSlot != -1) {
            startLegitUse(InteractionHand.MAIN_HAND, hotbarSlot);
            return;
        }

        int inventorySlot = InvUtil.findnew(Items.ENDER_PEARL, 9, 36);
        if (inventorySlot != -1) {
            int tempSlot = findTemporaryHotbarSlot();
            startLegitUseFromInventory(inventorySlot, tempSlot);
            return;
        }

        NotificationManager.send("Жемчуг эндера не найден!", NotificationManager.Type.WARNING, getCategory().getIcon());
    }

    private void startLegitUse(InteractionHand hand, int hotbarSlot) {
        activeHand = hand;
        activeInventorySlot = -1;
        activeHotbarSlot = hotbarSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void startLegitUseFromInventory(int inventorySlot, int tempSlot) {
        activeHand = InteractionHand.MAIN_HAND;
        activeInventorySlot = inventorySlot;
        activeHotbarSlot = tempSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void processLegitUse() {
        if (mc.player == null || mc.gameMode == null) {
            resetState();
            return;
        }

        if (activeStage == 1) {
            beginLegitUsePause();

            Rotation rotation = new Rotation(targetYaw, targetPitch);
            RotationProcess.update(rotation, 360f, 360f, 5, 20);
            mc.player.setYRot(targetYaw);
            mc.player.setXRot(targetPitch);

            if (activeInventorySlot != -1) {
                mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
                mc.player.connection.send(new ServerboundContainerClosePacket(0));
            }

            if (activeHand == InteractionHand.MAIN_HAND && activeHotbarSlot != -1) {
                selectHotbarSlot(activeHotbarSlot);
            }

            activeStage = 2;
            return;
        }

        if (activeStage == 2) {
            beginLegitUsePause();

            Rotation rotation = new Rotation(targetYaw, targetPitch);
            RotationProcess.update(rotation, 360f, 360f, 5, 20);
            mc.player.setYRot(targetYaw);
            mc.player.setXRot(targetPitch);

            mc.gameMode.useItem(mc.player, activeHand);
            mc.player.swing(activeHand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            NotificationManager.send("TargetPearl: Кинул жемчуг по траектории цели!", NotificationManager.Type.INFO, getCategory().getIcon());

            activeStage = 3;
            return;
        }

        finishLegitUse();
    }

    private void finishLegitUse() {
        restoreLegitUseState();
        slowingTicks = 0;
        restoreMovementInput();
        clearLegitUse();
    }

    private void resetState() {
        restoreLegitUseState();
        clearLegitUse();
    }

    private void restoreLegitUseState() {
        if (mc.player == null) return;

        if (activeHand == InteractionHand.MAIN_HAND && activePreviousSlot != -1 && activeStage > 0) {
            selectHotbarSlot(activePreviousSlot);
        }

        if (activeInventorySlot != -1 && activeHotbarSlot != -1 && activeStage > 0 && mc.gameMode != null) {
            mc.gameMode.handleContainerInput(0, activeInventorySlot, activeHotbarSlot, ContainerInput.SWAP, mc.player);
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
    }

    private void clearLegitUse() {
        activeStage = 0;
        activeHand = null;
        activeInventorySlot = -1;
        activeHotbarSlot = -1;
        activePreviousSlot = -1;
    }

    private void beginLegitUsePause() {
        slowingTicks = Math.max(slowingTicks, 2);

        if (mc.player == null || mc.player.connection == null) return;

        mc.player.connection.send(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, false, false)));

        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
            mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }
    }

    private void restoreMovementInput() {
        if (mc.player != null && mc.player.connection != null && mc.player.input != null) {
            mc.player.connection.send(new ServerboundPlayerInputPacket(mc.player.input.keyPresses));
        }
    }

    private void selectHotbarSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.player == null || mc.player.connection == null) return;

        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
    }

    private int findTemporaryHotbarSlot() {
        int fallback = 8;

        for (int slot = 0; slot < 9; slot++) {
            if (slot == mc.player.getInventory().getSelectedSlot()) continue;

            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) return slot;

            if (stack.getUseAnimation() == ItemUseAnimation.NONE) {
                fallback = slot;
            }
        }

        return fallback;
    }
}

