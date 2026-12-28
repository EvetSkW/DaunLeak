package daunleak.base.module.impl.combat;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventLook;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.utils.aura.BoxPoints;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Aim Assist",
        desc = "Автоприцел наводит прицел на врагов с симуляцией движений человека",
        category = Category.COMBAT
)
public class AimBot extends Module {

    public ModeSetting mode = new ModeSetting(this, "Режим", "Обычный", "Нейро");

    public BooleanSetting player = new BooleanSetting(this, "Атаковать игроков", true);
    public BooleanSetting golyPlayer = new BooleanSetting(this, "Атаковать голых (без брони)", true);
    public BooleanSetting mobs = new BooleanSetting(this, "Атаковать мобов", false);
    public BooleanSetting friend = new BooleanSetting(this, "Атаковать друзей", false);

    public SliderSetting speed = new SliderSetting(this, "Плавность по горизонтали", 0.08F,
            0.01F, 1.0F, 0.01F)  .setVisible(() -> mode.is("Обычный"));

    public SliderSetting speed2 = new SliderSetting(this, "Плавность по вертикали", 0.08F,
            0.00F, 1.0F, 0.01F)  .setVisible(() -> mode.is("Обычный"));

    public BooleanSetting onlyHelpToInput = new BooleanSetting(this, "Умная остановка (не дергать при наведении)"
            , true)  .setVisible(() -> mode.is("Обычный"));

    public BooleanSetting DynamicSpeed = new BooleanSetting(this, "Умная скорость (Реализм)", true)  .setVisible(() -> mode.is("Обычный"));

    public SliderSetting attackSpeedBoost = new SliderSetting(this, "Доводка при ударе (Множитель)",
            1.5F, 1.0F, 3.0F, 0.1F)  .setVisible(() -> mode.is("Обычный") && DynamicSpeed.getValue());

    public SliderSetting speedRandomness = new SliderSetting(this, "Случайное изменение скорости",
            0.02F, 0.00F, 0.1F, 0.01F)  .setVisible(() -> mode.is("Обычный") && DynamicSpeed.getValue());

    public BooleanSetting useNoise = new BooleanSetting(this, "Дрожание прицела (Шум)", true)  .setVisible(() -> mode.is("Обычный"));

    public SliderSetting noiseStrength = new SliderSetting(this, "Сила дрожания", 0.5F, 0.1F,
            3.0F, 0.1F)  .setVisible(() -> mode.is("Обычный") &&useNoise.getValue());

    public SliderSetting noiseSpeed = new SliderSetting(this, "Скорость дрожания", 0.3F, 0.1F,
            1.0F, 0.05F)   .setVisible(() -> mode.is("Обычный") &&useNoise.getValue());

    public SliderSetting neuroHumanity = new SliderSetting(this, "Нейро человечность", 0.65F, 0.0F, 1.0F, 0.05F)
            .setVisible(() -> mode.is("Нейро"));
    public SliderSetting neuroReaction = new SliderSetting(this, "Нейро реакция", 120, 20, 300, 10)
            .setVisible(() -> mode.is("Нейро"));
    public SliderSetting neuroMaxMouse = new SliderSetting(this, "Нейро скорость мыши", 8.0F, 1.0F, 24.0F, 0.5F)
            .setVisible(() -> mode.is("Нейро"));

    public static LivingEntity target;
    private float noiseX = 0;
    private float noiseY = 0;
    private double mouseVelocityX = 0;
    private double mouseVelocityY = 0;
    private double aimOffsetX = 0;
    private double aimOffsetY = 0.5;
    private double aimOffsetZ = 0;
    private long nextAimPointUpdate = 0;
    private long reactionUntil = 0;
    private int lastTargetId = -1;
    private long neuroCurveStart = 0;
    private double neuroCurveSide = 1.0;
    private double neuroCurveStrength = 0.0;

    @EventHandler
    public void onEvent(EventUpdate eventUpdate) {
        if ((target == null || !isValidTarget(target))) {
            updateTarget();
        }

        if(AttackAura.get().typeRotation.is("TriggerBot") && AttackAura.get().isEnabled()) {
            target = AttackAura.target;
        }

        if (target == null || mc.player == null || mc.level == null) {
            target = null;

            return;
        }
    }

