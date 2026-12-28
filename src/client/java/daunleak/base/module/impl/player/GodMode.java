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
import java.awt.Color;
import java.util.UUID;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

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

    private RemotePlayer fakePlayer;
    private long enableTime;
    private Vec3 origin;
    private State state = State.WAITING;

    private int previousSlot = -1;
    private int chorusInventorySlot = -1;
    private int chorusHotbarSlot = -1;
    private int eatingTicks = 0;
    private boolean isCleaningUp = false;
    private boolean isSilent = false;

    private void sendSilentPacket(Packet<?> packet) {
        if (mc.getConnection() == null || packet == null) return;
        this.isSilent = true;
        try {
            mc.getConnection().send(packet);
        } finally {
            this.isSilent = false;
        }
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.level == null) {
            this.setEnabled(false);
            return;
        }

        this.origin = new Vec3(mc.player.getX(), mc.player.getY(), mc.player.getZ());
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
        if (mc.player == null || mc.level == null) return;

        GameProfile profile = new GameProfile(
                UUID.fromString("69696969-6969-6969-6969-696969696969"),
                mc.player.getGameProfile().name()
        );
        this.fakePlayer = new RemotePlayer(mc.level, profile);
        this.fakePlayer.snapTo(
                mc.player.getX(),
                mc.player.getY(),
                mc.player.getZ(),
                mc.player.getYRot(),
                mc.player.getXRot()
        );
        this.fakePlayer.setHealth(20.0F);
        this.fakePlayer.setAbsorptionAmount(mc.player.getAbsorptionAmount());
        this.fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, mc.player.getMainHandItem().copy());
        this.fakePlayer.setItemInHand(InteractionHand.OFF_HAND, mc.player.getOffhandItem().copy());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.fakePlayer.setItemSlot(slot, mc.player.getItemBySlot(slot).copy());
        }

        mc.level.addEntity(this.fakePlayer);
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
        if (mc.player == null || mc.gameMode == null) return false;

        // 1. Проверяем в руках
        if (mc.player.getMainHandItem().is(Items.CHORUS_FRUIT) || mc.player.getOffhandItem().is(Items.CHORUS_FRUIT)) {
            this.state = State.EATING_CHORUS;
            this.eatingTicks = 0;
            mc.options.keyUse.setDown(true);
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
            mc.options.keyUse.setDown(true);
            return true;
        }

        // 3. Проверяем инвентарь
        int invSlot = InvUtil.findnew(Items.CHORUS_FRUIT, 9, 35);
        if (invSlot != -1) {
            this.previousSlot = mc.player.getInventory().getSelectedSlot();
            this.chorusHotbarSlot = this.previousSlot;
            this.chorusInventorySlot = invSlot;

            mc.gameMode.handleContainerInput(0, invSlot, this.chorusHotbarSlot, ContainerInput.SWAP, mc.player);
            if (mc.player.connection != null) {
                mc.player.connection.send(new ServerboundContainerClosePacket(0));
            }

            this.state = State.EATING_CHORUS;
            this.eatingTicks = 0;
            mc.options.keyUse.setDown(true);
            return true;
        }

        NotificationManager.send("Плод хоруса не найден!", NotificationManager.Type.WARNING, getCategory().getIcon());
        return false;
    }

    private void cleanupAndFinish() {
        this.isCleaningUp = true;

        if (mc.options != null) {
            mc.options.keyUse.setDown(false);
        }

        // Восстанавливаем слот хотбара
        if (mc.player != null) {
            if (this.chorusInventorySlot != -1 && this.chorusHotbarSlot != -1 && mc.gameMode != null) {
                mc.gameMode.handleContainerInput(0, this.chorusInventorySlot, this.chorusHotbarSlot, ContainerInput.SWAP, mc.player);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundContainerClosePacket(0));
                }
            }

            if (this.previousSlot != -1) {
                selectHotbarSlot(this.previousSlot);
            }
        }

        // Удаляем фейк-игрока
        if (this.fakePlayer != null && mc.level != null) {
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
        if (mc.player.connection != null) {
            mc.player.connection.send(new ServerboundSetCarriedItemPacket(slot));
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
                this.fakePlayer.removeAllEffects();
            }

            // Если игрок вручную начал кушать хорус
            if (mc.player.isUsingItem() && (mc.player.getMainHandItem().is(Items.CHORUS_FRUIT) || mc.player.getOffhandItem().is(Items.CHORUS_FRUIT))) {
                this.state = State.EATING_CHORUS;
                this.eatingTicks = 0;
            }
        } else if (this.state == State.EATING_CHORUS) {
            this.eatingTicks++;
            mc.options.keyUse.setDown(true);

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
            if (packet instanceof ClientboundPlayerPositionPacket lookPacket) {
                if (this.state == State.EATING_CHORUS) {
                    // Принимаем телепортацию от съеденного хоруса!
                    NotificationManager.send("Телепортация хорусом успешна!", NotificationManager.Type.INFO, getCategory().getIcon());
                    cleanupAndFinish();
                    return;
                }

                // В фазе ожидания и активного бега: отменяем принудительный откат на землю
                event.cancel();
                sendSilentPacket(new ServerboundAcceptTeleportationPacket(lookPacket.id(), lookPacket.change().position().x, lookPacket.change().position().y, lookPacket.change().position().z, lookPacket.change().yRot(), lookPacket.change().xRot()));
                sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                        mc.player.getYRot(),
                        mc.player.getXRot(),
                        mc.player.onGround(),
                        mc.player.horizontalCollision
                ));
                return;
            }

            // Блокируем входящий урон и анимации урона
            if (this.cancelDamage.getValue()) {
                if (packet instanceof ClientboundSetHealthPacket
                        || packet instanceof ClientboundDamageEventPacket
                        || packet instanceof ClientboundExplodePacket) {
                    event.cancel();
                } else if (packet instanceof ClientboundEntityEventPacket statusPacket) {
                    if (statusPacket.getEventId() == 2 || statusPacket.getEventId() == 33 || statusPacket.getEventId() == 3) {
                        if (this.fakePlayer != null && statusPacket.getEntity(mc.level) == this.fakePlayer) {
                            event.cancel();
                        } else if (statusPacket.getEntity(mc.level) == mc.player) {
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
            if (packet instanceof ServerboundUseItemPacket || packet instanceof ServerboundSetCarriedItemPacket) {
                return;
            }
        }

        // Преобразуем исходящие пакеты движения в LookAndOnGround:
        // Сервер видит, что клиент жив, подключен и крутит головой, но координаты тела остаются на origin!
        if (packet instanceof ServerboundMovePlayerPacket.PosRot full) {
            event.cancel();
            sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                    full.getYRot(mc.player.getYRot()),
                    full.getXRot(mc.player.getXRot()),
                    mc.player.onGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof ServerboundMovePlayerPacket.Pos) {
            event.cancel();
            sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                    mc.player.getYRot(),
                    mc.player.getXRot(),
                    mc.player.onGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof ServerboundMovePlayerPacket.StatusOnly) {
            event.cancel();
            sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                    mc.player.getYRot(),
                    mc.player.getXRot(),
                    mc.player.onGround(),
                    mc.player.horizontalCollision
            ));
        } else if (packet instanceof ServerboundUseItemOnPacket || packet instanceof ServerboundPlayerActionPacket) {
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

        float centerX = mc.getWindow().getGuiScaledWidth() / 2.0F;
        float centerY = mc.getWindow().getGuiScaledHeight() / 2.0F - 30.0F;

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
