package daunleak.base.module.impl.combat;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.TriggerAttack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

@ModuleInfo(
        name = "TriggerBot",
        desc = "Автоматически атакует при наведении на цель",
        category = Category.COMBAT
)
public class TriggerBot extends Module {

    public SliderSetting attackRange  = new SliderSetting(this, "Радиус атаки",       3.0F, 2.5F, 5.0F, 0.1F);
    public SliderSetting preRange     = new SliderSetting(this, "Радиус обнаружения", 1.0F, 0.0F, 3.0F, 0.1F);

    public BooleanSetting player      = new BooleanSetting(this, "Атаковать игроков", true);
    public BooleanSetting golyPlayer  = new BooleanSetting(this, "Атаковать голых",   true);
    public BooleanSetting mobs        = new BooleanSetting(this, "Атаковать мобов",   false);
    public BooleanSetting friend      = new BooleanSetting(this, "Атаковать друзей",  false);

    public ModeSetting typeSprint     = new ModeSetting(this, "Тип спринта", "Packet", "Silent", "Legit");

    public BooleanSetting smartCrit   = new BooleanSetting(this, "Умные криты",       false);
    public BooleanSetting hitOfBlock  = new BooleanSetting(this, "Бить через блоки",  false);
    public BooleanSetting nohitead    = new BooleanSetting(this, "Не бить при еде",   false);

    public static LivingEntity targets = null;

    @EventHandler

    public void onUpdate(EventUpdate eventUpdate) {
        if (mc.player == null || mc.level == null) return;

        if (nohitead.getValue() && mc.player.isUsingItem()) return;

        LivingEntity target = resolveTarget();
        if (target == null) return;

        if (!isValidTarget(target)) return;

        targets = target;

        attackEntity(target);
    }
    public float[] getRanges() {
        return new float[]{attackRange.getValue(), preRange.getValue()};
    }

    public void attackEntity(LivingEntity target) {
        if (AuraUtility.getStrictDistance(target) >= attackRange.getValue()) {
            return;
        }
        float[] ranges = new float[]{attackRange.getValue(), preRange.getValue(), attackRange.getValue() + preRange.getValue()};

        TriggerAttack.antiMissesHittingUpdate(target, false, true, false);

        boolean canAttack = TriggerAttack.shouldAttack(target, true, true, true, 0L, ranges);

        if (canAttack) {

            final Runnable[] shieldBreak = TriggerAttack.hitShieldBreakTaskForUse(target, true),
                    shieldPressBypass = TriggerAttack.resetShieldSilentTaskForUse(true),
                    skipSilentSprint = TriggerAttack.skipSilentSprintingTaskForUse((typeSprint.is("Packet") || typeSprint.is("Silent")));
            final Runnable preHitSendCodeSingleTick = () -> {
                skipSilentSprint[0].run();
                shieldPressBypass[0].run();
                shieldBreak[0].run();
            }, postHitSendCodeSingleTick = () -> {
                shieldBreak[1].run();
                shieldPressBypass[1].run();
                skipSilentSprint[1].run();
            };

            TriggerAttack.useEntity(target, preHitSendCodeSingleTick, postHitSendCodeSingleTick, MAIN_HAND,
                    false);
        }
    }

    private LivingEntity resolveTarget() {
        if (!hitOfBlock.getValue()) {

            HitResult hitResult = mc.hitResult;
            if (!(hitResult instanceof EntityHitResult ehr)) return null;
            Entity e = ehr.getEntity();
            return e instanceof LivingEntity living ? living : null;
        }

        Vec3 eyePos  = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getViewVector(1.0F).normalize();

        LivingEntity best      = null;
        double       bestAngle = Double.MAX_VALUE;

        final double MAX_ANGLE_RAD = Math.toRadians(10.0);

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (entity instanceof LocalPlayer) continue;
            if (!entity.isAlive()) continue;

            double dist = mc.player.distanceTo(entity);
            if (dist > attackRange.getValue()) continue;

            Vec3 toTarget = entity.getEyePosition().subtract(eyePos).normalize();
            double cosAngle = Mth.clamp(lookVec.dot(toTarget), -1.0, 1.0);
            double angle    = Math.acos(cosAngle);

            if (angle <= MAX_ANGLE_RAD && angle < bestAngle) {
                bestAngle = angle;
                best      = living;
            }
        }
        return best;
    }

    private boolean isValidTarget(LivingEntity target) {
        if (target instanceof Player playerEntity) {
            if (!player.getValue()) return false;
            if (Client.get().friendManager().isFriend(playerEntity.getName().getString()) && !friend.getValue()) return false;
            if (playerEntity.getArmorCoverPercentage() <= 0 && !golyPlayer.getValue()) return false;
            if (playerEntity.isCreative()) return false;
        }
        if (target instanceof Mob && !mobs.getValue()) return false;
        return true;
    }
}