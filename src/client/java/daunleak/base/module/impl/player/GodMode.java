package daunleak.base.module.impl.player;

import com.mojang.authlib.GameProfile;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.math.InvUtil;
import daunleak.base.utils.notification.NotificationManager;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.UUID;

@ModuleInfo(
        name = "GodMode",
        desc = "Десинк-бессмертие: бег обычным игроком с телом на origin и выходом через хорус",
        category = Category.PLAYER
)
public class GodMode extends Module {

    public static GodMode get() {
        return Instance.get(GodMode.class);
    }

    public enum State {
        WAITING,
        ACTIVE,
        EATING_CHORUS
    }

    public final SliderSetting waitSeconds = new SliderSetting(this, "Ожидание (сек)", 7.0F, 1.0F, 15.0F, 0.5F);
    public final BooleanSetting autoChorus = new BooleanSetting(this, "Авто-Хорус при выходе", true);
    public final BooleanSetting cancelDamage = new BooleanSetting(this, "Блокировать урон", true);
    public final BooleanSetting timerDisplay = new BooleanSetting(this, "Отображать статус", true);

    private OtherClientPlayerEntity fakePlayer;
    private long enableTime;
    private Vec3d origin;
    private State state = State.WAITING;

    private int previousSlot = -1;
    private int chorusInventorySlot = -1;
    private int chorusHotbarSlot = -1;
    private int eatingTicks = 0;
    private boolean isCleaningUp = false;
    private boolean isSilent = false;

    private void sendSilentPacket(Packet<?> packet) {
        if (mc.getNetworkHandler() == null || packet == null) return;
        this.isSilent = true;
        try {
            mc.getNetworkHandler().sendPacket(packet);
        } finally {
            this.isSilent = false;
        }
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.world == null) {
            this.setEnabled(false);
            return;
        }

        this.origin = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        this.enableTime = System.currentTimeMillis();
        this.state = State.WAITING;
        this.eatingTicks = 0;
        this.isCleaningUp = false;
        this.isSilent = false;
        this.previousSlot = -1;
        this.chorusInventorySlot = -1;
        this.chorusHotbarSlot = -1;

        // Создаем фейк-игрока на месте реального тела
        spawnFakePlayer();

