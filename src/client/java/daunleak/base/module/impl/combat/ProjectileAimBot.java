package daunleak.base.module.impl.combat;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.aura.GCD;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Aim Bot",
        desc = "Автоприцел для лука и трезубца с предиктом позиции цели и компенсацией гравитации",
        category = Category.COMBAT
)
public class ProjectileAimBot extends Module {

    public BooleanSetting onlyWhenUsing = new BooleanSetting(this, "Только при зарядке", true);
    public BooleanSetting playersSet = new BooleanSetting(this, "Атаковать игроков", true);
    public BooleanSetting mobsSet = new BooleanSetting(this, "Атаковать мобов", false);
    public BooleanSetting friendsSet = new BooleanSetting(this, "Атаковать друзей", false);

    public SliderSetting range = new SliderSetting(this, "Дальность", 30f, 5f, 80f, 1f);
    public SliderSetting smoothH = new SliderSetting(this, "Плавность горизонталь", 0.15f, 0.01f, 1.0f, 0.01f);
    public SliderSetting smoothV = new SliderSetting(this, "Плавность вертикаль", 0.15f, 0.01f, 1.0f, 0.01f);
    public SliderSetting predictMult = new SliderSetting(this, "Сила предикта", 1.0f, 0.0f, 2.0f, 0.05f);

    private final Map<UUID, Vec3[]> posHistory = new HashMap<>();
    private LivingEntity target;

