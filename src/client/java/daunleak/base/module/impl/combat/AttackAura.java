package daunleak.base.module.impl.combat;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import daunleak.base.manager.event_impl.*;
import daunleak.base.module.impl.movement.InventoryMove;
import daunleak.base.module.impl.movement.Sprint;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.animal.*;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fish.AbstractSchoolingFish;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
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
import daunleak.base.utils.math.InputCodes;

import java.util.concurrent.ThreadLocalRandom;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

@ModuleInfo(
        name = "Attack Aura",
        desc = "Автоматически наводится и атакует цель",
        category = Category.COMBAT,
        key = InputCodes.KEY_R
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
    private net.minecraft.world.item.Item previousOffhandItem = null;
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
    private Vec3 lastTargetPos = null;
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

                    float lastAuraYaw = mc.player.getYRot();
                    float lastAuraPitch = mc.player.getXRot();
                    mc.player.setYRot(lastAuraYaw);
                    mc.player.setXRot(lastAuraPitch);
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
                Vec3 eyePos = mc.player.getEyePosition();
                Vec3 diff = lastTargetPos.subtract(eyePos);
                double distSq = diff.x * diff.x + diff.z * diff.z;
                if (distSq > 0.0001) {
                    goalYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
                    goalPitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(diff.y, Math.sqrt(distSq))), -90.0F, 90.0F);
                }
            }

            float currentYaw = mc.player.getYRot();
            float currentPitch = mc.player.getXRot();

            float yawDiff = Mth.wrapDegrees(goalYaw - currentYaw);
            float pitchDiff = goalPitch - currentPitch;

            float speed = 20.0F;
            float stepYaw = Math.min(Math.abs(yawDiff), speed);
            float stepPitch = Math.min(Math.abs(pitchDiff), speed * 0.75F);

            if (Math.abs(yawDiff) < 1.0F && Math.abs(pitchDiff) < 1.0F) {
                mc.player.setYRot(goalYaw);
                mc.player.yHeadRot = goalYaw;
                mc.player.yBodyRot = goalYaw;
                mc.player.setXRot(goalPitch);
                spaceTimesHoldTicks++;
                if (spaceTimesHoldTicks >= 3) {
                    spaceTimesOtvodkaActive = false;
                    mc.player.setYRot(FreeLookUtil.freeYaw);
                    mc.player.yHeadRot = FreeLookUtil.freeYaw;
                    mc.player.yBodyRot = FreeLookUtil.freeYaw;
                    mc.player.setXRot(FreeLookUtil.freePitch);
                    FreeLookUtil.setActive(false);
                    RotationProcess.resetParentTimeout();
                }
            } else {
                float deltaYaw = GCD.getSensitivity(Mth.clamp(yawDiff, -stepYaw, stepYaw));
                float deltaPitch = GCD.getSensitivity(Mth.clamp(pitchDiff, -stepPitch, stepPitch));

                float newYaw = currentYaw + deltaYaw;
                float newPitch = Mth.clamp(currentPitch + deltaPitch, -90.0F, 90.0F);

                mc.player.setYRot(newYaw);
                mc.player.yHeadRot = newYaw;
                mc.player.yBodyRot = newYaw;
                mc.player.setXRot(newPitch);
            }
        }

        if (smoothOtvodkaActive && mc.player != null && target == null) {
            float speed = 10.0F;
            float currentYaw = mc.player.getYRot();
            float currentPitch = mc.player.getXRot();

            float yawDiff = Mth.wrapDegrees(smoothTargetYaw - currentYaw);
            float pitchDiff = smoothTargetPitch - currentPitch;

            float step = speed * 0.5F;

            if (Math.abs(yawDiff) < step && Math.abs(pitchDiff) < step) {

                mc.player.setYRot(smoothTargetYaw);
                mc.player.setXRot(smoothTargetPitch);
                FreeLookUtil.freeYaw = smoothTargetYaw;
                FreeLookUtil.freePitch = smoothTargetPitch;
                smoothOtvodkaActive = false;
            } else {
                float newYaw = currentYaw + yawDiff * (step / Math.max(Math.abs(yawDiff), step));
                float newPitch = currentPitch + pitchDiff * (step / Math.max(Math.abs(pitchDiff), step));
                mc.player.setYRot(newYaw);
                mc.player.setXRot(Mth.clamp(newPitch, -90.0F, 90.0F));
                FreeLookUtil.freeYaw = newYaw;
                FreeLookUtil.freePitch = Mth.clamp(newPitch, -90.0F, 90.0F);
            }
        }

        if (target != null) {
            smoothOtvodkaActive = false;
            spaceTimesOtvodkaActive = false;
            spaceTimesHoldTicks = 0;
            if (target.isAlive()) {
                lastTargetPos = target.getBoundingBox().getCenter();
                lastTargetYaw = lastYaw != 0 ? lastYaw : mc.player.getYRot();
                lastTargetPitch = lastPitch != 0 ? lastPitch : mc.player.getXRot();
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

        boolean screenCheck = noattackto.getValue("Открыт контейнер") && mc.gui.screen() != null  && !(mc.gui.screen() instanceof Menu);

        return baseCheck ||  screenCheck;
    }

    public void attackEntity() {
        if (target == null) {
            return;
        }

        Backtrack backtrack = Backtrack.get();
        boolean useBt = attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled();
        Backtrack.Position bestBt = useBt ? backtrack.getBestPosition(target) : null;

        double dist = bestBt != null ? Backtrack.getDistanceToBox(mc.player.getEyePosition(), bestBt.box) : AuraUtility.getStrictDistance(target);
        boolean isMaceAir = isHoldingMace() && !mc.player.onGround();
        double effectiveRange = attackRange.getValue();
        if (isMaceAir && mc.player.getDeltaMovement().y < -0.1) {
            effectiveRange += 0.15F;
        }

        if (dist >= effectiveRange) {
            return;
        }
        float[] ranges = getRanges();
        ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};

        UpdateAttack.antiMissesHittingUpdate(target, false, true, false);

        double rayReach = effectiveRange + (isMaceAir ? 0.35F : 0.2F);
        boolean isAimDirectlyOnTarget = (bestBt != null && bestBt.box.clip(mc.player.getEyePosition(), mc.player.getEyePosition().add(mc.player.getViewVector(1.0F).scale(rayReach))).isPresent())
                || RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), rayReach, target)
                || isCurrentAimOnTarget()
                || (!raycast.getValue() && AuraUtility.calculateFOVFromCamera(target) <= (isMaceAir ? 75.0 : 60.0));

        if (raycast.getValue() && !isCurrentAimOnTarget()) {
            if (!isMaceAir || !RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), rayReach, target)) {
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
        boolean maceOnCooldown = holdingMace && (mc.player.getCooldowns().getCooldownPercent(mc.player.getMainHandItem(), 0.0F) > 0.0F);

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
                eventMoveInput.setInput(new Input(false, false, false, false, false, false, false));
            }
            return;
        }

        if (target != null && mc.player != null && mc.level != null) {
            if (UpdateAttack.resetSprintTick(target, getRanges()) && target != null && !AttackUtility.hasMovementRestrictions() && typeSprint.is("Legit")) {
                eventMoveInput.setForward(0);
                eventMoveInput.setStrafe(0);
            }
        }
        if (target != null && mc.player != null && mc.level != null && typeMove.is("Свободная")) {

            MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), mc.gameRenderer.mainCamera().yRot());
        }

        if (target != null && mc.player != null && mc.level != null && typeMove.is("Совмещенная")) {
            preventEnteringHitboxStrafe(eventMoveInput, target);
        }

        if (target != null && mc.player != null && mc.level != null && (typeMove.is("Таргетированная") || typeMove.is("Таргетированный"))) {
            targetedClingCorrection(eventMoveInput, target);
        }

        if (target != null && mc.player != null && mc.level != null && typeMove.is("Сфокусированная") && ServerUtil.isFunTime()) {
            if (!mc.player.isUnderWater()) {
                if (ServerUtil.isCopyTime()) {

                    Vec3 vec3d = AuraUtility.getVector2(target);
                    float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), yaw);

                } else {
                    Vec3 vec = target.position().subtract(mc.player.getEyePosition()).normalize();

                    float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), yaw);

                }
            }
        }
        if (target != null && mc.player != null && mc.level != null && typeMove.is("Сфокусированная") && !ServerUtil.isFunTime()) {

            if (ServerUtil.isCopyTime()) {

                Vec3 vec3d = AuraUtility.getVector2(target);
                float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), yaw);

            } else {
                Vec3 vec = target.position().subtract(mc.player.getEyePosition()).normalize();

                float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), yaw);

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
    public Vec3 targetPoint;
    public Vec3 currentPoint;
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

        if (target == null || mc.player == null || mc.level == null) {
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
        if(mc.player != null && mc.gameRenderer.mainCamera() != null && mc.level != null) {
            lastPitch = mc.gameRenderer.mainCamera().xRot();
            lastYaw = mc.gameRenderer.mainCamera().yRot();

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
            lastAuraYaw = mc.player.getYRot();
            lastAuraPitch = mc.player.getXRot();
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

                mc.player.setYRot(lastFreeYaw);
                mc.player.setXRot(lastFreePitch);
                FreeLookUtil.freeYaw = lastFreeYaw;
                FreeLookUtil.freePitch = lastFreePitch;
            } else {

                mc.player.setYRot(lastAuraYaw);
                mc.player.setXRot(lastAuraPitch);
                FreeLookUtil.freeYaw = lastAuraYaw;
                FreeLookUtil.freePitch = lastAuraPitch;
            }
        }

        if(mc.player != null && mc.gameRenderer.mainCamera() != null && mc.level != null) {
            lastPitch = mc.gameRenderer.mainCamera().xRot();
            lastYaw = mc.gameRenderer.mainCamera().yRot();
        }

        if (hasSwappedToMaxDamage) {
            int slot = findPreviousOffhandSlot();
            if (slot != -1 && mc.player != null && mc.gameMode != null) {
                doSwap(slot);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundContainerClosePacket(0));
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
            lastYaw = mc.player.getYRot();
            lastPitch = mc.player.getXRot();
            FreeLookUtil.freeYaw = mc.player.getYRot();
            FreeLookUtil.freePitch = mc.player.getXRot();
        }
    }

    public boolean isHoldingMace() {
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandItem();
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof net.minecraft.world.item.MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    public boolean isMaceCritCondition() {
        if (!maceCrits.getValue()) return false;
        LocalPlayer player = mc.player;
        if (player == null) return false;
        if (!isHoldingMace()) return false;
        if (player.onGround() || player.isFallFlying() || player.onClimbable()) return false;
        if (player.isInWater() || player.isInLava() || player.isEyeInFluid(net.minecraft.tags.FluidTags.LAVA)) return false;
        if (player.isPassenger() || player.isSleeping() || player.getAbilities().flying) return false;
        if (player.getCooldowns().getCooldownPercent(player.getMainHandItem(), 0.0F) > 0.0F) return false;
        return player.fallDistance > 3.0F || (player.fallDistance > 1.5F && player.getDeltaMovement().y < 0.0);
    }

    private void updateTarget() {
        if (FakePlayer.fakePlayer != null
                && FakePlayer.fakePlayer.isAlive()
                && isValidTarget(FakePlayer.fakePlayer)) {
            target = FakePlayer.fakePlayer;
            return;
        }

        java.util.List<LivingEntity> entities = new java.util.ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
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
                            return pos.box.getCenter().distanceToSqr(mc.player.getEyePosition());
                        }
                    }
                    return entity.getBoundingBox().getCenter().distanceToSqr(mc.player.getEyePosition());
                }));
            }
            case "Здоровье" -> {

                entities.sort(java.util.Comparator.comparingDouble(LivingEntity::getHealth));
            }
            case "Угол" -> {

                Vec3 eyePos = mc.player.getEyePosition();
                Vec3 lookVec = mc.player.getViewVector(1.0F).normalize();

                entities.sort(java.util.Comparator.comparingDouble(entity -> {
                    Vec3 targetPos = entity.getBoundingBox().getCenter();
                    Vec3 toTarget = targetPos.subtract(eyePos).normalize();

                    double dotProduct = lookVec.dot(toTarget);
                    double angle = Math.acos(Mth.clamp(dotProduct, -1.0, 1.0));

                    float yaw = (float) Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
                    float pitch = (float) Mth.clamp(
                            -Math.toDegrees(Math.atan2(toTarget.y, Math.hypot(toTarget.x, toTarget.z))),
                            -90F, 90F
                    );

                    double yawDelta = Math.abs(Mth.wrapDegrees(yaw - mc.player.getYRot()));
                    double pitchDelta = Math.abs(pitch - mc.player.getXRot());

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
        Vec3 targetPos = entity.position().add(0, entity.getBbHeight() * 0.5, 0);
        Vec3 vec = targetPos.subtract(mc.player.getEyePosition());

        float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
        float pitch = (float) Mth.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90F, 90F);

        float yawDelta = Mth.wrapDegrees(yaw - Rotation.cameraYaw());
        float pitchDelta = pitch - Rotation.cameraPitch();
        return Math.hypot(yawDelta, pitchDelta);
    }

    public EntityHitResult getAttackRaycastResult() {
        if (mc.player == null) return null;
        Vec3 eyePos = mc.player.getEyePosition(1.0F);
        Vec3 lookVec = mc.player.getViewVector(1.0F);
        float reach = (attackRange.getValue() + preRange.getValue()) * 2.0f;
        Vec3 reachVec = eyePos.add(lookVec.scale(reach));

        return ProjectileUtil.getEntityHitResult(
                mc.player,
                eyePos,
                reachVec,
                mc.player.getBoundingBox().inflate(reach),
                ex -> ex != mc.player && ex.isAlive(),
                reach * reach
        );
    }

    public boolean isCurrentAimOnTarget() {
        if (target == null || mc.player == null) {
            return false;
        }

        if (mc.player.isFallFlying() && target.isFallFlying()) {
            return RayTraceUtils.rayTraceEntity(mc.player.getYRot(), mc.player.getXRot(), attackRange.getValue() + preRange.getValue(), target);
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
                    Vec3 eye = mc.player.getEyePosition(1.0F);
                    Vec3 look = mc.player.getViewVector(1.0F).scale(rayReach);
                    if (bestBt.box.clip(eye, eye.add(look)).isPresent()) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof LocalPlayer) return false;

        double dx = entity.getX() - mc.player.getX();
        double dz = entity.getZ() - mc.player.getZ();
        double dy = mc.player.getY() - entity.getY();
        double horizDist = Math.hypot(dx, dz);

        boolean isMaceOrAir = isHoldingMace() || mc.player.fallDistance > 0.3f || (daunleak.base.module.impl.movement.MaceHelper.get() != null && daunleak.base.module.impl.movement.MaceHelper.get().isEnabled());
        double maxH = (maceHeightAim.getValue() && isMaceOrAir) ? maceHeight.getValue() : 4.0;

        Backtrack backtrack = Backtrack.get();
        boolean useBt = attackBacktrack.getValue() && backtrack != null && backtrack.isEnabled();
        Backtrack.Position bestBt = useBt ? backtrack.getBestPosition(entity) : null;
        double targetDist = bestBt != null ? Backtrack.getDistanceToBox(mc.player.getEyePosition(), bestBt.box) : mc.player.distanceTo(entity);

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
                || (entity instanceof Player pe && pe.isInvisibleTo(mc.player))
                || entity.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);

        if (isInvis && !targets.getValue("Невидимок")) return false;

        if (entity instanceof Player p) {
            if (AntiBot.isBot(p)) {
                boolean inTab = mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) != null;
                if (!targets.getValue("Невидимок") || !isInvis || !inTab) {
                    return false;
                }
            }
            if (isNPC(p) && !targets.getValue("NPC")) return false;
            if (Client.get().friendManager().isFriend(p.getName().getString()) && !targets.getValue("Друзей")) return false;
        }
        if (entity instanceof Player && !targets.getValue("Игроков")) return false;

        if (entity instanceof Player && entity.getArmorCoverPercentage() <= 0 && !targets.getValue("Голых игроков") && !isInvis) return false;

        if (entity instanceof Player && ((Player) entity).isCreative()) return false;

        if ((entity instanceof Enemy
                || entity instanceof Slime
                || entity instanceof Villager
                || entity instanceof Animal
                || entity instanceof AbstractFish
                || entity instanceof AbstractSchoolingFish
                || entity instanceof Cod
                || entity instanceof Salmon
                || entity instanceof TropicalFish
                || entity instanceof Pufferfish
                || entity instanceof Squid
                || entity instanceof GlowSquid
                || entity instanceof Dolphin
                || entity instanceof Turtle
                || entity instanceof Axolotl)
                && !targets.getValue("Мобов")) {
            return false;
        }

        return !entity.isInvulnerable() && entity.isAlive() && !(entity instanceof ArmorStand);
    }

    public static boolean isNPC(Player player) {
        if (player == null || mc.player == null) return false;

        if (player.hasCustomName() || player.isCustomNameVisible()) {
            return true;
        }

        if (mc.getConnection() != null) {
            if (mc.getConnection().getPlayerInfo(player.getUUID()) == null) {
                return true;
            }
        }

        if (player.getUUID() != null) {
            if (player.getUUID().version() == 2 || player.getUUID().toString().startsWith("00000000-0000-")) {
                return true;
            }
        }

        if (mc.getConnection() != null) {
            var entry = mc.getConnection().getPlayerInfo(player.getUUID());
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

    private static final RenderPipeline CUBE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/aura_target_cube"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderType CUBE_LAYER = RenderType.create(
            "aura_target_cube",
            RenderSetup.builder(CUBE_PIPELINE)
                    .sortOnUpload()
                    .createRenderSetup()
    );

    private float cubeRotationY;
    private float cubeRotationX;
    private float cubeTargetY;
    private float cubeTargetX;
    private float cubeHitFlash;
    private int cubePrevHurtTime;
    private long cubeLastUpdate = System.currentTimeMillis();
    private LivingEntity cubeTrackedTarget;
    private Vec3 cubeLastCenter;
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
                                MultiBufferSource.BufferSource immediate) {
        RenderType glowLayer = RotationProcess.ROMB_ESP.apply(Identifier.fromNamespaceAndPath("client", "textures/visuals/particles_2.png"));
        VertexConsumer glowConsumer = immediate.getBuffer(glowLayer);
        PoseStack matrices = event.getMatrixStack();
        Quaternionf cameraRotation = mc.gameRenderer.mainCamera().rotation();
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
        immediate.endBatch(glowLayer);
    }

    private void drawCubeGlowSprite(VertexConsumer consumer, PoseStack matrices,
                                    Quaternionf cameraRotation, double x, double y, double z,
                                    float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        matrices.pushPose();
        matrices.translate(x, y, z);
        matrices.rotate(cameraRotation);
        Matrix4f matrix = matrices.last().pose();
        cubeGlowVertex(consumer, matrix, -size, -size, 0.0F, 0.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, -size, 0.0F, 1.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, size, 0.0F, 1.0F, 0.0F, color);
        cubeGlowVertex(consumer, matrix, -size, size, 0.0F, 0.0F, 0.0F, color);
        matrices.popPose();
    }
    private void preventEnteringHitboxStrafe(EventMoveInput e, LivingEntity target) {
        if (target == null || mc.player == null) return;

        float forward = e.getForward();
        float strafe = e.getStrafe();

        double minDist = (target.getBbWidth() / 2.0) + (mc.player.getBbWidth() / 2.0) + 0.1;

        double maxBackDist = minDist + 0.55;

        double dx = mc.player.getX() - target.getX();
        double dz = mc.player.getZ() - target.getZ();
        double distToCenter = Math.sqrt(dx * dx + dz * dz);

        double speed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
        if (speed < 0.01) speed = 0.28;

        double yawRad = Math.toRadians(mc.player.getYRot());

        if (distToCenter > maxBackDist) {

            double tdx = target.getX() - mc.player.getX();
            double tdz = target.getZ() - mc.player.getZ();
            float targetYaw = (float) (Math.toDegrees(Math.atan2(tdz, tdx)) - 90.0);

            final double angle = Mth.wrapDegrees(Math.toDegrees(direction(targetYaw, 1.0F, 0.0F)));
            float closestForward = 1, closestStrafe = 0, closestDiff = Float.MAX_VALUE;
            for (float pf = -1F; pf <= 1F; pf += 1F) {
                for (float ps = -1F; ps <= 1F; ps += 1F) {
                    if (pf == 0 && ps == 0) continue;
                    double pa = Mth.wrapDegrees(Math.toDegrees(direction(mc.player.getYRot(), pf, ps)));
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

        Vec3 targetVel = target.getDeltaMovement();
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

        float playerYaw = mc.player.getYRot();
        final double desiredAngleDeg = Mth.wrapDegrees(Math.toDegrees(direction(desiredYaw, 1.0F, 0.0F)));

        float closestForward = 1.0F;
        float closestStrafe = 0.0F;
        float closestDiff = Float.MAX_VALUE;

        for (float pf = -1.0F; pf <= 1.0F; pf += 1.0F) {
            for (float ps = -1.0F; ps <= 1.0F; ps += 1.0F) {
                if (pf == 0 && ps == 0) continue;
                double pa = Mth.wrapDegrees(Math.toDegrees(direction(playerYaw, pf, ps)));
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

        if (mc.player.onGround() && dist > 0.2) {
            mc.player.setSprinting(true);
        }
    }

    private void cubeGlowVertex(VertexConsumer consumer, Matrix4f matrix,
                                float x, float y, float z, float u, float v, int color) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0.0F, 0.0F, 1.0F);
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
        consumer.addVertex(matrix, first.x, first.y, first.z).setColor(color);
        consumer.addVertex(matrix, second.x, second.y, second.z).setColor(color);
        consumer.addVertex(matrix, third.x, third.y, third.z).setColor(color);
        consumer.addVertex(matrix, fourth.x, fourth.y, fourth.z).setColor(color);
    }

    private void shatterCube() {
        float half = cubeLastHalf;
        Vec3 center = cubeLastCenter;
        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(cubeRotationY))
                .rotateX((float) Math.toRadians(cubeRotationX));
        double groundY = cubeLastFeetY + 0.05D;

        for (float[] arm : buildCubeArms(half)) {
            Vector3f start = rotation.transform(new Vector3f(arm[0], arm[1], arm[2]));
            Vector3f end = rotation.transform(new Vector3f(arm[3], arm[4], arm[5]));
            Vec3 worldStart = center.add(start.x, start.y, start.z);
            Vec3 worldEnd = center.add(end.x, end.y, end.z);
            Vec3 fragmentCenter = worldStart.add(worldEnd).scale(0.5D);
            Vector3f offset = new Vector3f(
                    (float) (worldEnd.x - fragmentCenter.x),
                    (float) (worldEnd.y - fragmentCenter.y),
                    (float) (worldEnd.z - fragmentCenter.z)
            );

            Vec3 outward = fragmentCenter.subtract(center);
            if (outward.lengthSqr() < 1.0E-6D) {
                outward = new Vec3(cubeRandom.nextDouble() - 0.5D, 0.0D,
                        cubeRandom.nextDouble() - 0.5D);
            }
            outward = outward.normalize();
            double speed = 0.12D + cubeRandom.nextDouble() * 0.14D;
            Vec3 velocity = outward.scale(speed).add(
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
            fragment.velocity = new Vec3(
                    fragment.velocity.x * 0.98D,
                    fragment.velocity.y - 0.028D,
                    fragment.velocity.z * 0.98D
            );

            if (fragment.center.y <= fragment.groundY && fragment.velocity.y < 0.0D) {
                fragment.center = new Vec3(fragment.center.x, fragment.groundY, fragment.center.z);
                fragment.velocity = new Vec3(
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

    private float getCubeDistanceScale(Vec3 cameraPos, double worldX, double worldY, double worldZ) {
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
        int alpha = Mth.clamp((int) (((color >> 24) & 0xFF) * multiplier), 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private int replaceCubeAlpha(int color, int alpha) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private int blendCubeColor(int first, int second, float factor) {
        float clampedFactor = Mth.clamp(factor, 0.0F, 1.0F);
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
        private Vec3 previousCenter;
        private Vec3 center;
        private Vector3f previousOffset;
        private Vector3f offset;
        private Vec3 velocity;
        private final Vector3f axis;
        private float angularSpeed;
        private final double groundY;
        private final int maxAge;
        private int age;

        private CubeFragment(Vec3 center, Vector3f offset, Vec3 velocity, Vector3f axis,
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
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            float dmg = getWeaponDamage(stack);
            if (dmg > maxDamage) {
                maxDamage = dmg;
                bestSlot = i;
            }
        }

        if (bestSlot != -1 && bestSlot != mc.player.getInventory().getSelectedSlot() && maxDamage > getWeaponDamage(mc.player.getMainHandItem())) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
            if (mc.player.connection != null) {
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(bestSlot));
            }
            if (mc.gameMode != null) {
                mc.gameMode.ensureHasSentCarriedItem();
            }
        }
    }

    private float getWeaponDamage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0F;
        net.minecraft.world.item.Item item = stack.getItem();
        boolean isMace = item == Items.MACE || item instanceof net.minecraft.world.item.MaceItem
                || stack.getHoverName().getString().toLowerCase().contains("булава")
                || stack.getHoverName().getString().toLowerCase().contains("mace");
        if (isMace) {
            // В воздухе при реальном падении булава имеет высший приоритет
            daunleak.base.module.impl.movement.MaceHelper maceHelper = daunleak.base.module.impl.movement.MaceHelper.get();
            float minF = (maceHelper != null && maceHelper.isEnabled()) ? maceHelper.minFall.getValue() : 1.5F;
            if (mc.player != null && !mc.player.onGround() && mc.player.getDeltaMovement().y < 0.0 && mc.player.fallDistance >= minF) {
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

        if (mc.player == null || mc.level == null) return;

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
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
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
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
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
                    ItemStack currentOffhand = mc.player.getOffhandItem();
                    if (!currentOffhand.isEmpty()) {
                        String rawName = ChatFormatting.stripFormatting(currentOffhand.getHoverName().getString());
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
        return isDangerousWeapon(entity.getMainHandItem()) || isDangerousWeapon(entity.getOffhandItem());
    }

    private boolean isDangerousWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(net.minecraft.tags.ItemTags.SWORDS)) {
            return true;
        }
        net.minecraft.world.item.Item item = stack.getItem();
        return item instanceof net.minecraft.world.item.CrossbowItem
                || item instanceof net.minecraft.world.item.TridentItem
                || item instanceof net.minecraft.world.item.BowItem
                || item instanceof net.minecraft.world.item.EndCrystalItem
                || stack.is(Items.END_CRYSTAL);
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
        if (mc.player == null || mc.gameMode == null) return;
        if (grimTargetSlot >= 9 && grimTargetSlot <= 35) {
            mc.gameMode.handleContainerInput(0, grimTargetSlot, grimOriginalSelectedSlot, ContainerInput.SWAP, mc.player);
            grimSwappedInventory = true;
        } else if (grimTargetSlot >= 36 && grimTargetSlot <= 44) {
            int hotbarIndex = grimTargetSlot - 36;
            if (hotbarIndex != grimOriginalSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(hotbarIndex);
                if (mc.player.connection != null) {
                    mc.player.connection.send(new ServerboundSetCarriedItemPacket(hotbarIndex));
                }
                grimChangedSelectedSlot = true;
            }
        }
    }

    private void executeGrimStep2() {
        if (mc.player == null || mc.player.connection == null) return;
        mc.player.connection.send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ZERO,
                Direction.DOWN
        ));
    }

    private void executeGrimStep3() {
        if (mc.player == null || mc.gameMode == null) return;
        if (grimSwappedInventory) {
            mc.gameMode.handleContainerInput(0, grimTargetSlot, grimOriginalSelectedSlot, ContainerInput.SWAP, mc.player);
        }
    }

    private void executeGrimStep4() {
        if (mc.player != null && mc.player.connection != null) {
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(grimOriginalSelectedSlot);
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(grimOriginalSelectedSlot));
            }
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }
        swapTargetSlot = -1;
        grimTargetSlot = -1;
        grimSwappedInventory = false;
        grimChangedSelectedSlot = false;
    }

    private void resetGrim() {
        if (mc.player != null && mc.player.connection != null) {
            if (grimSwappedInventory && grimStage == 2 && mc.gameMode != null) {
                mc.gameMode.handleContainerInput(0, grimTargetSlot, grimOriginalSelectedSlot, ContainerInput.SWAP, mc.player);
            }
            if (grimChangedSelectedSlot) {
                mc.player.getInventory().setSelectedSlot(grimOriginalSelectedSlot);
                mc.player.connection.send(new ServerboundSetCarriedItemPacket(grimOriginalSelectedSlot));
            }
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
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
                ItemStack stack = mc.player.inventoryMenu.getSlot(previousOffhandSlot).getItem();
                if (stack.isEmpty()) {
                    return previousOffhandSlot;
                }
            }
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                if (stack.isEmpty()) {
                    return i;
                }
            }
            return -1;
        }

        if (previousOffhandSlot >= 9 && previousOffhandSlot < 45) {
            ItemStack stack = mc.player.inventoryMenu.getSlot(previousOffhandSlot).getItem();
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
                ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                if (stack.isEmpty()) continue;
                if (matchesItemName(stack, targetName)) {
                    return i;
                }
            }
        }

        if (previousOffhandItem != null && previousOffhandItem != Items.AIR) {
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                if (stack.getItem() == previousOffhandItem) {
                    return i;
                }
            }
        }

        for (net.minecraft.world.item.Item fallback : java.util.List.of(Items.TOTEM_OF_UNDYING, Items.SHIELD, Items.PLAYER_HEAD, Items.FIREWORK_STAR, Items.GOLDEN_APPLE)) {
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
                if (stack.getItem() == fallback) {
                    return i;
                }
            }
        }

        if (previousOffhandSlot >= 9 && previousOffhandSlot < 45) {
            ItemStack stack = mc.player.inventoryMenu.getSlot(previousOffhandSlot).getItem();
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

        if (mc.player != null && mc.player.connection != null) {
            mc.player.connection.send(new ServerboundContainerClosePacket(0));
        }

        swapTargetSlot = -1;
    }

    private void doSwap(int slot) {
        if (mc.player == null || mc.gameMode == null) return;
        if (slot >= 36 && slot <= 44) {
            int hotbarSlot = slot - 36;
            mc.gameMode.handleContainerInput(0, 45, hotbarSlot, ContainerInput.SWAP, mc.player);
        } else {
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, 45, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
        }
    }

    private int findMaxDamageItemSlot() {
        if (mc.player == null) return -1;
        java.util.List<String> list = Client.get().maxDamageManager().getItems();
        if (list.isEmpty()) return -1;

        for (String targetName : list) {
            String cleanTarget = targetName.trim().toLowerCase();
            for (int i = 9; i < 45; i++) {
                ItemStack stack = mc.player.inventoryMenu.getSlot(i).getItem();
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
        return isMaxDamageItem(mc.player.getOffhandItem());
    }

    private boolean matchesItemName(ItemStack stack, String cleanTarget) {
        if (stack == null || stack.isEmpty() || cleanTarget == null || cleanTarget.isEmpty()) return false;

        String displayName = ChatFormatting.stripFormatting(stack.getHoverName().getString());
        if (displayName != null) {
            String cleanDisplay = displayName.trim().toLowerCase();
            if (cleanDisplay.equals(cleanTarget) || cleanDisplay.contains(cleanTarget) || cleanTarget.contains(cleanDisplay)) {
                return true;
            }
        }

        String rawName = stack.getHoverName().getString().toLowerCase();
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
            if (mc.options != null && mc.options.keySprint != null) {
                mc.options.keySprint.setDown(false);
            }
            if (mc.player.connection != null) {
                mc.player.connection.send(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, false, false)));
                mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
            }
        }
    }

    private void restoreSprint() {
        if (!swapSprintPaused) return;

        swapSprintPaused = false;
        Sprint.popPause();
        if (mc.player != null && mc.player.connection != null && mc.player.input != null) {
            mc.player.connection.send(new ServerboundPlayerInputPacket(mc.player.input.keyPresses));
        }
    }
}
