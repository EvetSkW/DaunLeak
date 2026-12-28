package daunleak.base.module.impl.player;

import com.mojang.blaze3d.platform.InputConstants;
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
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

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
            Input cur = event.getInput();
            event.setInput(new Input(cur.forward(), cur.backward(), cur.left(), cur.right(), true, cur.shift(), cur.sprint()));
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
        if (mc.player == null || mc.level == null) {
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
                if (mc.options != null && mc.options.keyJump != null) {
                    if (!InputConstants.isKeyDown(mc.options.keyJump.getDefaultKey().getValue())) {
                        mc.options.keyJump.setDown(false);
                    }
                }
            }
        }

        if (this.windFlightActive) {
            if (mc.player.onGround()) {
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

        double currentY = mc.player.getDeltaMovement().y;

        if (mc.player.onGround()) {
            mc.player.jumpFromGround();
            // Если в этом тике уже наложен импульс от взрыва:
            if (currentY > 0.1) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, currentY + 0.42, mc.player.getDeltaMovement().z);
            }
        } else {
            // Если игрок только что оторвался взрывом:
            if (currentY > 0.1 && currentY < 3.0) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, currentY + 0.42, mc.player.getDeltaMovement().z);
            }
        }

        if (mc.options.keyJump != null) {
            mc.options.keyJump.setDown(true);
        }
        this.windJumpTicks = 5;
        this.windFlightActive = true;
        this.windFlightWasAirborne = false;

        Input currentInput = mc.player.input != null && mc.player.input.keyPresses != null
                ? mc.player.input.keyPresses
                : new Input(false, false, false, false, false, false, false);

        Input jumpInput = new Input(
                currentInput.forward(),
                currentInput.backward(),
                currentInput.left(),
                currentInput.right(),
                true,
                currentInput.shift(),
                currentInput.sprint()
        );

        if (mc.player.input != null) {
            mc.player.input.keyPresses = jumpInput;
        }
        if (mc.player.connection != null) {
            mc.player.connection.send(new ServerboundPlayerInputPacket(jumpInput));
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player == null) return;

        if (event.isSend()) {
            if (event.getPacket() instanceof ServerboundUseItemPacket packet) {
                ItemStack stackInHand = mc.player.getItemInHand(packet.hand());
                if (stackInHand.is(Items.WIND_CHARGE)) {
                    float pitch = 90.0F;

                    event.setPacket(new ServerboundUseItemPacket(
                            packet.hand(),
                            packet.sequence(),
                            mc.player.getYRot(),
                            pitch
                    ));

                    onWindChargeLaunch();
                }
            }
        } else {
            if (packetSync.getValue() && this.windChargePending) {
                if (event.getPacket() instanceof ClientboundExplodePacket explosionPacket) {
                    Vec3 center = explosionPacket.center();
                    double distSq = mc.player.distanceToSqr(center.x, center.y, center.z);
                    if (distSq < 25.0) {
                        performWindJump();
                        this.windChargePending = false;
                        this.scheduledJumpTicks = 0;
                    }
                } else if (event.getPacket() instanceof ClientboundSetEntityMotionPacket velocityPacket) {
                    if (velocityPacket.id() == mc.player.getId()) {
                        Vec3 vel = velocityPacket.movement();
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
        return this.windFlightActive && mc.player != null && !mc.player.onGround();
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
        if (this.windJumpTicks > 0 && mc.options != null && mc.options.keyJump != null) {
            if (!InputConstants.isKeyDown(mc.options.keyJump.getDefaultKey().getValue())) {
                mc.options.keyJump.setDown(false);
            }
        }
        resetWindFlight();
        super.onDisable();
    }
}
