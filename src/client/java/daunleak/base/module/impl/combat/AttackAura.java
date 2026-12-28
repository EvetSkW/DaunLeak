package daunleak.base.module.impl.combat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.*;
import daunleak.base.module.impl.movement.InventoryMove;
import daunleak.base.module.impl.movement.Sprint;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.passive.*;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import daunleak.base.Client;
import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.impl.combat.aura.RotationType;
import daunleak.base.module.impl.utils.FakePlayer;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.screen.Menu;
import daunleak.base.utils.aura.AttackUtility;
import daunleak.base.utils.aura.AuraUtility;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.aura.RayTraceUtils;
import daunleak.base.utils.aura.UpdateAttack;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.TimerUtil;
import daunleak.base.utils.player.MoveUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ThreadLocalRandom;

import static net.minecraft.util.Hand.MAIN_HAND;

import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;

@ModuleInfo(
        name = "Attack Aura",
        desc = "Автоматически наводится и атакует цель",
        category = Category.COMBAT,
        key = GLFW.GLFW_KEY_R
)
public class AttackAura extends Module {

    public static AttackAura get() {
        return Instance.get(AttackAura.class);
    }

    public ModeSetting typeRotation = new ModeSetting(this, "Тип наведения", "FunTime", "FunTime", "SpookyTime", "SlimeWorld", "ReallyWorld", "LonyGrief", "Neuro", "HvH", "Shard", "NoRotate", "Sloth");
    public BooleanSetting spookyBypass = new BooleanSetting(this, "Байпас", true).setVisible(() -> typeRotation.is("SpookyTime"));
    public SliderSetting attackRange = new SliderSetting(this, "Радиус атаки", 3.0F, 2.5F, 6, 0.1F);
    public SliderSetting preRange = new SliderSetting(this, "Радиус обнаружения", 1.0F, 0.0F, 3, 0.1F);
    public MultiBooleanSetting targets = new MultiBooleanSetting(this, "Кого атаковать",
            new BooleanSetting("Игроков", true),
            new BooleanSetting("Голых игроков", true),
            new BooleanSetting("Невидимок", false),
            new BooleanSetting("NPC", false),
            new BooleanSetting("Мобов", false),
            new BooleanSetting("Друзей", false));

    public ModeSetting typeSprint = new ModeSetting(this,"Тип спринта", "Packet","Silent","Legit");

    public ModeSetting typeMove = new ModeSetting(this,"Коррекция движения","Сфокусированная","Свободная", "Совмещенная", "Таргетированная");

    public ModeSetting priority = new ModeSetting(this, "Приоритет", "Дистанция", "Дистанция", "Здоровье", "Угол", "Никакой");

    public BooleanSetting smartcriticals = new BooleanSetting(this, "Умные криты", true);
    public BooleanSetting attackBacktrack = new BooleanSetting(this, "Бить по бэктреку", true);

    public ModeSetting throughBlocks = new ModeSetting(this, "Бить через блоки", "Умная", "Выключено", "Умная", "Неполноценные", "Полноценные");

    public BooleanSetting raycast = new BooleanSetting(this, "Проверка на наведение", false);

    public ModeSetting typeOtvodka = new ModeSetting(this, "Тип отводки", "Камера", "Камера", "Плавная", "Space-Times");

    public boolean isSmartThroughBlocks() {
        return throughBlocks.is("Умная") || throughBlocks.is("Умный") || throughBlocks.is("Smart");
    }

    public boolean canAttackThroughIncomplete() {
        return throughBlocks.is("Неполноценные") || throughBlocks.is("Неполноценные блоки") || throughBlocks.is("Полноценные") || throughBlocks.is("Полноценные блоки");
    }

    public boolean canAttackThroughFull() {
        return throughBlocks.is("Полноценные") || throughBlocks.is("Полноценные блоки");
    }

    public boolean canAttackThroughAny() {
        return !throughBlocks.is("Выключено") && !throughBlocks.is("Нет") && !throughBlocks.is("Off");
    }

    public BooleanSetting maceCrits = new BooleanSetting(this, "Крит булавы", true);
    public BooleanSetting maceHeightAim = new BooleanSetting(this, "Удержание по высоте (булава)", true);
    public SliderSetting maceHeight = new SliderSetting(this, "Высота наводки булавы", 20.0F, 5.0F, 30.0F, 1.0F).setVisible(() -> maceHeightAim.getValue());

    public BooleanSetting autoSword = new BooleanSetting(this, "Авто-меч", true);

    public BooleanSetting maxDamage = new BooleanSetting(this, "Макс дамаг", false);

    public MultiBooleanSetting noattackto = new MultiBooleanSetting(this, "Не бить если",
            new BooleanSetting("Используешь еду", false),
            new BooleanSetting("Открыт контейнер", false));

    public static LivingEntity target = null;
    private static boolean hadTargetBefore = false;

    private boolean hasSwappedToMaxDamage = false;
    private String previousOffhandItemName = null;
    private net.minecraft.item.Item previousOffhandItem = null;
    private int previousOffhandSlot = -1;
    private int swapTargetSlot = -1;
    private int swapBypassTicks = 0;
    private int swapCooldown = 0;
    private boolean swapSprintPaused = false;
    private int grimStage = 0;
    private int grimTargetSlot = -1;
    private int grimOriginalSelectedSlot = -1;
    private boolean grimSwappedInventory = false;
    private boolean grimChangedSelectedSlot = false;

    private boolean smoothOtvodkaActive = false;
    private float smoothTargetYaw;
    private float smoothTargetPitch;
    private boolean spaceTimesOtvodkaActive = false;
    private Vec3d lastTargetPos = null;
    private float lastTargetYaw = 0;
    private float lastTargetPitch = 0;
    private int spaceTimesHoldTicks = 0;

    public float[] getRanges() {
        return new float[]{attackRange.getValue(), preRange.getValue()};
    }

    @EventHandler

    public void onEvent(EventUpdate e) {

        LivingEntity prevTarget = target;
        if ((target == null || !isValidTarget(target))) {
            updateTarget();
        }

        if (autoSword.getValue() && target != null) {
            equipBestWeapon();
        }

        updateMaxDamage();

        if (prevTarget != null && target == null && hadTargetBefore) {
            if (mc.player != null) {
                if (typeOtvodka.is("Space-Times")) {
                    spaceTimesOtvodkaActive = true;
                    spaceTimesHoldTicks = 0;
                    FreeLookUtil.active = true;
                } else if (typeOtvodka.is("Плавная")) {

                    smoothTargetYaw = FreeLookUtil.freeYaw;
                    smoothTargetPitch = FreeLookUtil.freePitch;
                    smoothOtvodkaActive = true;
                    RotationProcess.resetParentTimeout();
                } else {

                    float lastAuraYaw = mc.player.getYaw();
                    float lastAuraPitch = mc.player.getPitch();
                    mc.player.setYaw(lastAuraYaw);
                    mc.player.setPitch(lastAuraPitch);
                    FreeLookUtil.freeYaw = lastAuraYaw;
                    FreeLookUtil.freePitch = lastAuraPitch;
                    RotationProcess.resetParentTimeout();
                }
            }
            hadTargetBefore = false;
        }

        if (spaceTimesOtvodkaActive && mc.player != null && target == null) {
            float goalYaw = lastTargetYaw;
            float goalPitch = lastTargetPitch;

            if (lastTargetPos != null) {
                Vec3d eyePos = mc.player.getEyePos();
                Vec3d diff = lastTargetPos.subtract(eyePos);
                double distSq = diff.x * diff.x + diff.z * diff.z;
                if (distSq > 0.0001) {
                    goalYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
                    goalPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(diff.y, Math.sqrt(distSq))), -90.0F, 90.0F);
                }
            }

            float currentYaw = mc.player.getYaw();
            float currentPitch = mc.player.getPitch();

            float yawDiff = MathHelper.wrapDegrees(goalYaw - currentYaw);
            float pitchDiff = goalPitch - currentPitch;

            float speed = 20.0F;
            float stepYaw = Math.min(Math.abs(yawDiff), speed);
            float stepPitch = Math.min(Math.abs(pitchDiff), speed * 0.75F);

