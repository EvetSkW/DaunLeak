package daunleak.base.module.impl.movement;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.InputEvent;
import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.impl.combat.AntiBot;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.other.Instance;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.Vec3;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@Getter
@Accessors(fluent = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@ModuleInfo(
        name = "Air Stuck",
        desc = "Заморозка на SpookyTime с гарантированной регистрацией ударов, критами и авто-булавой",
        category = Category.MOVEMENT
)
public class AirStuck extends Module {

    public static AirStuck INSTANCE;

    public static AirStuck getInstance() {
        return Instance.get(AirStuck.class);
    }

    final ModeSetting mode = new ModeSetting(this, "Режим", "SpookyTime", "SpookyTime", "Grim", "FunTime");
    final BooleanSetting autoMace = new BooleanSetting(this, "Авто-булава", true);
    final BooleanSetting autoSmash = new BooleanSetting(this, "Удар булавой", true);
    final BooleanSetting alwaysCrit = new BooleanSetting(this, "Всегда криты", true);
    final BooleanSetting antiTeleport = new BooleanSetting(this, "Анти-телепорт (20с)", true);
    final BooleanSetting restoreSlot = new BooleanSetting(this, "Возврат слота", true);

    Vec3 initialPosition = Vec3.ZERO;
    Vec3 savedVelocity = Vec3.ZERO;
    int originalSlot = -1;
    boolean maceEquipped = false;
    long lastAttackTime = 0L;
    int ticksAlive = 0;
    boolean isSilent = false;

    final Queue<Packet<?>> packets = new ConcurrentLinkedQueue<>();

    public AirStuck() {
        INSTANCE = this;
    }

    private void sendSilentPacket(Packet<?> packet) {
        if (mc.getConnection() == null || packet == null) return;
        isSilent = true;
        try {
            mc.getConnection().send(packet);
        } finally {
            isSilent = false;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        setEnabled(false);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!isEnabled() || mc.player == null) return;
        // Перед отправкой удара высылаем серверу актуальные углы прицела
        sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                mc.player.getYRot(),
                mc.player.getXRot(),
                false,
                mc.player.horizontalCollision
        ));
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null) return;

        ticksAlive++;

        // 1. Полная физическая фиксация персонажа
        if (initialPosition != null && initialPosition != Vec3.ZERO) {
            mc.player.setPosRaw(initialPosition.x, initialPosition.y, initialPosition.z);
        }
        mc.player.setDeltaMovement(0.0, 0.0, 0.0);
        mc.player.setNoGravity(true);

        // 2. Гарантированные серверные критические удары
        if (alwaysCrit.getValue()) {
            mc.player.setOnGround(false);
            if (mc.player.fallDistance < 2.5F) {
                mc.player.fallDistance = 2.5F;
            }
        }

        // 3. Авто-выбор булавы при зависании или падении с высоты
        if (autoMace.getValue() && !isHoldingMace()) {
            int maceSlot = findMaceSlot();
            if (maceSlot != -1) {
                if (originalSlot == -1) {
                    originalSlot = mc.player.getInventory().getSelectedSlot();
                }
                mc.player.getInventory().setSelectedSlot(maceSlot);
                sendSilentPacket(new ServerboundSetCarriedItemPacket(maceSlot));
                maceEquipped = true;
            }
        }

        // 4. Сокрушительный удар булавой (если KillAura не активна)
        if (autoSmash.getValue() && isHoldingMace()) {
            handleMaceAttack();
        }

        // 5. Heartbeat пульс ротаций для поддержания транзакций на сервере
        if (antiTeleport.getValue() && mc.getConnection() != null) {
            if (ticksAlive % 5 == 0) {
                sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                        mc.player.getYRot(),
                        mc.player.getXRot(),
                        false,
                        mc.player.horizontalCollision
                ));
            }
        }
    }

    private void handleMaceAttack() {
        if (mc.player == null || mc.gameMode == null) return;
        if (AttackAura.get() != null && AttackAura.get().isEnabled() && AttackAura.target != null) {
            return;
        }

        if (System.currentTimeMillis() - lastAttackTime < 380L) return;
        if (mc.player.getAttackStrengthScale(0.5F) < 0.9F) return;

        LivingEntity target = findTarget();
        if (target != null && mc.player.distanceTo(target) <= 3.2) {
            // Точный поворот взгляда к цели перед ударом для прохождения Raytrace/Reach проверки
            Vec3 eyePos = mc.player.getEyePosition();
            Vec3 targetCenter = target.getBoundingBox().getCenter();
            Vec3 diff = targetCenter.subtract(eyePos);
            double distH = Math.hypot(diff.x, diff.z);
            float targetYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
            float targetPitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(diff.y, distH)), -90F, 90F);

            sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                    targetYaw,
                    targetPitch,
                    false,
                    mc.player.horizontalCollision
            ));

            boolean wasSprinting = mc.player.isSprinting();
            if (wasSprinting) {
                mc.player.setSprinting(false);
                sendSilentPacket(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
            }

            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            lastAttackTime = System.currentTimeMillis();

            if (wasSprinting) {
                mc.player.setSprinting(true);
            }
        }
    }

    private LivingEntity findTarget() {
        if (AttackAura.target != null && isValidTarget(AttackAura.target)) {
            return AttackAura.target;
        }

        LivingEntity best = null;
        double bestDistSq = 10.24; // 3.2 blocks max

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living == mc.player || !living.isAlive()) continue;
            if (!isValidTarget(living)) continue;

            double distSq = mc.player.distanceToSqr(living);
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = living;
            }
        }

        return best;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity == null || !entity.isAlive() || entity == mc.player) return false;
        if (entity instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) return false;
            if (AntiBot.BOT_LIST.contains(player.getUUID())) return false;
            if (Client.get().friendManager().isFriend(player.getName().getString())) return false;
            return true;
        }
        return entity instanceof Enemy || entity instanceof Mob;
    }

    private boolean isHoldingMace() {
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandItem();
        if (stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    private int findMaceSlot() {
        if (mc.player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) return i;
            String name = stack.getHoverName().getString().toLowerCase();
            if (name.contains("булава") || name.contains("mace")) return i;
        }
        return -1;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (isSilent || !isEnabled() || mc.player == null) return;

        // Перехват входящих пакетов отката (GrimAC / SpookyTime 20-sec setback bypass)
        if (event.getType() == EventPacket.Type.RECEIVE) {
            if (event.getPacket() instanceof ClientboundPlayerPositionPacket lookPacket) {
                if (antiTeleport.getValue() && (mode.is("SpookyTime") || mode.is("Grim"))) {
                    event.cancel();
                    sendSilentPacket(new ServerboundAcceptTeleportationPacket(lookPacket.id(), lookPacket.change().position().x, lookPacket.change().position().y, lookPacket.change().position().z, lookPacket.change().yRot(), lookPacket.change().xRot()));
                    sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                            mc.player.getYRot(),
                            mc.player.getXRot(),
                            false,
                            mc.player.horizontalCollision
                    ));
                }
            }
            return;
        }

        // Перехват исходящих пакетов движения
        if (event.isSend()) {
            Packet<?> packet = event.getPacket();

            if (mode.is("SpookyTime") || mode.is("Grim")) {
                if (packet instanceof ServerboundMovePlayerPacket.PosRot full) {
                    event.cancel();
                    sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                            full.getYRot(mc.player.getYRot()),
                            full.getXRot(mc.player.getXRot()),
                            false,
                            full.horizontalCollision()
                    ));
                } else if (packet instanceof ServerboundMovePlayerPacket.Pos) {
                    event.cancel();
                    sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                            mc.player.getYRot(),
                            mc.player.getXRot(),
                            false,
                            mc.player.horizontalCollision
                    ));
                } else if (packet instanceof ServerboundMovePlayerPacket.StatusOnly) {
                    event.cancel();
                    sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                            mc.player.getYRot(),
                            mc.player.getXRot(),
                            false,
                            mc.player.horizontalCollision
                    ));
                } else if (packet instanceof ServerboundMovePlayerPacket.Rot look) {
                    // Всегда удерживаем onGround = false для гарантированных критов
                    if (look.isOnGround()) {
                        event.cancel();
                        sendSilentPacket(new ServerboundMovePlayerPacket.Rot(
                                look.getYRot(mc.player.getYRot()),
                                look.getXRot(mc.player.getXRot()),
                                false,
                                look.horizontalCollision()
                        ));
                    }
                }
            } else if (mode.is("FunTime")) {
                if (packet instanceof ServerboundMovePlayerPacket) {
                    event.cancel();
                } else {
                    packets.add(packet);
                    event.cancel();
                }
            }
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (!isEnabled() || mc.player == null) return;
        event.setMovement(Vec3.ZERO);
        mc.player.setDeltaMovement(Vec3.ZERO);
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (!isEnabled() || mc.player == null) return;
        event.setForward(0.0F);
        event.setStrafe(0.0F);
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!isEnabled() || mc.player == null) return;
        event.inputNone();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        ticksAlive = 0;
        packets.clear();
        maceEquipped = false;
        originalSlot = -1;
        isSilent = false;

        if (mc.player != null) {
            initialPosition = new Vec3(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            savedVelocity = mc.player.getDeltaMovement();
            mc.player.setNoGravity(true);
            mc.player.setDeltaMovement(0.0, 0.0, 0.0);

            if (alwaysCrit.getValue()) {
                mc.player.setOnGround(false);
                mc.player.fallDistance = Math.max(mc.player.fallDistance, 2.5F);
            }

            if (autoMace.getValue() && !isHoldingMace()) {
                int maceSlot = findMaceSlot();
                if (maceSlot != -1) {
                    originalSlot = mc.player.getInventory().getSelectedSlot();
                    mc.player.getInventory().setSelectedSlot(maceSlot);
                    sendSilentPacket(new ServerboundSetCarriedItemPacket(maceSlot));
                    maceEquipped = true;
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        ticksAlive = 0;

        if (!packets.isEmpty()) {
            for (Packet<?> packet : packets) {
                sendSilentPacket(packet);
            }
            packets.clear();
        }

        if (mc.player != null) {
            mc.player.setNoGravity(false);
            if (savedVelocity != null) {
                mc.player.setDeltaMovement(savedVelocity);
            }

            if (restoreSlot.getValue() && maceEquipped && originalSlot != -1 && originalSlot < 9) {
                mc.player.getInventory().setSelectedSlot(originalSlot);
                sendSilentPacket(new ServerboundSetCarriedItemPacket(originalSlot));
            }
        }

        maceEquipped = false;
        originalSlot = -1;
        initialPosition = Vec3.ZERO;
        isSilent = false;
    }
}