    @EventHandler
    public void onEvent(EventDisplay eventUpdate) {

        if (mode.is("Нейро")) {
            return;
        }

        if (target != null && mc.player != null && mc.level != null && (!onlyHelpToInput.getValue() || !RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), 3, target))) {
            Vec3 vec = BoxPoints.getBestVector3dOnEntityBox(target.getBoundingBox(),false
            ).subtract(mc.player.getEyePosition()).normalize();

            if (useNoise.getValue()) {
                float maxNoise = noiseStrength.getValue();
                float noiseStep = noiseSpeed.getValue();

                noiseX += (float) (ThreadLocalRandom.current().nextDouble(-noiseStep, noiseStep));
                noiseY += (float) (ThreadLocalRandom.current().nextDouble(-noiseStep, noiseStep));

                noiseX = Mth.clamp(noiseX, -maxNoise, maxNoise);
                noiseY = Mth.clamp(noiseY, -maxNoise, maxNoise);
            } else {
                noiseX = 0;
                noiseY = 0;
            }

            float finalSpeedX = this.speed.getValue();
            float finalSpeedY = this.speed2.getValue();

            if (DynamicSpeed.getValue()) {

                float randomFactor = (float) ThreadLocalRandom.current().nextDouble(-speedRandomness.getValue(), speedRandomness.getValue());
                finalSpeedX += randomFactor;
                finalSpeedY += randomFactor;

                if (mc.player.isSwinging()) {
                    finalSpeedX *= attackSpeedBoost.getValue();
                    finalSpeedY *= attackSpeedBoost.getValue();
                }

                finalSpeedX = Mth.clamp(finalSpeedX, 0.01F, 1.5F);
                finalSpeedY = Mth.clamp(finalSpeedY, 0.00F, 1.5F);
            }

            float targetYaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z)) + noiseX;
            float currentYaw = mc.player.getYRot();
            float yawDelta = Mth.wrapDegrees(targetYaw - currentYaw);
            float smoothYaw = currentYaw + yawDelta * finalSpeedX;

            mc.player.setYRot(GCD.applyGCD(smoothYaw, currentYaw));

            float targetYaw2 = (float) Mth.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90, 90) + noiseY;
            float currentYaw2 = mc.player.getXRot();
            float yawDelta2 = Mth.wrapDegrees(targetYaw2 - currentYaw2);
            float smoothYaw2 = currentYaw2 + yawDelta2 * finalSpeedY;

            mc.player.setXRot(GCD.applyGCD(smoothYaw2, currentYaw2));
        }
    }

    @EventHandler
    public void onLook(EventLook event) {
        if (!mode.is("Нейро") || target == null || mc.player == null || mc.level == null) {
            resetNeuroMotion();
            return;
        }

        if (!isValidTarget(target)) {
            target = null;
            resetNeuroMotion();
            return;
        }

        if (onlyHelpToInput.getValue() && RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), 3, target)) {
            mouseVelocityX *= 0.55;
            mouseVelocityY *= 0.55;
            return;
        }

        long now = System.currentTimeMillis();
        if (target.getId() != lastTargetId) {
            lastTargetId = target.getId();
            reactionUntil = now + neuroReaction.getValue().longValue()
                    + ThreadLocalRandom.current().nextLong(20L, 90L);
            nextAimPointUpdate = 0;
            neuroCurveStart = now;
            neuroCurveSide = ThreadLocalRandom.current().nextBoolean() ? 1.0 : -1.0;
            neuroCurveStrength = ThreadLocalRandom.current().nextDouble(0.55, 1.35);
            mouseVelocityX *= 0.25;
            mouseVelocityY *= 0.25;
        }

        updateNeuroAimPoint(target, now);
        if (now < reactionUntil) {
            return;
        }

        Vec3 vec = target.position()
                .add(aimOffsetX, target.getBbHeight() * aimOffsetY, aimOffsetZ)
                .subtract(mc.player.getEyePosition());

        float targetYaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
        float targetPitch = (float) Mth.clamp(
                -Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))),
                -90,
                90
        );

        double yawDelta = Mth.wrapDegrees(targetYaw - mc.player.getYRot());
        double pitchDelta = targetPitch - mc.player.getXRot();
        double distance = Math.hypot(yawDelta, pitchDelta);
        if (distance < 0.08) {
            mouseVelocityX *= 0.62;
            mouseVelocityY *= 0.62;
            return;
        }

        double humanity = neuroHumanity.getValue();
        double sensitivityStep = Math.max(0.0001, GCD.getGCDValue());
        double desiredMouseX = yawDelta / sensitivityStep;
        double desiredMouseY = pitchDelta / sensitivityStep;

        double ease = Mth.clamp(distance / 35.0, 0.18, 1.0);
        ease = ease * ease * (3.0 - 2.0 * ease);
        double closeBrake = Mth.clamp(distance / 8.0, 0.22, 1.0);
        double baseGain = (0.07 + 0.21 * ease) * closeBrake * (1.0 - humanity * 0.28);
        double maxMouse = neuroMaxMouse.getValue() * (0.45 + ease * 0.75);

        if (mc.player.isSwinging()) {
            baseGain *= attackSpeedBoost.getValue();
            maxMouse *= 1.25;
        }

        double waveTime = now / 1000.0;
        double tremor = useNoise.getValue() ? noiseStrength.getValue() * 0.035 * humanity : 0.0;
        double driftX = (Math.sin(waveTime * 7.1) + Math.cos(waveTime * 3.7)) * tremor;
        double driftY = (Math.cos(waveTime * 6.4) - Math.sin(waveTime * 2.9)) * tremor;

        double overshoot = Mth.clamp(distance / 90.0, 0.0, 1.0) * humanity;
        desiredMouseX += Math.signum(yawDelta) * overshoot * 0.65;
        desiredMouseY += Math.signum(pitchDelta) * overshoot * 0.35;

        double curveProgress = Mth.clamp((now - neuroCurveStart) / 520.0, 0.0, 1.0);
        double curveEase = Math.sin(curveProgress * Math.PI);
        double curveMouse = curveEase * neuroCurveStrength * humanity * Mth.clamp(distance / 22.0, 0.0, 1.0);
        if (distance > 0.001) {
            desiredMouseX += (-pitchDelta / distance) * curveMouse * neuroCurveSide;
            desiredMouseY += (yawDelta / distance) * curveMouse * 0.42 * neuroCurveSide;
        }

        double accel = 0.24 + ease * 0.30 + Math.sin((now - neuroCurveStart) / 95.0) * 0.035 * humanity;
        mouseVelocityX += (desiredMouseX * baseGain - mouseVelocityX) * accel;
        mouseVelocityY += (desiredMouseY * baseGain - mouseVelocityY) * (accel * 0.88);

        mouseVelocityX += ThreadLocalRandom.current().nextDouble(-speedRandomness.getValue(), speedRandomness.getValue()) * humanity;
        mouseVelocityY += ThreadLocalRandom.current().nextDouble(-speedRandomness.getValue(), speedRandomness.getValue()) * humanity;

        double addX = Mth.clamp(mouseVelocityX + driftX, -maxMouse, maxMouse);
        double addY = Mth.clamp(mouseVelocityY + driftY, -maxMouse, maxMouse);

        event.setYaw(event.getYaw() + addX);
        event.setPitch(event.getPitch() + addY);
    }

    private void updateNeuroAimPoint(LivingEntity entity, long now) {
        if (now < nextAimPointUpdate) {
            return;
        }

        double humanity = neuroHumanity.getValue();
        double halfWidth = entity.getBbWidth() * 0.5;
        aimOffsetX = ThreadLocalRandom.current().nextDouble(-halfWidth, halfWidth) * 0.55 * humanity;
        aimOffsetY = ThreadLocalRandom.current().nextDouble(0.38, 0.82);
        aimOffsetZ = ThreadLocalRandom.current().nextDouble(-halfWidth, halfWidth) * 0.55 * humanity;
        nextAimPointUpdate = now + ThreadLocalRandom.current().nextLong(140L, 360L);
    }

    private void resetNeuroMotion() {
        mouseVelocityX = 0;
        mouseVelocityY = 0;
        lastTargetId = -1;
        nextAimPointUpdate = 0;
        reactionUntil = 0;
        neuroCurveStart = 0;
        neuroCurveStrength = 0;
    }

    private void updateTarget() {
        LivingEntity bestTarget = null;
        double bestAngle = Double.MAX_VALUE;
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getViewVector(1.0F).normalize();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!isValidTarget(living)) continue;
            Vec3 targetPos = living.position().add(0, living.getBbHeight() * 0.5, 0);
            Vec3 toTarget = targetPos.subtract(eyePos).normalize();
            double angle = Math.acos(Mth.clamp(lookVec.dot(toTarget), -1.0, 1.0));
            if (angle < bestAngle) {
                bestAngle = angle;
                bestTarget = living;
            }
        }
        target = bestTarget;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof LocalPlayer) return false;
        if (mc.player.distanceTo(entity) > 6) return false;
        if (!mc.player.hasLineOfSight(entity)) return false;

        if (entity instanceof Player p) {
            if (Client.get().friendManager().isFriend(p.getName().getString()) && !friend.getValue()) return false;
        }
        if (entity instanceof Player && !player.getValue()) return false;
        if (entity instanceof Player && entity.getArmorCoverPercentage() <= 0 && !golyPlayer.getValue()) return false;
        if (entity instanceof Player && ((Player) entity).isCreative()) return false;

        if ((entity instanceof Enemy || entity instanceof Slime || entity instanceof Villager || entity instanceof Animal)
                && !mobs.getValue()) return false;

        return !entity.isInvulnerable() && entity.isAlive() && !(entity instanceof ArmorStand);
    }
}