            if (Math.abs(yawDiff) < 1.0F && Math.abs(pitchDiff) < 1.0F) {
                mc.player.setYaw(goalYaw);
                mc.player.headYaw = goalYaw;
                mc.player.bodyYaw = goalYaw;
                mc.player.setPitch(goalPitch);
                spaceTimesHoldTicks++;
                if (spaceTimesHoldTicks >= 3) {
                    spaceTimesOtvodkaActive = false;
                    mc.player.setYaw(FreeLookUtil.freeYaw);
                    mc.player.headYaw = FreeLookUtil.freeYaw;
                    mc.player.bodyYaw = FreeLookUtil.freeYaw;
                    mc.player.setPitch(FreeLookUtil.freePitch);
                    FreeLookUtil.setActive(false);
                    RotationProcess.resetParentTimeout();
                }
            } else {
                float deltaYaw = GCD.getSensitivity(MathHelper.clamp(yawDiff, -stepYaw, stepYaw));
                float deltaPitch = GCD.getSensitivity(MathHelper.clamp(pitchDiff, -stepPitch, stepPitch));

                float newYaw = currentYaw + deltaYaw;
                float newPitch = MathHelper.clamp(currentPitch + deltaPitch, -90.0F, 90.0F);

                mc.player.setYaw(newYaw);
                mc.player.headYaw = newYaw;
                mc.player.bodyYaw = newYaw;
                mc.player.setPitch(newPitch);
            }
        }

        if (smoothOtvodkaActive && mc.player != null && target == null) {
            float speed = 10.0F;
            float currentYaw = mc.player.getYaw();
            float currentPitch = mc.player.getPitch();

            float yawDiff = MathHelper.wrapDegrees(smoothTargetYaw - currentYaw);
            float pitchDiff = smoothTargetPitch - currentPitch;

            float step = speed * 0.5F;

            if (Math.abs(yawDiff) < step && Math.abs(pitchDiff) < step) {

                mc.player.setYaw(smoothTargetYaw);
                mc.player.setPitch(smoothTargetPitch);
                FreeLookUtil.freeYaw = smoothTargetYaw;
                FreeLookUtil.freePitch = smoothTargetPitch;
                smoothOtvodkaActive = false;
            } else {
                float newYaw = currentYaw + yawDiff * (step / Math.max(Math.abs(yawDiff), step));
                float newPitch = currentPitch + pitchDiff * (step / Math.max(Math.abs(pitchDiff), step));
                mc.player.setYaw(newYaw);
                mc.player.setPitch(MathHelper.clamp(newPitch, -90.0F, 90.0F));
                FreeLookUtil.freeYaw = newYaw;
                FreeLookUtil.freePitch = MathHelper.clamp(newPitch, -90.0F, 90.0F);
            }
        }

        if (target != null) {
            smoothOtvodkaActive = false;
            spaceTimesOtvodkaActive = false;
            spaceTimesHoldTicks = 0;
            if (target.isAlive()) {
                lastTargetPos = target.getBoundingBox().getCenter();
                lastTargetYaw = lastYaw != 0 ? lastYaw : mc.player.getYaw();
                lastTargetPitch = lastPitch != 0 ? lastPitch : mc.player.getPitch();
            }
            hadTargetBefore = true;
        }

        if(stoptick != 0) {
            stoptick--;
        }

        if (!checkToAttack() && target != null) {
            attackEntity();
        }

    }
    private boolean checkToAttack() {
        if (stoptick > 0) return true;

        boolean baseCheck = mc.player.isUsingItem() && noattackto.getValue("Используешь еду");

        boolean screenCheck = noattackto.getValue("Открыт контейнер") && mc.currentScreen != null  && !(mc.currentScreen instanceof Menu);

        return baseCheck ||  screenCheck;
    }

    public void attackEntity() {
        if (target == null) {
            return;
        }

        Backtrack backtrack = Backtrack.get();
        boolean useBt = attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled();
        Backtrack.Position bestBt = useBt ? backtrack.getBestPosition(target) : null;

        double dist = bestBt != null ? Backtrack.getDistanceToBox(mc.player.getEyePos(), bestBt.box) : AuraUtility.getStrictDistance(target);
        boolean isMaceAir = isHoldingMace() && !mc.player.isOnGround();
        double effectiveRange = attackRange.getValue();
        if (isMaceAir && mc.player.getVelocity().y < -0.1) {
            effectiveRange += 0.15F;
        }

        if (dist >= effectiveRange) {
            return;
        }
        float[] ranges = getRanges();
        ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};

        UpdateAttack.antiMissesHittingUpdate(target, false, true, false);

        double rayReach = effectiveRange + (isMaceAir ? 0.35F : 0.2F);
        boolean isAimDirectlyOnTarget = (bestBt != null && bestBt.box.raycast(mc.player.getEyePos(), mc.player.getEyePos().add(mc.player.getRotationVec(1.0F).multiply(rayReach))).isPresent())
                || RayTraceUtils.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), rayReach, target)
                || isCurrentAimOnTarget()
                || (!raycast.getValue() && AuraUtility.calculateFOVFromCamera(target) <= (isMaceAir ? 75.0 : 60.0));

        if (raycast.getValue() && !isCurrentAimOnTarget()) {
            if (!isMaceAir || !RayTraceUtils.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), rayReach, target)) {
                return;
            }
        }

        if (!isAimDirectlyOnTarget) {
            return;
        }

        daunleak.base.module.impl.movement.MaceHelper maceHelper = daunleak.base.module.impl.movement.MaceHelper.get();
        boolean isMaceHelperActive = maceHelper != null && maceHelper.isEnabled();
        boolean isMaceReadyToStrike = isMaceHelperActive && maceHelper.isMaceStrikeReady();
        boolean shouldHoldForMace = isMaceHelperActive && maceHelper.shouldWaitMaceCharge();

        boolean isMaceCrit = isMaceCritCondition();
        boolean holdingMace = isHoldingMace();
        boolean maceOnCooldown = holdingMace && (mc.player.getItemCooldownManager().getCooldownProgress(mc.player.getMainHandStack(), 0.0F) > 0.0F);

        if (maceOnCooldown || shouldHoldForMace) {
            return;
        }

        boolean canAttack = isMaceReadyToStrike || isMaceCrit || UpdateAttack.shouldAttack(target, raycast.getValue(), true, true, 0L, ranges);

        if (canAttack) {

            final Runnable[] shieldBreak = UpdateAttack.hitShieldBreakTaskForUse(target, true),
                    shieldPressBypass = UpdateAttack.resetShieldSilentTaskForUse(true),
                    skipSilentSprint = UpdateAttack.skipSilentSprintingTaskForUse((typeSprint.is("Packet") || typeSprint.is("Silent")));
            final Runnable preHitSendCodeSingleTick = () -> {
                skipSilentSprint[0].run();
                shieldPressBypass[0].run();
                shieldBreak[0].run();
            }, postHitSendCodeSingleTick = () -> {
                shieldBreak[1].run();
                shieldPressBypass[1].run();
                skipSilentSprint[1].run();
            };

            if (autoSword.getValue() && !holdingMace) {
                equipBestWeapon();
            }

            UpdateAttack.useEntity(target, preHitSendCodeSingleTick, postHitSendCodeSingleTick, MAIN_HAND,
                    false);

            if (isMaceHelperActive) {
                maceHelper.markHitPerformed();
            }

            justAttacked = true;
            attackFlickAt = System.currentTimeMillis() + 250;

            count = (count + 1) % 2;

            hitCount++;
            if (hitCount >= pitchFlickThreshold) {
                hitCount = 0;
                pitchFlickThreshold = ThreadLocalRandom.current().nextInt(15,19);
                pitchFlickActive = true;
                pitchFlickEndTime = System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(50, 70);
            }

            AuraUtility.switchMultipoint();

            for (RotationType type : RotationType.values()) {
                if (typeRotation.is(type.getName())) {
                    type.getRotation().onAttack();
                    break;
                }
            }
        }

    }

    public static int stoptick = 0;

    @EventHandler
    public void onInputDirect(final InputEvent e) {
        String bp = getSwapBypassMode();
        if (maxDamage.getValue() && !bp.equals("Обычный") && (swapBypassTicks > 0 || grimStage > 0)) {
            if (mc.player != null) {
                mc.player.setSprinting(false);
                e.inputNone();
            }
        }
    }

    @EventHandler
    private void setCorrection(EventMoveInput eventMoveInput) {
        String bp = getSwapBypassMode();
        if (maxDamage.getValue() && !bp.equals("Обычный") && (swapBypassTicks > 0 || grimStage > 0)) {
            if (mc.player != null) {
                mc.player.setSprinting(false);
                eventMoveInput.setForward(0);
                eventMoveInput.setStrafe(0);
                eventMoveInput.setInput(new PlayerInput(false, false, false, false, false, false, false));
            }
            return;
        }

        if (target != null && mc.player != null && mc.world != null) {
            if (UpdateAttack.resetSprintTick(target, getRanges()) && target != null && !AttackUtility.hasMovementRestrictions() && typeSprint.is("Legit")) {
                eventMoveInput.setForward(0);
                eventMoveInput.setStrafe(0);
            }
        }
        if (target != null && mc.player != null && mc.world != null && typeMove.is("Свободная")) {

            MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw());
        }

        if (target != null && mc.player != null && mc.world != null && typeMove.is("Совмещенная")) {
            preventEnteringHitboxStrafe(eventMoveInput, target);
        }

        if (target != null && mc.player != null && mc.world != null && (typeMove.is("Таргетированная") || typeMove.is("Таргетированный"))) {
            targetedClingCorrection(eventMoveInput, target);
        }

        if (target != null && mc.player != null && mc.world != null && typeMove.is("Сфокусированная") && ServerUtil.isFunTime()) {
            if (!mc.player.isSubmergedInWater()) {
                if (ServerUtil.isCopyTime()) {

                    Vec3d vec3d = AuraUtility.getVector2(target);
                    float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                } else {
                    Vec3d vec = target.getEntityPos().subtract(mc.player.getEyePos()).normalize();

                    float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                }
            }
        }
        if (target != null && mc.player != null && mc.world != null && typeMove.is("Сфокусированная") && !ServerUtil.isFunTime()) {

            if (ServerUtil.isCopyTime()) {

                Vec3d vec3d = AuraUtility.getVector2(target);
                float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

            } else {
                Vec3d vec = target.getEntityPos().subtract(mc.player.getEyePos()).normalize();

                float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

            }

        }
    }

    public static long lastLookUpTime = 0;
    public static long nextLookUpDelay = ThreadLocalRandom.current().nextLong(90000, 180000);
    public static boolean isLookingUp = false;
    public static long lookUpStartTime = 0;
    public static int lookUpDuration = 0;
    public static long lastAttackTime = 0L;

    public float tick = 0;
    public static float lastYaw;
    public static float lastPitch;
    public Vec3d targetPoint;
    public Vec3d currentPoint;
    private int count;
    public boolean justAttacked = false;
    public long attackFlickAt = 0;

    private int hitCount = 0;
    private int pitchFlickThreshold = ThreadLocalRandom.current().nextInt(14,19);
    public boolean pitchFlickActive = false;
    public long pitchFlickEndTime = 0;

    public TimerUtil timeSped1 = new TimerUtil();
    public TimerUtil timeSped2 = new TimerUtil();

    @EventHandler

    public void onRotate(EventTick e) {

        if (target == null || mc.player == null || mc.world == null) {
            return;
        }
        float[] ranges = getRanges();
        ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};
        boolean canAttack = UpdateAttack.shouldAttack(target, false, true, true, -350, ranges);

        for (RotationType type : RotationType.values()) {
            if (typeRotation.is(type.getName())) {
                type.getRotation().onRotation(this, target, ranges, canAttack);

                break;
            }
        }
    }
    @EventHandler
    private void onResetOnWorld(WorldLoadEvent event) {
        if(mc.player != null && mc.gameRenderer.getCamera() != null && mc.world != null) {
            lastPitch = mc.gameRenderer.getCamera().getPitch();
            lastYaw = mc.gameRenderer.getCamera().getYaw();

        }
        target = null;
        targetPoint = null;
        currentPoint = null;
        hitCount = 0;
        pitchFlickActive = false;
        hadTargetBefore = false;
        smoothOtvodkaActive = false;
        spaceTimesOtvodkaActive = false;
        spaceTimesHoldTicks = 0;
        lastTargetPos = null;
        hasSwappedToMaxDamage = false;
        previousOffhandItemName = null;
        previousOffhandItem = null;
        previousOffhandSlot = -1;
        swapBypassTicks = 0;
        swapCooldown = 0;
        swapTargetSlot = -1;
        swapSprintPaused = false;
        resetGrim();
    }
    @Override
    public void onDisable() {
        super.onDisable();

        boolean hadTarget = target != null || hadTargetBefore || spaceTimesOtvodkaActive;

        float lastAuraYaw = 0;
        float lastAuraPitch = 0;
        float lastFreeYaw = FreeLookUtil.freeYaw;
        float lastFreePitch = FreeLookUtil.freePitch;
        if (mc.player != null) {
            lastAuraYaw = mc.player.getYaw();
            lastAuraPitch = mc.player.getPitch();
        }

        target = null;
        targetPoint = null;
        currentPoint = null;
        hitCount = 0;
        pitchFlickActive = false;
        hadTargetBefore = false;
        smoothOtvodkaActive = false;
        spaceTimesOtvodkaActive = false;
        spaceTimesHoldTicks = 0;
        lastTargetPos = null;
        RotationProcess.resetParentTimeout();

        if (mc.player != null && hadTarget) {
            if (typeOtvodka.is("Плавная") || typeOtvodka.is("Space-Times")) {

                mc.player.setYaw(lastFreeYaw);
                mc.player.setPitch(lastFreePitch);
                FreeLookUtil.freeYaw = lastFreeYaw;
                FreeLookUtil.freePitch = lastFreePitch;
            } else {

                mc.player.setYaw(lastAuraYaw);
                mc.player.setPitch(lastAuraPitch);
                FreeLookUtil.freeYaw = lastAuraYaw;
                FreeLookUtil.freePitch = lastAuraPitch;
            }
        }

        if(mc.player != null && mc.gameRenderer.getCamera() != null && mc.world != null) {
            lastPitch = mc.gameRenderer.getCamera().getPitch();
            lastYaw = mc.gameRenderer.getCamera().getYaw();
        }

        if (hasSwappedToMaxDamage) {
            int slot = findPreviousOffhandSlot();
            if (slot != -1 && mc.player != null && mc.interactionManager != null) {
                doSwap(slot);
                if (mc.player.networkHandler != null) {
                    mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
                }
            }
        }
        resetGrim();
        hasSwappedToMaxDamage = false;
        previousOffhandItemName = null;
        previousOffhandItem = null;
        previousOffhandSlot = -1;
        swapBypassTicks = 0;
        swapCooldown = 0;
        swapTargetSlot = -1;
        restoreSprint();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        target = null;
        targetPoint = null;
        currentPoint = null;
        hitCount = 0;
        pitchFlickActive = false;
        hadTargetBefore = false;
        smoothOtvodkaActive = false;
        spaceTimesOtvodkaActive = false;
        spaceTimesHoldTicks = 0;
        lastTargetPos = null;
        hasSwappedToMaxDamage = false;
        previousOffhandItemName = null;
        previousOffhandItem = null;
        previousOffhandSlot = -1;
        swapBypassTicks = 0;
        swapCooldown = 0;
        swapTargetSlot = -1;
        swapSprintPaused = false;
        resetGrim();
        if (mc.player != null) {
            lastYaw = mc.player.getYaw();
            lastPitch = mc.player.getPitch();
            FreeLookUtil.freeYaw = mc.player.getYaw();
            FreeLookUtil.freePitch = mc.player.getPitch();
        }
    }

    public boolean isHoldingMace() {
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandStack();
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isOf(Items.MACE) || stack.getItem() instanceof net.minecraft.item.MaceItem) return true;
        String name = stack.getName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    public boolean isMaceCritCondition() {
        if (!maceCrits.getValue()) return false;
        ClientPlayerEntity player = mc.player;
        if (player == null) return false;
        if (!isHoldingMace()) return false;
        if (player.isOnGround() || player.isGliding() || player.isClimbing()) return false;
        if (player.isTouchingWater() || player.isInLava() || player.isSubmergedIn(net.minecraft.registry.tag.FluidTags.LAVA)) return false;
        if (player.hasVehicle() || player.isSleeping() || player.getAbilities().flying) return false;
        if (player.getItemCooldownManager().getCooldownProgress(player.getMainHandStack(), 0.0F) > 0.0F) return false;
        return player.fallDistance > 3.0F || (player.fallDistance > 1.5F && player.getVelocity().y < 0.0);
    }

    private void updateTarget() {
        if (FakePlayer.fakePlayer != null
                && FakePlayer.fakePlayer.isAlive()
                && isValidTarget(FakePlayer.fakePlayer)) {
            target = FakePlayer.fakePlayer;
            return;
        }

        java.util.List<LivingEntity> entities = new java.util.ArrayList<>();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!isValidTarget(living)) continue;
            entities.add(living);
        }

        if (entities.isEmpty()) {
            target = null;
            return;
        }

        switch (priority.getValue()) {
            case "Дистанция" -> {
                Backtrack backtrack = Backtrack.get();
                boolean useBt = attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled();
                entities.sort(java.util.Comparator.comparingDouble(entity -> {
                    if (useBt) {
                        Backtrack.Position pos = backtrack.getBestPosition(entity);
                        if (pos != null) {
                            return pos.box.getCenter().squaredDistanceTo(mc.player.getEyePos());
                        }
                    }
                    return entity.getBoundingBox().getCenter().squaredDistanceTo(mc.player.getEyePos());
                }));
            }
            case "Здоровье" -> {

                entities.sort(java.util.Comparator.comparingDouble(LivingEntity::getHealth));
            }
            case "Угол" -> {

                Vec3d eyePos = mc.player.getEyePos();
                Vec3d lookVec = mc.player.getRotationVec(1.0F).normalize();

                entities.sort(java.util.Comparator.comparingDouble(entity -> {
                    Vec3d targetPos = entity.getBoundingBox().getCenter();
                    Vec3d toTarget = targetPos.subtract(eyePos).normalize();

                    double dotProduct = lookVec.dotProduct(toTarget);
                    double angle = Math.acos(MathHelper.clamp(dotProduct, -1.0, 1.0));

                    float yaw = (float) Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
                    float pitch = (float) MathHelper.clamp(
                            -Math.toDegrees(Math.atan2(toTarget.y, Math.hypot(toTarget.x, toTarget.z))),
                            -90F, 90F
                    );

                    double yawDelta = Math.abs(MathHelper.wrapDegrees(yaw - mc.player.getYaw()));
                    double pitchDelta = Math.abs(pitch - mc.player.getPitch());

                    return angle + (yawDelta + pitchDelta) / 360.0;
                }));
            }
            case "Никакой" -> {

            }
        }

        target = entities.isEmpty() ? null : entities.get(0);
    }

    private float auraDist() {
        return attackRange.getValue() + preRange.getValue();
    }

    public double getTargetFov(LivingEntity entity) {
        Vec3d targetPos = entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0);
        Vec3d vec = targetPos.subtract(mc.player.getEyePos());

        float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
        float pitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90F, 90F);

        float yawDelta = MathHelper.wrapDegrees(yaw - Rotation.cameraYaw());
        float pitchDelta = pitch - Rotation.cameraPitch();
        return Math.hypot(yawDelta, pitchDelta);
    }

    public EntityHitResult getAttackRaycastResult() {
        if (mc.player == null) return null;
        Vec3d eyePos = mc.player.getCameraPosVec(1.0F);
        Vec3d lookVec = mc.player.getRotationVec(1.0F);
        float reach = (attackRange.getValue() + preRange.getValue()) * 2.0f;
        Vec3d reachVec = eyePos.add(lookVec.multiply(reach));

        return ProjectileUtil.raycast(
                mc.player,
                eyePos,
                reachVec,
                mc.player.getBoundingBox().expand(reach),
                ex -> ex != mc.player && ex.isAlive(),
                reach * reach
        );
    }

    public boolean isCurrentAimOnTarget() {
        if (target == null || mc.player == null) {
            return false;
        }

        if (mc.player.isGliding() && target.isGliding()) {
            return RayTraceUtils.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), attackRange.getValue() + preRange.getValue(), target);
        }

        EntityHitResult result = getAttackRaycastResult();
        if (result != null && result.getEntity() == target) {
            return true;
        }

        if (attackBacktrack.getValue()) {
            Backtrack backtrack = Backtrack.get();
            if (backtrack != null && backtrack.isEnabled()) {
                Backtrack.Position bestBt = backtrack.getBestPosition(target);
                if (bestBt != null && bestBt.box != null) {
                    double rayReach = attackRange.getValue() + preRange.getValue() + 0.3;
                    Vec3d eye = mc.player.getCameraPosVec(1.0F);
                    Vec3d look = mc.player.getRotationVec(1.0F).multiply(rayReach);
                    if (bestBt.box.raycast(eye, eye.add(look)).isPresent()) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof ClientPlayerEntity) return false;

        double dx = entity.getX() - mc.player.getX();
        double dz = entity.getZ() - mc.player.getZ();
        double dy = mc.player.getY() - entity.getY();
        double horizDist = Math.hypot(dx, dz);

        boolean isMaceOrAir = isHoldingMace() || mc.player.fallDistance > 0.3f || (daunleak.base.module.impl.movement.MaceHelper.get() != null && daunleak.base.module.impl.movement.MaceHelper.get().isEnabled());
        double maxH = (maceHeightAim.getValue() && isMaceOrAir) ? maceHeight.getValue() : 4.0;

        Backtrack backtrack = Backtrack.get();
        boolean useBt = attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled();
        Backtrack.Position bestBt = useBt ? backtrack.getBestPosition(entity) : null;
        double targetDist = bestBt != null ? Backtrack.getDistanceToBox(mc.player.getEyePos(), bestBt.box) : mc.player.distanceTo(entity);

        if (dy > 0 && dy <= maxH) {
            if (horizDist > auraDist() + 2.5F && targetDist > auraDist()) return false;
        } else {
            if (targetDist > auraDist()) return false;
        }

        if (isSmartThroughBlocks()) {
            if (AuraUtility.getSmartPoint(entity) == null) {
                return false;
            }
        } else if (!throughBlocks.is("Полноценные")) {
            if (!RayTraceUtils.canSeeEntityThroughBlocks(entity, canAttackThroughIncomplete(), canAttackThroughFull())) {
                return false;
            }
        }

        boolean isInvis = entity.isInvisible()
                || (entity instanceof PlayerEntity pe && pe.isInvisibleTo(mc.player))
                || entity.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.INVISIBILITY);

        if (isInvis && !targets.getValue("Невидимок")) return false;

        if (entity instanceof PlayerEntity p) {
            if (AntiBot.isBot(p)) {
                boolean inTab = mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerListEntry(p.getUuid()) != null;
                if (!targets.getValue("Невидимок") || !isInvis || !inTab) {
                    return false;
                }
            }
            if (isNPC(p) && !targets.getValue("NPC")) return false;
            if (Client.get().friendManager().isFriend(p.getName().getString()) && !targets.getValue("Друзей")) return false;
        }
        if (entity instanceof PlayerEntity && !targets.getValue("Игроков")) return false;

        if (entity instanceof PlayerEntity && entity.getArmorVisibility() <= 0 && !targets.getValue("Голых игроков") && !isInvis) return false;

        if (entity instanceof PlayerEntity && ((PlayerEntity) entity).isCreative()) return false;

        if ((entity instanceof Monster
                || entity instanceof SlimeEntity
                || entity instanceof VillagerEntity
                || entity instanceof AnimalEntity
                || entity instanceof FishEntity
                || entity instanceof SchoolingFishEntity
                || entity instanceof CodEntity
                || entity instanceof SalmonEntity
                || entity instanceof TropicalFishEntity
                || entity instanceof PufferfishEntity
                || entity instanceof SquidEntity
                || entity instanceof GlowSquidEntity
                || entity instanceof DolphinEntity
                || entity instanceof TurtleEntity
                || entity instanceof AxolotlEntity)
                && !targets.getValue("Мобов")) {
            return false;
        }

        return !entity.isInvulnerable() && entity.isAlive() && !(entity instanceof ArmorStandEntity);
    }

    public static boolean isNPC(PlayerEntity player) {
        if (player == null || mc.player == null) return false;

        if (player.hasCustomName() || player.isCustomNameVisible()) {
            return true;
        }

        if (mc.getNetworkHandler() != null) {
            if (mc.getNetworkHandler().getPlayerListEntry(player.getUuid()) == null) {
                return true;
            }
        }

        if (player.getUuid() != null) {
            if (player.getUuid().version() == 2 || player.getUuid().toString().startsWith("00000000-0000-")) {
                return true;
            }
        }

        if (mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry != null && entry.getLatency() < 0) {
                return true;
            }
        }

        String name = player.getName().getString();
        if (name.startsWith("§") || name.contains("[NPC]") || name.toLowerCase().contains("npc") || name.contains("ЖМИ")) {
            return true;
        }

        return false;
    }

    @EventHandler
    public void onDisplay(VisualRotEvent e) {

    }

    @EventHandler
    public void onDisplay(EventDisplay e) {

    }

    private static final RenderPipeline CUBE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/aura_target_cube"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer CUBE_LAYER = RenderLayer.of(
            "aura_target_cube",
            RenderSetup.builder(CUBE_PIPELINE)
                    .translucent()
                    .expectedBufferSize(1 << 14)
                    .build()
    );

    private float cubeRotationY;
    private float cubeRotationX;
    private float cubeTargetY;
    private float cubeTargetX;
    private float cubeHitFlash;
    private int cubePrevHurtTime;
    private long cubeLastUpdate = System.currentTimeMillis();
    private LivingEntity cubeTrackedTarget;
    private Vec3d cubeLastCenter;
    private float cubeLastHalf = 0.6F;
    private double cubeLastFeetY;
    private boolean cubeShattered;
    private final java.util.List<CubeFragment> cubeFragments = new java.util.ArrayList<>();
    private final java.util.Random cubeRandom = new java.util.Random();
    private Matrix4f cubeMatrix;

    @EventHandler
    public void onCubeTick(EventTick event) {

    }

    public void resetCubeState() {
        cubeRotationY = 0.0F;
        cubeRotationX = 0.0F;
        cubeTargetY = 0.0F;
        cubeTargetX = 0.0F;
        cubeHitFlash = 0.0F;
        cubePrevHurtTime = 0;
        cubeLastUpdate = System.currentTimeMillis();
        cubeTrackedTarget = null;
        cubeLastCenter = null;
        cubeLastHalf = 0.6F;
        cubeLastFeetY = 0.0D;
        cubeShattered = false;
        cubeFragments.clear();
        cubeMatrix = null;
    }

    public void resetLightningState() {

    }

    public void resetOrbsState() {

    }

    private float[][] buildCubeArms(float half) {
        float armLength = half * 0.46F;
        float inner = half - armLength;
        float[][] arms = new float[24][];
        int index = 0;
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
                for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                    float cornerX = sideX * half;
                    float cornerY = sideY * half;
                    float cornerZ = sideZ * half;
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, sideX * inner, cornerY, cornerZ};
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, sideY * inner, cornerZ};
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, cornerY, sideZ * inner};
                }
            }
        }
        return arms;
    }

    private void renderCubeGlow(EventRender3D event, Quaternionf rotation,
                                double relativeX, double relativeY, double relativeZ,
                                float half, float coreHalf, int baseColor, float appear,
                                VertexConsumerProvider.Immediate immediate) {
        RenderLayer glowLayer = RotationProcess.ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"));
        VertexConsumer glowConsumer = immediate.getBuffer(glowLayer);
        MatrixStack matrices = event.getMatrixStack();
        Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
        int glowColor = multiplyCubeAlpha(replaceCubeAlpha(baseColor, 55), 0.45F * appear);
        float glowSize = coreHalf * 5.0F;

        for (float[] arm : buildCubeArms(half)) {
            for (int index = 0; index <= 2; index++) {
                float progress = index * 0.5F;
                float localX = arm[0] + (arm[3] - arm[0]) * progress;
                float localY = arm[1] + (arm[4] - arm[1]) * progress;
                float localZ = arm[2] + (arm[5] - arm[2]) * progress;
                Vector3f point = rotation.transform(new Vector3f(localX, localY, localZ));
                drawCubeGlowSprite(glowConsumer, matrices, cameraRotation,
                        relativeX + point.x, relativeY + point.y, relativeZ + point.z,
                        glowSize, glowColor);
            }
        }
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
                for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                    Vector3f point = rotation.transform(
                            new Vector3f(sideX * half, sideY * half, sideZ * half)
                    );
                    drawCubeGlowSprite(glowConsumer, matrices, cameraRotation,
                            relativeX + point.x, relativeY + point.y, relativeZ + point.z,
                            glowSize * 1.2F, glowColor);
                }
            }
        }
        immediate.draw(glowLayer);
    }

    private void drawCubeGlowSprite(VertexConsumer consumer, MatrixStack matrices,
                                    Quaternionf cameraRotation, double x, double y, double z,
                                    float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(cameraRotation);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        cubeGlowVertex(consumer, matrix, -size, -size, 0.0F, 0.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, -size, 0.0F, 1.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, size, 0.0F, 1.0F, 0.0F, color);
        cubeGlowVertex(consumer, matrix, -size, size, 0.0F, 0.0F, 0.0F, color);
        matrices.pop();
    }
    private void preventEnteringHitboxStrafe(EventMoveInput e, LivingEntity target) {
        if (target == null || mc.player == null) return;

        float forward = e.getForward();
        float strafe = e.getStrafe();

        double minDist = (target.getWidth() / 2.0) + (mc.player.getWidth() / 2.0) + 0.1;

        double maxBackDist = minDist + 0.55;

        double dx = mc.player.getX() - target.getX();
        double dz = mc.player.getZ() - target.getZ();
        double distToCenter = Math.sqrt(dx * dx + dz * dz);

        double speed = Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z);
        if (speed < 0.01) speed = 0.28;

        double yawRad = Math.toRadians(mc.player.getYaw());

        if (distToCenter > maxBackDist) {

            double tdx = target.getX() - mc.player.getX();
            double tdz = target.getZ() - mc.player.getZ();
            float targetYaw = (float) (Math.toDegrees(Math.atan2(tdz, tdx)) - 90.0);

            final double angle = MathHelper.wrapDegrees(Math.toDegrees(direction(targetYaw, 1.0F, 0.0F)));
            float closestForward = 1, closestStrafe = 0, closestDiff = Float.MAX_VALUE;
            for (float pf = -1F; pf <= 1F; pf += 1F) {
                for (float ps = -1F; ps <= 1F; ps += 1F) {
                    if (pf == 0 && ps == 0) continue;
                    double pa = MathHelper.wrapDegrees(Math.toDegrees(direction(mc.player.getYaw(), pf, ps)));
                    float diff = (float) Math.abs(angle - pa);
                    if (diff < closestDiff) {
                        closestDiff = diff;
                        closestForward = pf;
                        closestStrafe = ps;
                    }
                }
            }

            if (closestForward < 0) closestForward = 1.0F;
            e.setForward(closestForward);
            e.setStrafe(closestStrafe);
            return;
        }

        double predictedX = mc.player.getX()
                - Math.sin(yawRad) * forward * speed
                + Math.cos(yawRad) * strafe * speed;
        double predictedZ = mc.player.getZ()
                + Math.cos(yawRad) * forward * speed
                + Math.sin(yawRad) * strafe * speed;

        double pdx = predictedX - target.getX();
        double pdz = predictedZ - target.getZ();
        double predictedDist = Math.sqrt(pdx * pdx + pdz * pdz);

        if (predictedDist < minDist) {
            if (distToCenter < maxBackDist) {
                e.setForward(-1.0f);
            } else {
                e.setForward(0);
            }
        } else if (forward < 0) {
            if (distToCenter >= maxBackDist) {
                e.setForward(0);
            }
        }

        if (strafe != 0) {
            double strafeOnlyX = mc.player.getX() + Math.cos(yawRad) * strafe * speed;
            double strafeOnlyZ = mc.player.getZ() + Math.sin(yawRad) * strafe * speed;
            double sdx = strafeOnlyX - target.getX();
            double sdz = strafeOnlyZ - target.getZ();
            if (Math.sqrt(sdx * sdx + sdz * sdz) < minDist) {
                e.setStrafe(0);
            }
        }
    }

    private void targetedClingCorrection(EventMoveInput e, LivingEntity target) {
        if (target == null || mc.player == null) return;

        Vec3d targetVel = target.getVelocity();
        double predTicks = 2.0;
        double targetX = target.getX() + targetVel.x * predTicks;
        double targetZ = target.getZ() + targetVel.z * predTicks;

        double dx = targetX - mc.player.getX();
        double dz = targetZ - mc.player.getZ();
        double dist = Math.hypot(dx, dz);

        float angleToTarget = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        float inputStrafe = e.getStrafe();

        float desiredYaw = angleToTarget;

        if (inputStrafe != 0) {
            desiredYaw += (inputStrafe > 0 ? -45.0F : 45.0F);
        }

        float playerYaw = mc.player.getYaw();
        final double desiredAngleDeg = MathHelper.wrapDegrees(Math.toDegrees(direction(desiredYaw, 1.0F, 0.0F)));

        float closestForward = 1.0F;
        float closestStrafe = 0.0F;
        float closestDiff = Float.MAX_VALUE;

        for (float pf = -1.0F; pf <= 1.0F; pf += 1.0F) {
            for (float ps = -1.0F; ps <= 1.0F; ps += 1.0F) {
                if (pf == 0 && ps == 0) continue;
                double pa = MathHelper.wrapDegrees(Math.toDegrees(direction(playerYaw, pf, ps)));
                float diff = (float) Math.abs(desiredAngleDeg - pa);
                if (diff < closestDiff) {
                    closestDiff = diff;
                    closestForward = pf;
                    closestStrafe = ps;
                }
            }
        }

        if (closestForward < 0 && dist > 0.3) {
            closestForward = 1.0F;
        }

        e.setForward(closestForward);
        e.setStrafe(closestStrafe);

        if (mc.player.isOnGround() && dist > 0.2) {
            mc.player.setSprinting(true);
        }
    }

    private void cubeGlowVertex(VertexConsumer consumer, Matrix4f matrix,
                                float x, float y, float z, float u, float v, int color) {
        consumer.vertex(matrix, x, y, z)
                .color(color)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);
    }
    public static double direction(float rotationYaw, float moveForward, float moveStrafing) {
        if (moveForward < 0.0F) {
            rotationYaw += 180.0F;
        }

        float forward = 1.0F;
        if (moveForward < 0.0F) {
            forward = -0.5F;
        }

        if (moveForward > 0.0F) {
            forward = 0.5F;
        }

        if (moveStrafing > 0.0F) {
            rotationYaw -= 90.0F * forward;
        }

        if (moveStrafing < 0.0F) {
            rotationYaw += 90.0F * forward;
        }

        return Math.toRadians((double)rotationYaw);
    }

    private void drawCornerCube(VertexConsumer consumer, Quaternionf rotation,
                                double relativeX, double relativeY, double relativeZ,
                                float centerX, float centerY, float centerZ,
                                float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f n000 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY - thickness, centerZ - thickness));
        Vector3f n100 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY - thickness, centerZ - thickness));
        Vector3f n110 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY + thickness, centerZ - thickness));
        Vector3f n010 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY + thickness, centerZ - thickness));
        Vector3f n001 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY - thickness, centerZ + thickness));
        Vector3f n101 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY - thickness, centerZ + thickness));
        Vector3f n111 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY + thickness, centerZ + thickness));
        Vector3f n011 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY + thickness, centerZ + thickness));

        faceCubeQuad(consumer, cubeMatrix, n000, n100, n110, n010, color);
        faceCubeQuad(consumer, cubeMatrix, n001, n011, n111, n101, color);
        faceCubeQuad(consumer, cubeMatrix, n000, n001, n101, n100, color);
        faceCubeQuad(consumer, cubeMatrix, n010, n110, n111, n011, color);
        faceCubeQuad(consumer, cubeMatrix, n000, n010, n011, n001, color);
        faceCubeQuad(consumer, cubeMatrix, n100, n101, n111, n110, color);
    }

    private void drawCubeEdgeBar(VertexConsumer consumer, Quaternionf rotation,
                                 double relativeX, double relativeY, double relativeZ,
                                 float[] arm, float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f start = new Vector3f(arm[0], arm[1], arm[2]);
        Vector3f end = new Vector3f(arm[3], arm[4], arm[5]);
        Vector3f direction = new Vector3f(end).sub(start);

        Vector3f firstNormal;
        Vector3f secondNormal;
        if (Math.abs(direction.x) > 1.0E-5F) {
            firstNormal = new Vector3f(0.0F, thickness, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
        } else if (Math.abs(direction.y) > 1.0E-5F) {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
        } else {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, thickness, 0.0F);
        }

        Vector3f start00 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).sub(firstNormal).sub(secondNormal));
        Vector3f start10 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).add(firstNormal).sub(secondNormal));
        Vector3f start11 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).add(firstNormal).add(secondNormal));
        Vector3f start01 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).sub(firstNormal).add(secondNormal));
        Vector3f end00 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).sub(firstNormal).sub(secondNormal));
        Vector3f end10 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).add(firstNormal).sub(secondNormal));
        Vector3f end11 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).add(firstNormal).add(secondNormal));
        Vector3f end01 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).sub(firstNormal).add(secondNormal));

        emitCubeBox(consumer, start00, start10, start11, start01, end00, end10, end11, end01, color);
    }

    private Vector3f cubeLocalToRelative(Quaternionf rotation,
                                         double relativeX, double relativeY, double relativeZ,
                                         Vector3f local) {
        rotation.transform(local);
        local.add((float) relativeX, (float) relativeY, (float) relativeZ);
        return local;
    }

    private void emitCubeBox(VertexConsumer consumer,
                             Vector3f start00, Vector3f start10, Vector3f start11, Vector3f start01,
                             Vector3f end00, Vector3f end10, Vector3f end11, Vector3f end01,
                             int color) {
        faceCubeQuad(consumer, cubeMatrix, start00, end00, end10, start10, color);
        faceCubeQuad(consumer, cubeMatrix, start10, end10, end11, start11, color);
        faceCubeQuad(consumer, cubeMatrix, start11, end11, end01, start01, color);
        faceCubeQuad(consumer, cubeMatrix, start01, end01, end00, start00, color);
    }

    private void faceCubeQuad(VertexConsumer consumer, Matrix4f matrix,
                              Vector3f first, Vector3f second, Vector3f third, Vector3f fourth,
                              int color) {
        consumer.vertex(matrix, first.x, first.y, first.z).color(color);
        consumer.vertex(matrix, second.x, second.y, second.z).color(color);
        consumer.vertex(matrix, third.x, third.y, third.z).color(color);
        consumer.vertex(matrix, fourth.x, fourth.y, fourth.z).color(color);
    }

    private void shatterCube() {
        float half = cubeLastHalf;
        Vec3d center = cubeLastCenter;
        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(cubeRotationY))
                .rotateX((float) Math.toRadians(cubeRotationX));
        double groundY = cubeLastFeetY + 0.05D;

        for (float[] arm : buildCubeArms(half)) {
            Vector3f start = rotation.transform(new Vector3f(arm[0], arm[1], arm[2]));
            Vector3f end = rotation.transform(new Vector3f(arm[3], arm[4], arm[5]));
            Vec3d worldStart = center.add(start.x, start.y, start.z);
            Vec3d worldEnd = center.add(end.x, end.y, end.z);
            Vec3d fragmentCenter = worldStart.add(worldEnd).multiply(0.5D);
            Vector3f offset = new Vector3f(
                    (float) (worldEnd.x - fragmentCenter.x),
                    (float) (worldEnd.y - fragmentCenter.y),
                    (float) (worldEnd.z - fragmentCenter.z)
            );

            Vec3d outward = fragmentCenter.subtract(center);
            if (outward.lengthSquared() < 1.0E-6D) {
                outward = new Vec3d(cubeRandom.nextDouble() - 0.5D, 0.0D,
                        cubeRandom.nextDouble() - 0.5D);
            }
            outward = outward.normalize();
            double speed = 0.12D + cubeRandom.nextDouble() * 0.14D;
            Vec3d velocity = outward.multiply(speed).add(
                    (cubeRandom.nextDouble() - 0.5D) * 0.06D,
                    0.08D + cubeRandom.nextDouble() * 0.16D,
                    (cubeRandom.nextDouble() - 0.5D) * 0.06D
            );

            Vector3f axis = new Vector3f(
                    cubeRandom.nextFloat() - 0.5F,
                    cubeRandom.nextFloat() - 0.5F,
                    cubeRandom.nextFloat() - 0.5F
            );
            if (axis.lengthSquared() < 1.0E-6F) {
                axis.set(0.0F, 1.0F, 0.0F);
            }
            axis.normalize();
            float angularSpeed = 0.12F + cubeRandom.nextFloat() * 0.28F;
            int maxAge = 50 + cubeRandom.nextInt(30);
            cubeFragments.add(new CubeFragment(fragmentCenter, offset, velocity, axis,
                    angularSpeed, groundY, maxAge));
        }
    }

    private void updateCubeFragments() {
        java.util.Iterator<CubeFragment> iterator = cubeFragments.iterator();
        while (iterator.hasNext()) {
            CubeFragment fragment = iterator.next();
            fragment.previousCenter = fragment.center;
            fragment.previousOffset = new Vector3f(fragment.offset);
            fragment.center = fragment.center.add(fragment.velocity);
            fragment.velocity = new Vec3d(
                    fragment.velocity.x * 0.98D,
                    fragment.velocity.y - 0.028D,
                    fragment.velocity.z * 0.98D
            );

            if (fragment.center.y <= fragment.groundY && fragment.velocity.y < 0.0D) {
                fragment.center = new Vec3d(fragment.center.x, fragment.groundY, fragment.center.z);
                fragment.velocity = new Vec3d(
                        fragment.velocity.x * 0.55D,
                        -fragment.velocity.y * 0.38D,
                        fragment.velocity.z * 0.55D
                );
                fragment.angularSpeed *= 0.6F;
            }

            Quaternionf spin = new Quaternionf().fromAxisAngleRad(
                    fragment.axis.x, fragment.axis.y, fragment.axis.z, fragment.angularSpeed
            );
            fragment.offset = spin.transform(new Vector3f(fragment.offset));
            fragment.age++;
            if (fragment.age >= fragment.maxAge) {
                iterator.remove();
            }
        }
    }

    private void drawCubeFragmentBar(VertexConsumer consumer,
                                     float startX, float startY, float startZ,
                                     float endX, float endY, float endZ,
                                     float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f start = new Vector3f(startX, startY, startZ);
        Vector3f end = new Vector3f(endX, endY, endZ);
        Vector3f direction = new Vector3f(end).sub(start);
        if (direction.lengthSquared() < 1.0E-10F) {
            return;
        }
        direction.normalize();
        Vector3f reference = Math.abs(direction.y) < 0.99F
                ? new Vector3f(0.0F, 1.0F, 0.0F)
                : new Vector3f(1.0F, 0.0F, 0.0F);
        Vector3f firstNormal = new Vector3f();
        direction.cross(reference, firstNormal).normalize().mul(thickness);
        Vector3f secondNormal = new Vector3f();
        direction.cross(firstNormal, secondNormal).normalize().mul(thickness);

        Vector3f start00 = new Vector3f(start).sub(firstNormal).sub(secondNormal);
        Vector3f start10 = new Vector3f(start).add(firstNormal).sub(secondNormal);
        Vector3f start11 = new Vector3f(start).add(firstNormal).add(secondNormal);
        Vector3f start01 = new Vector3f(start).sub(firstNormal).add(secondNormal);
        Vector3f end00 = new Vector3f(end).sub(firstNormal).sub(secondNormal);
        Vector3f end10 = new Vector3f(end).add(firstNormal).sub(secondNormal);
        Vector3f end11 = new Vector3f(end).add(firstNormal).add(secondNormal);
        Vector3f end01 = new Vector3f(end).sub(firstNormal).add(secondNormal);
        emitCubeBox(consumer, start00, start10, start11, start01,
                end00, end10, end11, end01, color);
    }

    private float getCubeDistanceScale(Vec3d cameraPos, double worldX, double worldY, double worldZ) {
        double deltaX = worldX - cameraPos.x;
        double deltaY = worldY - cameraPos.y;
        double deltaZ = worldZ - cameraPos.z;
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        return (float) Math.max(0.1D, distance * 0.007D);
    }

    private int getCubeEspColor() {
        int color = ColorUtil.getClientColor1(1);
        if (((color >> 24) & 0xFF) == 0) {
            color |= 0xFF000000;
        }
        return color;
    }

    private int multiplyCubeAlpha(int color, float multiplier) {
        int alpha = MathHelper.clamp((int) (((color >> 24) & 0xFF) * multiplier), 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private int replaceCubeAlpha(int color, int alpha) {
        return (MathHelper.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private int blendCubeColor(int first, int second, float factor) {
        float clampedFactor = MathHelper.clamp(factor, 0.0F, 1.0F);
        int firstRed = (first >> 16) & 0xFF;
        int firstGreen = (first >> 8) & 0xFF;
        int firstBlue = first & 0xFF;
        int firstAlpha = (first >> 24) & 0xFF;
        int secondRed = (second >> 16) & 0xFF;
        int secondGreen = (second >> 8) & 0xFF;
        int secondBlue = second & 0xFF;
        int secondAlpha = (second >> 24) & 0xFF;
        int red = (int) (firstRed + (secondRed - firstRed) * clampedFactor);
        int green = (int) (firstGreen + (secondGreen - firstGreen) * clampedFactor);
        int blue = (int) (firstBlue + (secondBlue - firstBlue) * clampedFactor);
        int alpha = (int) (firstAlpha + (secondAlpha - firstAlpha) * clampedFactor);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static class CubeFragment {
        private Vec3d previousCenter;
        private Vec3d center;
        private Vector3f previousOffset;
        private Vector3f offset;
        private Vec3d velocity;
        private final Vector3f axis;
        private float angularSpeed;
        private final double groundY;
        private final int maxAge;
        private int age;

        private CubeFragment(Vec3d center, Vector3f offset, Vec3d velocity, Vector3f axis,
                             float angularSpeed, double groundY, int maxAge) {
            this.previousCenter = center;
            this.center = center;
            this.previousOffset = new Vector3f(offset);
            this.offset = offset;
            this.velocity = velocity;
            this.axis = axis;
            this.angularSpeed = angularSpeed;
            this.groundY = groundY;
            this.maxAge = maxAge;
        }
    }

    private void equipBestWeapon() {
        if (mc.player == null) return;
        int bestSlot = -1;
        float maxDamage = -1.0F;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            float dmg = getWeaponDamage(stack);
            if (dmg > maxDamage) {
                maxDamage = dmg;
                bestSlot = i;
            }
        }

        if (bestSlot != -1 && bestSlot != mc.player.getInventory().getSelectedSlot() && maxDamage > getWeaponDamage(mc.player.getMainHandStack())) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(bestSlot));
            }
            if (mc.interactionManager != null) {
                mc.interactionManager.syncSelectedSlot();
            }
        }
    }

    private float getWeaponDamage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0F;
        net.minecraft.item.Item item = stack.getItem();
        boolean isMace = item == Items.MACE || item instanceof net.minecraft.item.MaceItem
                || stack.getName().getString().toLowerCase().contains("булава")
                || stack.getName().getString().toLowerCase().contains("mace");
        if (isMace) {
            // В воздухе при реальном падении булава имеет высший приоритет
            daunleak.base.module.impl.movement.MaceHelper maceHelper = daunleak.base.module.impl.movement.MaceHelper.get();
            float minF = (maceHelper != null && maceHelper.isEnabled()) ? maceHelper.minFall.getValue() : 1.5F;
            if (mc.player != null && !mc.player.isOnGround() && mc.player.getVelocity().y < 0.0 && mc.player.fallDistance >= minF) {
                return 15.0F + (float) Math.min(mc.player.fallDistance * 3.0F, 30.0F);
            }
            // На земле или при обычном прыжке меч или топор эффективнее булавы
            return 6.0F;
        }
        if (item == Items.NETHERITE_SWORD) return 9.0F;
        if (item == Items.NETHERITE_AXE) return 9.5F;
        if (item == Items.DIAMOND_SWORD) return 8.0F;
        if (item == Items.DIAMOND_AXE) return 8.5F;
        if (item == Items.IRON_SWORD) return 7.0F;
        if (item == Items.IRON_AXE) return 7.5F;
        if (item == Items.STONE_SWORD) return 6.0F;
        if (item == Items.STONE_AXE) return 6.5F;
        if (item == Items.GOLDEN_SWORD || item == Items.WOODEN_SWORD) return 5.0F;
        if (item == Items.GOLDEN_AXE || item == Items.WOODEN_AXE) return 5.5F;
        return 1.0F;
    }

    public String getSwapBypassMode() {
        if (AutoSwap.INSTANCE != null && AutoSwap.INSTANCE.getBypass() != null) {
            return AutoSwap.INSTANCE.getBypass().getValue();
        }
        return "Обычный";
    }

    public boolean isMaxDamageSwapping() {
        return isEnabled() && (swapTargetSlot != -1 || grimStage > 0 || swapBypassTicks > 0);
    }

    public void abortMaxDamageSwap() {
        resetGrim();
        swapTargetSlot = -1;
        swapBypassTicks = 0;
        swapCooldown = 0;
        restoreSprint();
    }

    private void updateMaxDamage() {
        if (!maxDamage.getValue()) {
            if (hasSwappedToMaxDamage) {
                restorePreviousOffhand();
            }
            return;
        }

        if (mc.player == null || mc.world == null) return;

        if (AutoTotem.INSTANCE != null && AutoTotem.INSTANCE.isEnabled()) {
            if (AutoTotem.INSTANCE.isDanger() || AutoTotem.INSTANCE.isSwapping()) {
                if (hasSwappedToMaxDamage) {
                    hasSwappedToMaxDamage = false;
                }
                return;
            }
        }

        if (swapCooldown > 0) {
            swapCooldown--;
        }

        String bp = getSwapBypassMode();

        if (bp.equals("Grim+") && grimStage > 0) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
            }

            switch (grimStage) {
                case 1 -> {
                    executeGrimStep1();
                    grimStage = 2;
                }
                case 2 -> {
                    executeGrimStep2();
                    grimStage = 3;
                }
                case 3 -> {
                    executeGrimStep3();
                    grimStage = 4;
                }
                case 4 -> {
                    executeGrimStep4();
                    grimStage = 0;
                    restoreSprint();
                }
            }
            return;
        }

        if (!bp.equals("Обычный") && !bp.equals("Grim+") && swapBypassTicks > 0) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
            }
            swapBypassTicks--;

            if (swapBypassTicks == 1) {
                performSwap();
            }

            if (swapBypassTicks == 0) {
                restoreSprint();
            }
            return;
        }

        if (swapCooldown > 0 || swapTargetSlot != -1 || grimStage > 0) {
            return;
        }

        if (AutoTotem.INSTANCE != null && AutoTotem.INSTANCE.isEnabled() && (AutoTotem.INSTANCE.isDanger() || AutoTotem.INSTANCE.isSwapping())) {
            return;
        }

        boolean shouldHaveMaxDamage = target != null && !isTargetHoldingWeapon(target) && !isHoldingMace();

        if (shouldHaveMaxDamage) {
            if (!isOffhandMaxDamage()) {
                int slot = findMaxDamageItemSlot();
                if (slot != -1) {
                    ItemStack currentOffhand = mc.player.getOffHandStack();
                    if (!currentOffhand.isEmpty()) {
                        String rawName = Formatting.strip(currentOffhand.getName().getString());
                        previousOffhandItemName = (rawName != null && !rawName.isEmpty()) ? rawName : null;
                        previousOffhandItem = currentOffhand.getItem();
                    } else {
                        previousOffhandItemName = null;
                        previousOffhandItem = Items.AIR;
                    }
                    previousOffhandSlot = slot;
                    hasSwappedToMaxDamage = true;
                    triggerSwap(slot);
                }
            }
        } else {
            if (hasSwappedToMaxDamage) {
                restorePreviousOffhand();
            }
        }
    }

    private boolean isTargetHoldingWeapon(LivingEntity entity) {
        if (entity == null) return false;
        return isDangerousWeapon(entity.getMainHandStack()) || isDangerousWeapon(entity.getOffHandStack());
    }

    private boolean isDangerousWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)) {
            return true;
        }
        net.minecraft.item.Item item = stack.getItem();
        return item instanceof net.minecraft.item.CrossbowItem
                || item instanceof net.minecraft.item.TridentItem
                || item instanceof net.minecraft.item.BowItem
                || item instanceof net.minecraft.item.EndCrystalItem
                || stack.isOf(Items.END_CRYSTAL);
    }

    private void triggerSwap(int slot) {
        swapTargetSlot = slot;
        String bp = getSwapBypassMode();
        if (bp.equals("Grim+")) {
            grimOriginalSelectedSlot = mc.player != null ? mc.player.getInventory().getSelectedSlot() : 0;
            grimTargetSlot = slot;
            grimStage = 1;
            grimSwappedInventory = false;
            grimChangedSelectedSlot = false;
            disableSprint();
            swapCooldown = 5;
        } else if (bp.equals("FunTime")) {
            disableSprint();
            swapBypassTicks = 3;
            swapCooldown = 3;
        } else if (bp.equals("SpookyTime")) {
            disableSprint();
            swapBypassTicks = 2;
            swapCooldown = 2;
        } else {
            performSwap();
            swapCooldown = 2;
        }
    }

    private void executeGrimStep1() {
        if (mc.player == null || mc.interactionManager == null) return;
        if (grimTargetSlot >= 9 && grimTargetSlot <= 35) {
            mc.interactionManager.clickSlot(0, grimTargetSlot, grimOriginalSelectedSlot, SlotActionType.SWAP, mc.player);
            grimSwappedInventory = true;
        } else if (grimTargetSlot >= 36 && grimTargetSlot <= 44) {
            int hotbarIndex = grimTargetSlot - 36;
            if (hotbarIndex != grimOriginalSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(hotbarIndex);
                if (mc.player.networkHandler != null) {
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(hotbarIndex));
                }
                grimChangedSelectedSlot = true;
            }
        }
    }

    private void executeGrimStep2() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ORIGIN,
                Direction.DOWN
        ));
    }

    private void executeGrimStep3() {
        if (mc.player == null || mc.interactionManager == null) return;
        if (grimSwappedInventory) {
            mc.interactionManager.clickSlot(0, grimTargetSlot, grimOriginalSelectedSlot, SlotActionType.SWAP, mc.player);
        }
    }

    private void executeGrimStep4() {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(grimOriginalSelectedSlot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(grimOriginalSelectedSlot));
            }
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
        }
        swapTargetSlot = -1;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private void resetGrim() {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (grimSwappedInventory && grimStage == 2 && mc.interactionManager != null) {
                mc.interactionManager.clickSlot(0, grimTargetSlot, grimOriginalSelectedSlot, SlotActionType.SWAP, mc.player);
            }
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(grimOriginalSelectedSlot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(grimOriginalSelectedSlot));
            }
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
        }
        grimStage = 0;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private void restorePreviousOffhand() {
        int slot = findPreviousOffhandSlot();
        hasSwappedToMaxDamage = false;

        if (slot != -1) {
            triggerSwap(slot);
        }
    }

    private int findPreviousOffhandSlot() {
        if (mc.player == null) return -1;

        if (previousOffhandItem == Items.AIR || (previousOffhandItem == null && previousOffhandItemName == null)) {
            if (previousOffhandSlot >= 9 && previousOffhandSlot < 45) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(previousOffhandSlot).getStack();
                if (stack.isEmpty()) {
                    return previousOffhandSlot;
                }
            }
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
                if (stack.isEmpty()) {
                    return i;
                }
            }
            return -1;
        }

        if (previousOffhandSlot >= 9 && previousOffhandSlot < 45) {
            ItemStack stack = mc.player.playerScreenHandler.getSlot(previousOffhandSlot).getStack();
            if (!stack.isEmpty()) {
                if (previousOffhandItemName != null && matchesItemName(stack, previousOffhandItemName.trim().toLowerCase())) {
                    return previousOffhandSlot;
                }
                if (previousOffhandItem != null && stack.getItem() == previousOffhandItem) {
                    return previousOffhandSlot;
                }
            }
        }

        if (previousOffhandItemName != null && !previousOffhandItemName.isEmpty()) {
            String targetName = previousOffhandItemName.trim().toLowerCase();
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
                if (stack.isEmpty()) continue;
                if (matchesItemName(stack, targetName)) {
                    return i;
                }
            }
        }

        if (previousOffhandItem != null && previousOffhandItem != Items.AIR) {
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
                if (stack.getItem() == previousOffhandItem) {
                    return i;
                }
            }
        }

        for (net.minecraft.item.Item fallback : java.util.List.of(Items.TOTEM_OF_UNDYING, Items.SHIELD, Items.PLAYER_HEAD, Items.FIREWORK_STAR, Items.GOLDEN_APPLE)) {
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
                if (stack.getItem() == fallback) {
                    return i;
                }
            }
        }

        if (previousOffhandSlot >= 9 && previousOffhandSlot < 45) {
            ItemStack stack = mc.player.playerScreenHandler.getSlot(previousOffhandSlot).getStack();
            if (!stack.isEmpty() && !isMaxDamageItem(stack)) {
                return previousOffhandSlot;
            }
        }

        return -1;
    }

    private void performSwap() {
        if (swapTargetSlot == -1) return;

        if (mc.player != null) {
            mc.player.setSprinting(false);
        }

        doSwap(swapTargetSlot);

        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
        }

        swapTargetSlot = -1;
    }

    private void doSwap(int slot) {
        if (mc.player == null || mc.interactionManager == null) return;
        if (slot >= 36 && slot <= 44) {
            int hotbarSlot = slot - 36;
            mc.interactionManager.clickSlot(0, 45, hotbarSlot, SlotActionType.SWAP, mc.player);
        } else {
            mc.interactionManager.clickSlot(0, slot, 0, SlotActionType.SWAP, mc.player);
            mc.interactionManager.clickSlot(0, 45, 0, SlotActionType.SWAP, mc.player);
            mc.interactionManager.clickSlot(0, slot, 0, SlotActionType.SWAP, mc.player);
        }
    }

    private int findMaxDamageItemSlot() {
        if (mc.player == null) return -1;
        java.util.List<String> list = Client.get().maxDamageManager().getItems();
        if (list.isEmpty()) return -1;

        for (String targetName : list) {
            String cleanTarget = targetName.trim().toLowerCase();
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.playerScreenHandler.getSlot(i).getStack();
                if (stack.isEmpty()) continue;
                if (matchesItemName(stack, cleanTarget)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private boolean isMaxDamageItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        java.util.List<String> list = Client.get().maxDamageManager().getItems();
        for (String name : list) {
            if (matchesItemName(stack, name.trim().toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private boolean isOffhandMaxDamage() {
        if (mc.player == null) return false;
        return isMaxDamageItem(mc.player.getOffHandStack());
    }

    private boolean matchesItemName(ItemStack stack, String cleanTarget) {
        if (stack == null || stack.isEmpty() || cleanTarget == null || cleanTarget.isEmpty()) return false;

        String displayName = Formatting.strip(stack.getName().getString());
        if (displayName != null) {
            String cleanDisplay = displayName.trim().toLowerCase();
            if (cleanDisplay.equals(cleanTarget) || cleanDisplay.contains(cleanTarget) || cleanTarget.contains(cleanDisplay)) {
                return true;
            }
        }

        String rawName = stack.getItem().getName().getString().toLowerCase();
        if (rawName.contains(cleanTarget)) {
            return true;
        }

        return false;
    }

    private void disableSprint() {
        if (!swapSprintPaused) {
            Sprint.pushPause(1000);
            swapSprintPaused = true;
        }

        String bp = getSwapBypassMode();
        int stopTicks = bp.equals("Grim+") ? 5 : (bp.equals("FunTime") ? 6 : 3);
        stoptick = stopTicks;
        InventoryMove.stopTick(stopTicks);

        if (mc.player != null) {
            mc.player.setSprinting(false);
            if (mc.options != null && mc.options.sprintKey != null) {
                mc.options.sprintKey.setPressed(false);
            }
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, false, false)));
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            }
        }
    }

    private void restoreSprint() {
        if (!swapSprintPaused) return;

        swapSprintPaused = false;
        Sprint.popPause();
        if (mc.player != null && mc.player.networkHandler != null && mc.player.input != null) {
            mc.player.networkHandler.sendPacket(new PlayerInputC2SPacket(mc.player.input.playerInput));
        }
    }
}