    @Override
    public void onDisable() {
        target = null;
        posHistory.clear();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.level == null) return;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity)) continue;
            if (entity instanceof LocalPlayer) continue;
            UUID id = entity.getUUID();
            Vec3 pos = entity.position();
            Vec3[] hist = posHistory.computeIfAbsent(id, k -> new Vec3[]{pos, pos, pos});
            hist[2] = hist[1];
            hist[1] = hist[0];
            hist[0] = pos;
        }

        if (onlyWhenUsing.getValue() && !isUsingProjectileItem()) {
            target = null;
            return;
        }

        if (target == null || !isValid(target)) {
            selectTarget();
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || mc.level == null || target == null) return;
        if (onlyWhenUsing.getValue() && !isUsingProjectileItem()) return;
        if (!isValid(target)) {
            target = null;
            return;
        }

        float speed = getProjectileSpeed();
        if (speed <= 0f) return;

        Vec3 eyePos = mc.player.getEyePosition();

        Vec3 targetFeet = target.position();
        Vec3 targetBase = targetFeet.add(0, target.getBbHeight() * 0.2, 0);
        Vec3 vel = getSmoothedVelocity(target);

        Vec3 predicted = predictPosition(eyePos, targetBase, vel, speed);

        predicted = compensatePlayerVelocity(eyePos, predicted, speed);

        float newYaw = calcYaw(eyePos, predicted);
        AimResult aim = calcAim(eyePos, predicted, speed);
        if (aim == null) return;

        float currentYaw = mc.player.getYRot();
        float currentPitch = mc.player.getXRot();

        float yawDelta = Mth.wrapDegrees(newYaw - currentYaw);
        float pitchDelta = aim.pitch - currentPitch;

        Rotation rotation = new Rotation(GCD.applyGCD(currentYaw + yawDelta * smoothH.getValue(), currentYaw), GCD.applyGCD(currentPitch + pitchDelta * smoothV.getValue(), currentPitch));

        RotationProcess.update(rotation,500,500,0,20);

    }

    private Vec3 predictPosition(Vec3 from, Vec3 targetBase, Vec3 vel, float speed) {
        Vec3 predicted = targetBase;
        float mult = predictMult.getValue();
        for (int i = 0; i < 10; i++) {
            AimResult aim = calcAim(from, predicted, speed);
            if (aim == null) break;
            Vec3 next = targetBase.add(vel.scale(aim.ticks * mult));

            if (next.distanceToSqr(predicted) < 0.001) break;
            predicted = next;
        }
        return predicted;
    }

    private static final class AimResult {
        final float pitch;
        final int ticks;
        AimResult(float pitch, int ticks) { this.pitch = pitch; this.ticks = ticks; }
    }

    private AimResult calcAim(Vec3 from, Vec3 to, float speed) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double D = Math.sqrt(dx * dx + dz * dz);

        double ux = D > 0.001 ? dx / D : 0.0;
        double uz = D > 0.001 ? dz / D : 1.0;

        if (D < 0.3) {
            float pitch = dy > 0 ? -89f : 89f;
            return new AimResult(pitch, 5);
        }

        double lo = -Math.PI / 2 + 0.01;
        double hi = Math.PI / 2 - 0.01;

        if (simYAtDist(from.y, ux, uz, speed, Math.toRadians(75), D) == Double.MIN_VALUE) {

            return null;
        }

        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) * 0.5;
            double simY = simYAtDist(from.y, ux, uz, speed, mid, D);
            if (simY == Double.MIN_VALUE) {

                lo = mid;
            } else if (simY < to.y) {
                lo = mid;
            } else {
                hi = mid;
            }
        }

        double elev = (lo + hi) * 0.5;

        double finalY = simYAtDist(from.y, ux, uz, speed, elev, D);
        if (finalY == Double.MIN_VALUE || Math.abs(finalY - to.y) > 2.0) return null;

        float mcPitch = Mth.clamp((float) -Math.toDegrees(elev), -90f, 90f);
        int ticks = simFlightTicks(ux, uz, speed, elev, D);
        return new AimResult(mcPitch, ticks);
    }

    private double simYAtDist(double fromY, double ux, double uz, float speed,
                               double elevRad, double targetD) {
        double cosPitch = Math.cos(elevRad);
        double sinPitch = Math.sin(elevRad);

        double vx = ux * cosPitch * speed;
        double vy = sinPitch * speed;
        double vz = uz * cosPitch * speed;

        double px = 0.0, py = fromY, pz = 0.0;
        double prevHD = 0.0;

        for (int t = 0; t < 120; t++) {
            double npx = px + vx;
            double npy = py + vy;
            double npz = pz + vz;

            vy -= 0.05;
            vx *= 0.99; vy *= 0.99; vz *= 0.99;

            double hd = Math.sqrt(npx * npx + npz * npz);

            if (hd >= targetD) {

                double frac = prevHD < hd ? (targetD - prevHD) / (hd - prevHD) : 1.0;
                return py + (npy - py) * frac;
            }

            px = npx; py = npy; pz = npz;
            prevHD = hd;

            if (vy < -3.0 && hd < prevHD + 0.01) break;
        }
        return Double.MIN_VALUE;
    }

    private int simFlightTicks(double ux, double uz, float speed, double elevRad, double targetD) {
        double cosPitch = Math.cos(elevRad);
        double sinPitch = Math.sin(elevRad);

        double vx = ux * cosPitch * speed;
        double vy = sinPitch * speed;
        double vz = uz * cosPitch * speed;

        double px = 0.0, pz = 0.0;

        for (int t = 1; t <= 120; t++) {
            px += vx; pz += vz;
            vy -= 0.05;
            vx *= 0.99; vy *= 0.99; vz *= 0.99;

            if (Math.sqrt(px * px + pz * pz) >= targetD) return t;
        }
        return 40;
    }

    private Vec3 compensatePlayerVelocity(Vec3 from, Vec3 to, float speed) {
        AimResult rough = calcAim(from, to, speed);
        if (rough == null) return to;

        int T = rough.ticks;

        double dragSum = T > 0 ? (1.0 - Math.pow(0.99, T)) / 0.01 : 0.0;

        Vec3 pv = mc.player.getDeltaMovement();
        double driftX = pv.x * dragSum;

        double driftY = mc.player.onGround() ? 0.0 : pv.y * dragSum;
        double driftZ = pv.z * dragSum;

        return to.subtract(driftX, driftY, driftZ);
    }

    private float calcYaw(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private Vec3 getSmoothedVelocity(LivingEntity entity) {
        Vec3[] hist = posHistory.get(entity.getUUID());
        if (hist == null) return entity.getDeltaMovement();

        return hist[0].subtract(hist[2]).scale(0.5);
    }

    private float getProjectileSpeed() {
        if (mc.player == null || !mc.player.isUsingItem()) return 0f;
        var item = mc.player.getUseItem().getItem();
        int useTicks = mc.player.getTicksUsingItem();

        if (item instanceof BowItem) {
            float charge = (float) useTicks / 20.0f;
            charge = (charge * charge + charge * 2.0f) / 3.0f;
            charge = Math.min(charge, 1.0f);
            return Math.max(charge, 0.2f) * 3.0f;
        }
        if (item instanceof CrossbowItem) return 3.15f;
        if (item instanceof TridentItem) return 2.5f;
        return 0f;
    }

    private boolean isUsingProjectileItem() {
        if (mc.player == null || !mc.player.isUsingItem()) return false;
        var item = mc.player.getUseItem().getItem();
        return item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem;
    }

    private void selectTarget() {
        LivingEntity best = null;
        double bestFov = Double.MAX_VALUE;
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getViewVector(1.0f).normalize();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!isValid(living)) continue;
            Vec3 center = living.position().add(0, living.getBbHeight() * 0.2, 0);
            double fov = Math.acos(Mth.clamp(lookVec.dot(center.subtract(eyePos).normalize()), -1.0, 1.0));
            if (fov < bestFov) { bestFov = fov; best = living; }
        }
        target = best;
    }

    private boolean isValid(LivingEntity entity) {
        if (entity instanceof LocalPlayer) return false;
        if (!entity.isAlive() || entity.isInvulnerable()) return false;
        if (entity instanceof ArmorStand) return false;
        if (entity.distanceToSqr(mc.player) > range.getValue() * range.getValue()) return false;

        if (entity instanceof Player p) {
            if (!playersSet.getValue()) return false;
            if (p.isCreative() || p.isSpectator()) return false;
            if (!friendsSet.getValue() && Client.get().friendManager().isFriend(p.getName().getString())) return false;
        } else if (entity instanceof Enemy || entity instanceof Slime || entity instanceof Animal) {
            if (!mobsSet.getValue()) return false;
        } else {
            return false;
        }
        return true;
    }
}
