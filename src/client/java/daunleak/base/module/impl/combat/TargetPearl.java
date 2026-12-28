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
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashSet;
import java.util.Set;

@ModuleInfo(
        name = "TargetPearl",
        desc = "Бросает жемчуг Края в цель",
        category = Category.COMBAT
)
public class TargetPearl extends Module {

    public static TargetPearl INSTANCE = new TargetPearl();

    private final Set<Integer> handledPearls = new HashSet<>();

    private Vec3d targetLandingPos = null;
    private int pendingDelayTicks = 0;
    private boolean triggerThrow = false;

    private int activeStage = 0;
    private Hand activeHand = null;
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
            e.setInput(new PlayerInput(false, false, false, false, false, false, false));
        }
    }

    @EventHandler
    public void onUpdate(final EventUpdate event) {
        if (mc.player == null || mc.world == null) {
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
                Rotation aim = calculatePearlAim(mc.player.getEyePos(), targetLandingPos);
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
        if (mc.world == null || mc.player == null) return;

        LivingEntity currentTarget = AttackAura.target;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EnderPearlEntity pearl)) continue;
            if (handledPearls.contains(pearl.getId())) continue;

            boolean isFromTarget = false;

            if (pearl.getOwner() instanceof PlayerEntity owner) {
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
            } else if (pearl.age <= 3) {

                if (currentTarget != null && currentTarget.isAlive() && pearl.squaredDistanceTo(currentTarget.getEyePos()) < 9.0) {
                    isFromTarget = true;
                } else {
                    for (PlayerEntity player : mc.world.getPlayers()) {
                        if (player == mc.player || !player.isAlive()) continue;
                        if (Client.get().friendManager().isFriend(player.getName().getString())) continue;
                        if (pearl.squaredDistanceTo(player.getEyePos()) < 9.0) {
                            isFromTarget = true;
                            break;
                        }
                    }
                }
            }

            if (isFromTarget) {
                handledPearls.add(pearl.getId());
                Vec3d landing = predictPearlLanding(pearl.getEntityPos(), pearl.getVelocity(), pearl);
                if (landing != null) {
                    targetLandingPos = landing;
                    pendingDelayTicks = 1;
                    triggerThrow = true;
                }
                break;
            }
        }
    }

    private Vec3d predictPearlLanding(Vec3d startPos, Vec3d velocity, Entity ignoreEntity) {
        Vec3d pos = startPos;
        Vec3d vel = velocity;
        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = 0.03 * step;

        for (int tick = 0; tick < 200; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3d next = pos.add(vel.multiply(step));
                HitResult blockHit = mc.world.raycast(new RaycastContext(
                        pos, next,
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,
                        ignoreEntity));

                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    return ((BlockHitResult) blockHit).getPos();
                }

                pos = next;
                vel = vel.multiply(drag).subtract(0, stepGravity, 0);

                if (mc.world != null && pos.y < mc.world.getBottomY() - 16) {
                    return null;
                }
            }
        }
        return pos;
    }

    private Rotation calculatePearlAim(Vec3d eyePos, Vec3d targetPos) {
        double dx = targetPos.x - eyePos.x;
        double dz = targetPos.z - eyePos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));

        double ux = horizDist > 0.001 ? dx / horizDist : 0.0;
        double uz = horizDist > 0.001 ? dz / horizDist : 1.0;

        float bestPitch = 0f;
        double bestDistSq = Double.MAX_VALUE;

        for (float pitch = -85.0f; pitch <= 85.0f; pitch += 1.0f) {
            Vec3d simulatedLanding = simulateThrowLanding(eyePos, ux, uz, pitch);
            if (simulatedLanding == null) continue;

            double distSq = simulatedLanding.squaredDistanceTo(targetPos);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestPitch = pitch;
            }
        }

        float fineStart = Math.max(-89.0f, bestPitch - 1.0f);
        float fineEnd = Math.min(89.0f, bestPitch + 1.0f);
        for (float pitch = fineStart; pitch <= fineEnd; pitch += 0.1f) {
            Vec3d simulatedLanding = simulateThrowLanding(eyePos, ux, uz, pitch);
            if (simulatedLanding == null) continue;

            double distSq = simulatedLanding.squaredDistanceTo(targetPos);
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

    private Vec3d simulateThrowLanding(Vec3d eyePos, double ux, double uz, float pitch) {
        double pitchRad = Math.toRadians(-pitch);
        double cosPitch = Math.cos(pitchRad);
        double sinPitch = Math.sin(pitchRad);

        double speed = 1.5;
        Vec3d pVel = mc.player != null ? mc.player.getVelocity() : Vec3d.ZERO;
        boolean onGround = mc.player != null && mc.player.isOnGround();

        double vx = ux * cosPitch * speed + pVel.x;
        double vy = sinPitch * speed + (onGround ? 0.0 : pVel.y);
        double vz = uz * cosPitch * speed + pVel.z;

        Vec3d pos = eyePos;
        Vec3d vel = new Vec3d(vx, vy, vz);

        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = 0.03 * step;

        for (int tick = 0; tick < 160; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3d next = pos.add(vel.multiply(step));
                HitResult blockHit = mc.world.raycast(new RaycastContext(
                        pos, next,
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,
                        mc.player));

                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    return ((BlockHitResult) blockHit).getPos();
                }

                pos = next;
                vel = vel.multiply(drag).subtract(0, stepGravity, 0);

                if (pos.y < mc.world.getBottomY() - 16) {
                    return null;
                }
            }
        }

        return null;
    }

    private void startLegitPearl() {
        if (mc.player == null) return;

        if (mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) {
            NotificationManager.send("У жемчуга есть кд!", NotificationManager.Type.WARNING, getCategory().getIcon());
            return;
        }

        if (mc.player.getMainHandStack().isOf(Items.ENDER_PEARL)) {
            startLegitUse(Hand.MAIN_HAND, -1);
            return;
        }

        if (mc.player.getOffHandStack().isOf(Items.ENDER_PEARL)) {
            startLegitUse(Hand.OFF_HAND, -1);
            return;
        }

        int hotbarSlot = InvUtil.findnew(Items.ENDER_PEARL, 0, 9);
        if (hotbarSlot != -1) {
            startLegitUse(Hand.MAIN_HAND, hotbarSlot);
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

    private void startLegitUse(Hand hand, int hotbarSlot) {
        activeHand = hand;
        activeInventorySlot = -1;
        activeHotbarSlot = hotbarSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void startLegitUseFromInventory(int inventorySlot, int tempSlot) {
        activeHand = Hand.MAIN_HAND;
        activeInventorySlot = inventorySlot;
        activeHotbarSlot = tempSlot;
        activePreviousSlot = mc.player.getInventory().getSelectedSlot();
        activeStage = 1;
        beginLegitUsePause();
    }

    private void processLegitUse() {
        if (mc.player == null || mc.interactionManager == null) {
            resetState();
            return;
        }

        if (activeStage == 1) {
            beginLegitUsePause();

            Rotation rotation = new Rotation(targetYaw, targetPitch);
            RotationProcess.update(rotation, 360f, 360f, 5, 20);
            mc.player.setYaw(targetYaw);
            mc.player.setPitch(targetPitch);

            if (activeInventorySlot != -1) {
                mc.interactionManager.clickSlot(0, activeInventorySlot, activeHotbarSlot, SlotActionType.SWAP, mc.player);
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
            }

            if (activeHand == Hand.MAIN_HAND && activeHotbarSlot != -1) {
                selectHotbarSlot(activeHotbarSlot);
            }

            activeStage = 2;
            return;
        }

        if (activeStage == 2) {
            beginLegitUsePause();

            Rotation rotation = new Rotation(targetYaw, targetPitch);
            RotationProcess.update(rotation, 360f, 360f, 5, 20);
            mc.player.setYaw(targetYaw);
            mc.player.setPitch(targetPitch);

            mc.interactionManager.interactItem(mc.player, activeHand);
            mc.player.swingHand(activeHand);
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

        if (activeHand == Hand.MAIN_HAND && activePreviousSlot != -1 && activeStage > 0) {
            selectHotbarSlot(activePreviousSlot);
        }

        if (activeInventorySlot != -1 && activeHotbarSlot != -1 && activeStage > 0 && mc.interactionManager != null) {
            mc.interactionManager.clickSlot(0, activeInventorySlot, activeHotbarSlot, SlotActionType.SWAP, mc.player);
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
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

        if (mc.player == null || mc.player.networkHandler == null) return;

        mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, false, false)));

        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
    }

    private void restoreMovementInput() {
        if (mc.player != null && mc.player.networkHandler != null && mc.player.input != null) {
            mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(mc.player.input.playerInput));
        }
    }

    private void selectHotbarSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.player == null || mc.player.networkHandler == null) return;

        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private int findTemporaryHotbarSlot() {
        int fallback = 8;

        for (int slot = 0; slot < 9; slot++) {
            if (slot == mc.player.getInventory().getSelectedSlot()) continue;

            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) return slot;

            if (stack.getUseAction() == UseAction.NONE) {
                fallback = slot;
            }
        }

        return fallback;
    }
}

