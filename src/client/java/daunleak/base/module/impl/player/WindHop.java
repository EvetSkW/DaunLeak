package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.InputEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.movement.MaceHelper;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

@ModuleInfo(
        name = "Wind Hop",
        desc = "Автоматически подлетает на стабильно максимальную высоту от заряда ветра",
        category = Category.PLAYER
)
public class WindHop extends Module {

    public final BooleanSetting packetSync = new BooleanSetting(this, "Синхронизация с взрывом", true);
    public final SliderSetting delayTicks = new SliderSetting(this, "Задержка (тики)", 2.0F, 0.0F, 5.0F, 1.0F);

    private boolean windChargePending = false;
    private int windChargePendingTicks = 0;
    private long lastLaunchTime = 0L;

    private int scheduledJumpTicks = 0;
    private int windJumpTicks = 0;
    private boolean windFlightActive = false;
    private boolean windFlightWasAirborne = false;

    public static WindHop get() {
        return Instance.get(WindHop.class);
    }

    public WindHop() {}

    public void onWindChargeLaunch() {
        long now = System.currentTimeMillis();
        if (now - lastLaunchTime < 150L) {
            return;
        }
        lastLaunchTime = now;
        this.windChargePending = true;
        this.windChargePendingTicks = 15; // Таймаут ~750мс на получение пакета от сервера

        int delay = Math.round(delayTicks.getValue());
        if (delay <= 0) {
            performWindJump();
            this.windChargePending = false;
        } else {
            this.scheduledJumpTicks = delay;
        }

        MaceHelper maceHelper = MaceHelper.get();
        if (maceHelper != null && maceHelper.isEnabled()) {
            if (mc.player != null) {
                maceHelper.onWindChargeUsed(mc.player.getInventory().getSelectedSlot());
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.windJumpTicks > 0 && mc.player != null) {
            PlayerInput cur = event.getInput();
            event.setInput(new PlayerInput(cur.forward(), cur.backward(), cur.left(), cur.right(), true, cur.sneak(), cur.sprint()));
        }
    }

    @EventHandler
    public void onInputDirect(InputEvent event) {
        if (this.windJumpTicks > 0 && mc.player != null) {
            event.setJumping(true);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null) {
            resetWindFlight();
            return;
        }

        if (this.windChargePendingTicks > 0) {
            this.windChargePendingTicks--;
            if (this.windChargePendingTicks == 0) {
                this.windChargePending = false;
            }
        }

        if (this.scheduledJumpTicks > 0) {
            this.scheduledJumpTicks--;
            if (this.scheduledJumpTicks == 0) {
                performWindJump();
                this.windChargePending = false;
            }
        }

        if (this.windJumpTicks > 0) {
            this.windJumpTicks--;
            if (this.windJumpTicks == 0) {
                if (mc.options != null && mc.options.jumpKey != null) {
                    if (!InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode())) {
                        mc.options.jumpKey.setPressed(false);
                    }
                }
            }
        }

        if (this.windFlightActive) {
            if (mc.player.isOnGround()) {
                if (this.windFlightWasAirborne) {
                    this.windFlightActive = false;
                    this.windFlightWasAirborne = false;
                }
            } else {
                this.windFlightWasAirborne = true;
            }
        }
    }

    public void performWindJump() {
        if (mc.player == null || mc.options == null) return;

        double currentY = mc.player.getVelocity().y;

        if (mc.player.isOnGround()) {
            mc.player.jump();
            // Если в этом тике уже наложен импульс от взрыва:
            if (currentY > 0.1) {
                mc.player.setVelocity(mc.player.getVelocity().x, currentY + 0.42, mc.player.getVelocity().z);
            }
        } else {
            // Если игрок только что оторвался взрывом:
            if (currentY > 0.1 && currentY < 3.0) {
                mc.player.setVelocity(mc.player.getVelocity().x, currentY + 0.42, mc.player.getVelocity().z);
            }
        }

        if (mc.options.jumpKey != null) {
            mc.options.jumpKey.setPressed(true);
        }
        this.windJumpTicks = 5;
        this.windFlightActive = true;
        this.windFlightWasAirborne = false;

        PlayerInput currentInput = mc.player.input != null && mc.player.input.playerInput != null
                ? mc.player.input.playerInput
                : new PlayerInput(false, false, false, false, false, false, false);

        PlayerInput jumpInput = new PlayerInput(
                currentInput.forward(),
                currentInput.backward(),
                currentInput.left(),
                currentInput.right(),
                true,
                currentInput.sneak(),
                currentInput.sprint()
        );

        if (mc.player.input != null) {
            mc.player.input.playerInput = jumpInput;
        }
        if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(jumpInput));
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player == null) return;

        if (event.isSend()) {
            if (event.getPacket() instanceof PlayerInteractItemC2SPacket packet) {
                ItemStack stackInHand = mc.player.getStackInHand(packet.getHand());
                if (stackInHand.isOf(Items.WIND_CHARGE)) {
                    float pitch = 90.0F;

                    event.setPacket(new PlayerInteractItemC2SPacket(
                            packet.getHand(),
                            packet.getSequence(),
                            mc.player.getYaw(),
                            pitch
                    ));

                    onWindChargeLaunch();
                }
            }
        } else {
            if (packetSync.getValue() && this.windChargePending) {
                if (event.getPacket() instanceof ExplosionS2CPacket explosionPacket) {
                    Vec3d center = explosionPacket.center();
                    double distSq = mc.player.squaredDistanceTo(center.x, center.y, center.z);
                    if (distSq < 25.0) {
                        performWindJump();
                        this.windChargePending = false;
                        this.scheduledJumpTicks = 0;
                    }
                } else if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket velocityPacket) {
                    if (velocityPacket.getEntityId() == mc.player.getId()) {
                        Vec3d vel = velocityPacket.getVelocity();
                        if (vel.y > 0.15) {
                            performWindJump();
                            this.windChargePending = false;
                            this.scheduledJumpTicks = 0;
                        }
                    }
                }
            }
        }
    }

    public boolean isWindFallActive() {
        return this.windFlightActive && mc.player != null && !mc.player.isOnGround();
    }

    private void resetWindFlight() {
        this.scheduledJumpTicks = 0;
        this.windJumpTicks = 0;
        this.windFlightActive = false;
        this.windFlightWasAirborne = false;
        this.windChargePending = false;
        this.windChargePendingTicks = 0;
    }

    @Override
    public void onDisable() {
        if (this.windJumpTicks > 0 && mc.options != null && mc.options.jumpKey != null) {
            if (!InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode())) {
                mc.options.jumpKey.setPressed(false);
            }
        }
        resetWindFlight();
        super.onDisable();
    }
}
