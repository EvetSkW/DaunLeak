package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.other.TimerUtil;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.phys.Vec3;
import daunleak.base.utils.math.InputCodes;

@ModuleInfo(
        name = "GrimGlide",
        desc = "Ну типо пиздуй нахуй",
        category = Category.MOVEMENT,
        key = InputCodes.KEY_R
)
public class GrimGlide extends Module {

    public static final GrimGlide INSTANCE = new GrimGlide();

    public final ModeSetting mode = new ModeSetting(this, "Бесконечный RW", "Бесконечный RW", "SlimeWorld");

    private int flagTicks;
    private int ticksTwo;
    private final TimerUtil glideTicks = new TimerUtil();



    public static boolean isGlideFlyActive() {
        if (mc.player != null && mc.player.isFallFlying()) {
            return INSTANCE != null && INSTANCE.isEnabled();
        }
        return false;
    }

    private static void blockEating() {
        if (mc.player != null) {
            if (mc.player.isUsingItem()) {
                if (isConsumableUse(mc.player.getUseItem().getUseAnimation())) {
                    if (mc.gameMode != null) {
                        mc.gameMode.releaseUsingItem(mc.player);
                    }
                }
            }
            mc.options.keyUse.setDown(false);
        }
    }

    private static boolean isConsumableUse(ItemUseAnimation action) {
        return action == ItemUseAnimation.EAT || action == ItemUseAnimation.DRINK;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && mode.is("Бесконечный RW")) {
            if (event.getType() == EventPacket.Type.RECEIVE && event.getPacket() instanceof ClientboundPlayerPositionPacket) {
                flagTicks = 2;
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (flagTicks > 0) {
            --flagTicks;
        }
        if (isGlideFlyActive()) {
            blockEating();
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null || mc.level == null) {
            return;
        }

        if (mode.is("Бесконечный RW")) {
            if (!mc.player.isFallFlying()) {
                return;
            }

            Vec3 oldVelocity = mc.player.getDeltaMovement();
            Vec3 lookVec = mc.player.calculateViewVector(mc.player.getXRot(), mc.player.getYRot());
            float pitchRad = mc.player.getXRot() * ((float) Math.PI / 180F);
            double horizontalLook = Math.sqrt(lookVec.x * lookVec.x + lookVec.z * lookVec.z);
            double horizontalSpeed = Math.sqrt(oldVelocity.x * oldVelocity.x + oldVelocity.z * oldVelocity.z);

            double gravity = 0.08;
            if (oldVelocity.y <= 0.0 && mc.player.hasEffect(MobEffects.SLOW_FALLING)) {
                gravity = Math.min(0.08, 0.01);
            }

            double pitchFactor = Mth.square(Math.cos(pitchRad));
            oldVelocity = oldVelocity.add(0.0, gravity * (-1.0 + pitchFactor * 0.75), 0.0);
            if (oldVelocity.y < 0.0 && horizontalLook > 0.0) {
                double lift = oldVelocity.y * -0.1 * pitchFactor;
                oldVelocity = oldVelocity.add(lookVec.x * lift / horizontalLook, lift, lookVec.z * lift / horizontalLook);
            }

            if (pitchRad < 0.0F && horizontalLook > 0.0) {
                double dive = horizontalSpeed * (-Mth.sin(pitchRad)) * 0.04;
                oldVelocity = oldVelocity.add(-lookVec.x * dive / horizontalLook, dive * 3.2, -lookVec.z * dive / horizontalLook);
            }

            if (horizontalLook > 0.0) {
                oldVelocity = oldVelocity.add(
                        (lookVec.x / horizontalLook * horizontalSpeed - oldVelocity.x) * 0.1,
                        0.0,
                        (lookVec.z / horizontalLook * horizontalSpeed - oldVelocity.z) * 0.1);
            }

            double yaw = Math.toRadians(mc.player.getYRot());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            if (flagTicks >= 1) {
                double boost = 0.09;
                event.setMovement(oldVelocity.multiply(0.99, 0.98, 0.99)
                        .add(forwardX * boost, 0.03, forwardZ * boost));
            } else {
                event.setMovement(oldVelocity.multiply(0.3, 0.3, 0.3));
            }
        } else if (mode.is("SlimeWorld")) {
            if (mc.player.isFallFlying()) {
                ++ticksTwo;
                Vec3 pos = mc.player.position();
                float yaw = mc.player.getYRot();
                double speedBase = 0.087;
                double currentMotion = getPlayerSpeed();
                double speedLimit = 100.0;
                if (currentMotion >= speedLimit) {
                    speedBase = 0.0;
                }

                double dx = -Math.sin(Math.toRadians(yaw)) * speedBase;
                double dz = Math.cos(Math.toRadians(yaw)) * speedBase;
                float randomMultiplier = (float) (1.5 + Math.random() * 0.2);
                mc.player.setDeltaMovement(dx * randomMultiplier, mc.player.getDeltaMovement().y - 0.02, dz * randomMultiplier);
                if (glideTicks.finished(50.0f)) {
                    mc.player.setPos(pos.x + dx, pos.y, pos.z + dz);
                    glideTicks.reset();
                }

                mc.player.setDeltaMovement(dx * randomMultiplier, mc.player.getDeltaMovement().y + 0.016, dz * randomMultiplier);
                if (event.getMovement() != null) {
                    event.setMovement(event.getMovement().add(dx, 0, dz));
                }
            }
        }
    }

    private double getPlayerSpeed() {
        if (mc.player == null) {
            return 0.0;
        }
        double deltaX = mc.player.getX() - mc.player.getX();
        double deltaZ = mc.player.getZ() - mc.player.getZ();
        return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) * 20.0;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        flagTicks = 0;
        ticksTwo = 0;
        glideTicks.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        flagTicks = 0;
        ticksTwo = 0;
        blockEating();
    }
}