        super.onEnable();
    }

    private void spawnFakePlayer() {
        if (mc.player == null || mc.world == null) return;

        GameProfile profile = new GameProfile(
                UUID.fromString("69696969-6969-6969-6969-696969696969"),
                mc.player.getGameProfile().name()
        );
        this.fakePlayer = new OtherClientPlayerEntity(mc.world, profile);
        this.fakePlayer.refreshPositionAndAngles(
                mc.player.getX(),
                mc.player.getY(),
                mc.player.getZ(),
                mc.player.getYaw(),
                mc.player.getPitch()
        );
        this.fakePlayer.setHealth(20.0F);
        this.fakePlayer.setAbsorptionAmount(mc.player.getAbsorptionAmount());
        this.fakePlayer.setStackInHand(Hand.MAIN_HAND, mc.player.getMainHandStack().copy());
        this.fakePlayer.setStackInHand(Hand.OFF_HAND, mc.player.getOffHandStack().copy());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.fakePlayer.equipStack(slot, mc.player.getEquippedStack(slot).copy());
        }

        mc.world.addEntity(this.fakePlayer);
    }

    private void activateActiveMode() {
        this.state = State.ACTIVE;
        NotificationManager.send("GodMode активирован! Можно бегать", NotificationManager.Type.INFO, getCategory().getIcon());
    }

    @Override
    public void onDisable() {
        if (this.isCleaningUp) {
            super.onDisable();
            return;
        }

        // Если выключают во время активной фазы и включен авто-хорус
        if (this.state == State.ACTIVE && this.autoChorus.getValue() && mc.player != null) {
            if (startEatingChorus()) {
                return;
            }
        }

        cleanupAndFinish();
        super.onDisable();
    }

    private boolean startEatingChorus() {
        if (mc.player == null || mc.interactionManager == null) return false;

        // 1. Проверяем в руках
        if (mc.player.getMainHandStack().isOf(Items.CHORUS_FRUIT) || mc.player.getOffHandStack().isOf(Items.CHORUS_FRUIT)) {
            this.state = State.EATING_CHORUS;
            this.eatingTicks = 0;
            mc.options.useKey.setPressed(true);
            return true;
        }

        // 2. Проверяем хотбар
        int hotbarSlot = InvUtil.findnew(Items.CHORUS_FRUIT, 0, 8);
        if (hotbarSlot != -1) {
            this.previousSlot = mc.player.getInventory().getSelectedSlot();
            this.chorusHotbarSlot = hotbarSlot;
            this.chorusInventorySlot = -1;
            selectHotbarSlot(hotbarSlot);
            this.state = State.EATING_CHORUS;
            this.eatingTicks = 0;
            mc.options.useKey.setPressed(true);
            return true;
        }

        // 3. Проверяем инвентарь
        int invSlot = InvUtil.findnew(Items.CHORUS_FRUIT, 9, 35);
        if (invSlot != -1) {
            this.previousSlot = mc.player.getInventory().getSelectedSlot();
            this.chorusHotbarSlot = this.previousSlot;
            this.chorusInventorySlot = invSlot;

            mc.interactionManager.clickSlot(0, invSlot, this.chorusHotbarSlot, SlotActionType.SWAP, mc.player);
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
            }

            this.state = State.EATING_CHORUS;
            this.eatingTicks = 0;
            mc.options.useKey.setPressed(true);
            return true;
        }

        NotificationManager.send("Плод хоруса не найден!", NotificationManager.Type.WARNING, getCategory().getIcon());
        return false;
    }

    private void cleanupAndFinish() {
        this.isCleaningUp = true;

        if (mc.options != null) {
            mc.options.useKey.setPressed(false);
        }

        // Восстанавливаем слот хотбара
        if (mc.player != null) {
            if (this.chorusInventorySlot != -1 && this.chorusHotbarSlot != -1 && mc.interactionManager != null) {
                mc.interactionManager.clickSlot(0, this.chorusInventorySlot, this.chorusHotbarSlot, SlotActionType.SWAP, mc.player);
                if (mc.player.networkHandler != null) {
                    mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
                }
            }

            if (this.previousSlot != -1) {
                selectHotbarSlot(this.previousSlot);
            }
        }

        // Удаляем фейк-игрока
        if (this.fakePlayer != null && mc.world != null) {
            this.fakePlayer.discard();
            this.fakePlayer = null;
        }

        this.origin = null;
        this.state = State.WAITING;
        this.previousSlot = -1;
        this.chorusInventorySlot = -1;
        this.chorusHotbarSlot = -1;
        this.eatingTicks = 0;

        if (this.isEnabled()) {
            this.setEnabled(false);
        }
        this.isCleaningUp = false;
    }

    private void selectHotbarSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.player == null) return;
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        cleanupAndFinish();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null) return;

        long waitMs = (long) (this.waitSeconds.getValue() * 1000L);
        long elapsed = System.currentTimeMillis() - this.enableTime;

        if (this.state == State.WAITING) {
            // Во время ожидания удерживаем игрока на месте
            if (elapsed >= waitMs) {
                activateActiveMode();
            }
        } else if (this.state == State.ACTIVE) {
            // Поддерживаем бессмертие
            if (this.cancelDamage.getValue()) {
                mc.player.setHealth(20.0F);
            }
            if (this.fakePlayer != null) {
                this.fakePlayer.setHealth(20.0F);
                this.fakePlayer.clearStatusEffects();
            }

            // Если игрок вручную начал кушать хорус
            if (mc.player.isUsingItem() && (mc.player.getMainHandStack().isOf(Items.CHORUS_FRUIT) || mc.player.getOffHandStack().isOf(Items.CHORUS_FRUIT))) {
                this.state = State.EATING_CHORUS;
                this.eatingTicks = 0;
            }
        } else if (this.state == State.EATING_CHORUS) {
            this.eatingTicks++;
            mc.options.useKey.setPressed(true);

            // Поедание хоруса завершено
            if (this.eatingTicks > 36 && !mc.player.isUsingItem()) {
                NotificationManager.send("Хорус съеден, возврат выполнен!", NotificationManager.Type.INFO, getCategory().getIcon());
                cleanupAndFinish();
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.isSilent || mc.player == null) return;

        // 1. Входящие пакеты от сервера
        if (!event.isSend()) {
            Packet<?> packet = event.getPacket();

            // Перехват пакетов отката позиции / телепорта от античита
            if (packet instanceof PlayerPositionLookS2CPacket lookPacket) {
                if (this.state == State.EATING_CHORUS) {
                    // Принимаем телепортацию от съеденного хоруса!
                    NotificationManager.send("Телепортация хорусом успешна!", NotificationManager.Type.INFO, getCategory().getIcon());
                    cleanupAndFinish();
                    return;
                }

                // В фазе ожидания и активного бега: отменяем принудительный откат на землю
                event.cancel();
                sendSilentPacket(new TeleportConfirmC2SPacket(lookPacket.teleportId()));
                sendSilentPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                        mc.player.getYaw(),
                        mc.player.getPitch(),
                        mc.player.isOnGround(),
                        mc.player.horizontalCollision
                ));
                return;
            }

            // Блокируем входящий урон и анимации урона
            if (this.cancelDamage.getValue()) {
                if (packet instanceof HealthUpdateS2CPacket
                        || packet instanceof EntityDamageS2CPacket
                        || packet instanceof ExplosionS2CPacket) {
                    event.cancel();
                } else if (packet instanceof EntityStatusS2CPacket statusPacket) {
                    if (statusPacket.getStatus() == 2 || statusPacket.getStatus() == 33 || statusPacket.getStatus() == 3) {
                        if (this.fakePlayer != null && statusPacket.getEntity(mc.world) == this.fakePlayer) {
                            event.cancel();
                        } else if (statusPacket.getEntity(mc.world) == mc.player) {
                            event.cancel();
                        }
                    }
                }
            }
            return;
        }

        // 2. Исходящие пакеты от клиента к серверу
        Packet<?> packet = event.getPacket();

        if (this.state == State.EATING_CHORUS) {
            if (packet instanceof PlayerInteractItemC2SPacket || packet instanceof UpdateSelectedSlotC2SPacket) {
                return;
            }
        }

        // Преобразуем исходящие пакеты движения в LookAndOnGround:
        // Сервер видит, что клиент жив, подключен и крутит головой, но координаты тела остаются на origin!
        if (packet instanceof PlayerMoveC2SPacket.Full full) {
            event.cancel();
            sendSilentPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                    full.getYaw(mc.player.getYaw()),
                    full.getPitch(mc.player.getPitch()),
                    mc.player.isOnGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof PlayerMoveC2SPacket.PositionAndOnGround) {
            event.cancel();
            sendSilentPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                    mc.player.getYaw(),
                    mc.player.getPitch(),
                    mc.player.isOnGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof PlayerMoveC2SPacket.OnGroundOnly) {
            event.cancel();
            sendSilentPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                    mc.player.getYaw(),
                    mc.player.getPitch(),
                    mc.player.isOnGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof PlayerInteractBlockC2SPacket || packet instanceof PlayerActionC2SPacket) {
            if (this.state != State.EATING_CHORUS) {
                event.cancel();
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || this.origin == null || !this.timerDisplay.getValue()) return;

        long waitMs = (long) (this.waitSeconds.getValue() * 1000L);
        long elapsed = System.currentTimeMillis() - this.enableTime;

        double d = mc.player.getX() - this.origin.x;
        double e2 = mc.player.getY() - this.origin.y;
        double d2 = mc.player.getZ() - this.origin.z;
        double distance = Math.sqrt(d * d + e2 * e2 + d2 * d2);

        float centerX = mc.getWindow().getScaledWidth() / 2.0F;
        float centerY = mc.getWindow().getScaledHeight() / 2.0F - 30.0F;

        if (Fonts.sf_bold != null) {
            if (this.state == State.WAITING) {
                int secondsLeft = (int) Math.ceil((waitMs - elapsed) / 1000.0);
                String waitText = String.format("Ждите %d секунд", Math.max(1, secondsLeft));
                Fonts.sf_bold.drawCentered(waitText, centerX, centerY, 8.0F, new Color(255, 180, 50).getRGB());
            } else if (this.state == State.ACTIVE) {
                String activeText = String.format("GodMode Активен (Дистанция: %.1fм)", distance);
                Fonts.sf_bold.drawCentered(activeText, centerX, centerY, 8.0F, new Color(100, 255, 100).getRGB());
            } else if (this.state == State.EATING_CHORUS) {
                String chorusText = "Кушаем плод хоруса для возврата...";
                Fonts.sf_bold.drawCentered(chorusText, centerX, centerY, 8.0F, new Color(255, 100, 200).getRGB());
            }
        }
    }
}
