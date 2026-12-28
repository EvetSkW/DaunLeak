package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.HandAnimationEvent;
import daunleak.base.manager.event_impl.SwingDurationEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.DelimiterSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

@ModuleInfo(
        name = "Swing Animation",
        desc = "Кастомная анимация взмаха рукой",
        category = Category.RENDER
)
public class SwingAnimation extends Module {

    /** статический инстанс, чтобы миксин мог достать настройки */
    private static SwingAnimation instance;

    public static SwingAnimation getInstance() {
        return instance != null ? instance : Instance.get(SwingAnimation.class);
    }

    public static SwingAnimation get() {
        return getInstance();
    }

    /*
     * HMI включается через режим "HMI" в настройке "Мод".
     */
    public final ModeSetting mode = new ModeSetting(
            this,
            "Мод",
            "Smooth",
            "Никакой",
            "Smooth",
            "Self",
            "Self 2",
            "Down",
            "Forward",
            "Touch",
            "BlockHit",
            "Pander",
            "Curt",
            "HMI",
            "Первый",
            "Второй",
            "Третий",
            "Четвёртый",
            "Пятый",
            "Шестой",
            "Низ",
            "Нет",
            "Кастомный"
    );

    /*
     * Оставлено для совместимости, если где-то в проекте есть обращение к customHands.
     * В GUI не показывается и HMI больше не включает.
     */
    public final BooleanSetting customHands = new BooleanSetting(this, "Кастомные руки", false)
            .setVisible(() -> false);

    public final SliderSetting power = new SliderSetting(this, "Сила", 3, 0F, 10F, 1F)
            .setVisible(() ->
                    !isHmiMode()
                            && !mode.getValue().equals("Pander")
                            && !mode.is("BlockHit")
                            && !mode.getValue().equals("Forward")
                            && !mode.getValue().equals("Curt")
                            && !mode.getValue().equals("Никакой")
            );

    /*
     * Скорость НЕ прячется в HMI.
     */
    public final SliderSetting speed = new SliderSetting(this, "Скорость", 7F, 0F, 10F, 1F);

    public final SliderSetting angle = new SliderSetting(this, "Угол", 90, 0F, 360, 5F)
            .setVisible(() ->
                    !isHmiMode()
                            && (mode.getValue().equals("Self") || mode.getValue().equals("Self 2") || mode.is("Третий"))
            );

    // ---------------- КАСТОМНЫЕ РУКИ / HMI (HeldItemRendererHmiMixin) ----------------

    public final BooleanSetting swapHands = new BooleanSetting(this, "Поменять руки", false)
            .setVisible(this::isHmiMode);

    public final ModeSetting handsAnimation = new ModeSetting(
            this,
            "Тип анимации",
            "Обычная",
            "Обычная",
            "Шарп"
    ).setVisible(this::isHmiMode);

    public final SliderSetting handsSmoothness = new SliderSetting(
            this,
            "Плавность",
            1F,
            0.35F,
            2.5F,
            0.05F
    ).setVisible(this::isHmiMode);

    public final BooleanSetting climbAndCrawl = new BooleanSetting(this, "Ползание / лазание", true)
            .setVisible(this::isHmiMode);

    public final BooleanSetting swimmingAnimation = new BooleanSetting(this, "Анимация плавания", true)
            .setVisible(this::isHmiMode);

    public final BooleanSetting mb3DCompat = new BooleanSetting(this, "Совместимость с 3D моделями", false)
            .setVisible(this::isHmiMode);

    public final BooleanSetting swordGripFix = new BooleanSetting(this, "Фикс удержания меча", true)
            .setVisible(this::isHmiMode);

    public final SliderSetting swordScale = new SliderSetting(this, "Размер меча", 1.0F, 0.3F, 2.0F, 0.05F)
            .setVisible(this::isHmiMode);

    public final SliderSetting swordX = new SliderSetting(this, "Смещение меча X", 0.0F, -1.0F, 1.0F, 0.02F)
            .setVisible(this::isHmiMode);

    public final SliderSetting swordY = new SliderSetting(this, "Смещение меча Y", 0.0F, -1.0F, 1.0F, 0.02F)
            .setVisible(this::isHmiMode);

    public final SliderSetting swordZ = new SliderSetting(this, "Смещение меча Z", 0.0F, -1.0F, 1.0F, 0.02F)
            .setVisible(this::isHmiMode);

    // ---------------- СОВМЕСТИМОСТЬ С РЕДАКТОРОМ И РУКАМИ ----------------

    public ModeSetting swingMode = mode;
    public ModeSetting typeSwing = new ModeSetting(this, "Тип", "Первый", "Второй").setVisible(() -> mode.is("Третий"));
    public SliderSetting swingPowessss = angle;

    public ButtonSetting openCustomGui = new ButtonSetting(this, "Открыть редактор", () -> {
        if (mc.currentScreen != null) {
            mc.setScreen(new daunleak.base.screen.CustomSwingAnimationScreen(mc.currentScreen));
        }
    }).setVisible(() -> mode.is("Кастомный"));

    public CustomSwingSettings customSettings = new CustomSwingSettings();

    public static class CustomSwingSettings {
        public float xOffset = 0.56f;
        public float yOffset = -0.52f;
        public float zOffset = -0.72f;
        public float xRotation = -180.0f;
        public float yRotation = 0.0f;
        public float zRotation = 0.0f;
        public float animationSpeed = 1.0f;
        public float animationSize = 6.0f;
        public float hue = 0.0f;
        public float saturation = 1.0f;
        public float brightness = 1.0f;
        public float alpha = 1.0f;
    }

    public ModeSetting easeSwin = new ModeSetting(this, "Режим интерполяции", "Первый", "Второй", "Третий")
            .setVisible(() -> !isHmiMode());

    public ModeSetting handSize = new ModeSetting(this, "Размер руки", "Обычный", "Маленький", "Бейби", "Кастомный");
    public SliderSetting customHandSize = new SliderSetting(this, "Кастомный размер", 0.5F, 0.1F, 2.0F, 0.05F)
            .setVisible(() -> handSize.is("Кастомный"));

    public DelimiterSetting rightHandDelimiter = new DelimiterSetting(this, "Правая рука");
    public SliderSetting rightX = new SliderSetting(this, "Правая X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rightY = new SliderSetting(this, "Правая Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rightZ = new SliderSetting(this, "Правая Z", 0.0F, -2.0F, 2.0F, 0.05F);

    public DelimiterSetting leftHandDelimiter = new DelimiterSetting(this, "Левая рука");
    public SliderSetting leftX = new SliderSetting(this, "Левая X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting leftY = new SliderSetting(this, "Левая Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting leftZ = new SliderSetting(this, "Левая Z", 0.0F, -2.0F, 2.0F, 0.05F);

    public BooleanSetting auraOnly = new BooleanSetting(this, "Только с аурой", false);

    public SliderSetting animSpeed = speed;
    public SliderSetting animSize = power;

    public SwingAnimation() {
        instance = this;
    }

    public boolean isHmiMode() {
        return mode.is("HMI");
    }

    /** используется миксином */
    public static boolean isCustomHandsActive() {
        SwingAnimation m = getInstance();
        return m != null && m.isEnabled() && m.isHmiMode();
    }

    public boolean isSharpAnimation() {
        return handsAnimation.is("Шарп");
    }

    public float getSmoothness() {
        return MathHelper.clamp(handsSmoothness.getValue(), 0.35F, 2.5F);
    }

    public float getHandScale() {
        return switch (handSize.getValue()) {
            case "Маленький" -> 0.7F;
            case "Бейби" -> 0.45F;
            case "Кастомный" -> customHandSize.getValue();
            default -> 1.0F;
        };
    }

    public void applyHandScale(MatrixStack matrices, Arm arm) {
        if (!isEnabled() || !auraCheck()) return;
        Hands hands = Hands.get();
        if (hands != null && hands.shouldApplyTransforms()) return;

        float s = getHandScale();
        if (s != 1.0F) {
            matrices.scale(s, s, s);
        }
    }

    public void applyHandTranslation(MatrixStack matrices, Arm arm) {
        if (!isEnabled() || !auraCheck()) return;
        Hands hands = Hands.get();
        if (hands != null && hands.shouldApplyTransforms()) return;

        float x = arm == Arm.RIGHT ? rightX.getValue() : leftX.getValue();
        float y = arm == Arm.RIGHT ? rightY.getValue() : leftY.getValue();
        float z = arm == Arm.RIGHT ? rightZ.getValue() : leftZ.getValue();
        if (x != 0.0F || y != 0.0F || z != 0.0F) {
            matrices.translate(x, y, z);
        }
    }

    public static void interactItem(Hand hand) {
        if (mc.player == null) return;
        mc.player.swingHand(Hand.MAIN_HAND);
        sendSequencedPacket(id ->
                new PlayerInteractItemC2SPacket(hand, id,
                        mc.player.getYaw(),
                        mc.player.getPitch())
        );
    }

    public static void sendSequencedPacket(SequencedPacketCreator packetCreator) {
        if (mc.interactionManager != null && mc.world != null) {
            mc.interactionManager.sendSequencedPacket(mc.world, packetCreator);
        }
    }

    @EventHandler
    public void onSwingDuration(SwingDurationEvent e) {
        if (!auraCheck()) {
            return;
        }

        if (mc.player == null) return;
        Item item = mc.player.getStackInHand(Hand.MAIN_HAND).getItem();
        if (item == Items.AIR) return;

        float s = mode.is("Кастомный") ? customSettings.animationSpeed : (speed.getValue() > 0 ? (speed.getValue() / 7.0F) : 1.0F);

        e.setAnimation(s);
        e.cancel();
    }

    @EventHandler
    public void onEvent(HandAnimationEvent event) {
        if (!isEnabled() || !auraCheck() || mc.player == null) {
            return;
        }

        if (event.getArm() != mc.player.getMainArm()) {
            return;
        }

        MatrixStack matrices = event.getMatrices();
        float swingProgress = event.getSwingProgress();
        float equipProgress = event.getEquipProgress();
        Arm arm = event.getArm();

        if (isHmiMode()) {
            return;
        }

        String curMode = mode.getValue();

        switch (curMode) {
            case "Никакой", "Smooth", "Self", "Self 2", "Down", "Forward", "Touch", "BlockHit", "Pander", "Curt" -> {
                renderSwordAnimation(matrices, swingProgress, equipProgress, arm);
                event.cancel();
            }
            case "Первый" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * 0.56F, -0.52F, -0.72F);
                float g = sinSmooth;
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -180.0F * size / 10));
                matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(g * (rightHand ? -60.0F * size / 10 : 60.0F * size / 10)));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(g * (rightHand ? -60.0F * size / 10 : 60.0F * size / 10)));
                event.cancel();
            }
            case "Второй" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * 0.56F, -0.42F, -0.72F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSmooth * -(24 * size)));
                matrices.translate(0, -0.1, 0);
                event.cancel();
            }
            case "Третий" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * 0.7F, -0.35F, -0.9);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 60));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -60));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((-angle.getValue() - (typeSwing.is("Первый") ? (size * 24) * sinSmooth : -(size * 24) * sinSmooth))));
                event.cancel();
            }
            case "Четвёртый" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * (0.2F - 0.1 * sinSmooth * (0.25F * size)), 0, -0.2F - 0.2 * sinSmooth * (0.25F * size));
                applyEquipOffset(matrices, arm, 0);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(50f - 4 * sinSmooth * (0.35F * size)));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (-60f + (0.6F * size * sinSmooth))));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * (110f + 40f * sinSmooth * (0.2F * size))));
                event.cancel();
            }
            case "Пятый" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);

                matrices.translate(i * 0.56F, -0.42F, -0.72F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(t * 360));
                matrices.translate(0, -0.1, 0);
                event.cancel();
            }
            case "Шестой" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * 0.7F, -0.35F, -0.9);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 65));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -10));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((-90 - (size * 24) * sinSmooth)));
                event.cancel();
            }
            case "Низ" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);
                float size = power.getValue();

                matrices.translate(i * 0.56F, -0.52F - (sinSmooth * size / 10), -0.72F);
                event.cancel();
            }
            case "Кастомный" -> {
                boolean rightHand = arm == Arm.RIGHT;
                int i = rightHand ? 1 : -1;
                float t = getInterpolation(swingProgress);
                float sinSmooth = getSinSmooth(swingProgress, t);

                float xOff = i * customSettings.xOffset;
                float yOff = customSettings.yOffset;
                float zOff = customSettings.zOffset;

                matrices.translate(xOff, yOff, zOff);

                float xRot = customSettings.xRotation + (customSettings.animationSize * sinSmooth);
                float yRot = customSettings.yRotation + (i * customSettings.animationSize * sinSmooth * 0.5f);
                float zRot = customSettings.zRotation + (i * customSettings.animationSize * sinSmooth * 0.5f);

                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(xRot));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yRot));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(zRot));
                event.cancel();
            }
        }
    }

    private float getInterpolation(float swingProgress) {
        if (easeSwin.is("Первый")) {
            return (float) Easings.SINE_OUT.ease(swingProgress);
        } else if (easeSwin.is("Третий")) {
            return swingProgress;
        } else {
            return (float) Easings.BACK_OUT.ease(swingProgress);
        }
    }

    private float getSinSmooth(float swingProgress, float back) {
        if (easeSwin.is("Третий")) {
            return (float) Math.sin(swingProgress * (Math.PI / 2) * 2);
        }
        float sin1 = MathHelper.sin(back * back * (float) Math.PI);
        float sin2 = MathHelper.sin(MathHelper.sqrt(back) * (float) Math.PI);
        return sin1 * sin2;
    }

    public void renderSwordAnimation(MatrixStack matrices, float swingProgress, float equipProgress, Arm arm) {
        /*
         * Если выбран режим HMI — обычные Swing Animations
         * вообще не трогают MatrixStack.
         */
        if (isHmiMode()) {
            return;
        }

        var anim = (float) Math.sin(swingProgress * (Math.PI / 2) * 2);
        var sin2 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);

        switch (mode.getValue()) {
            case "Никакой", "Нет" -> {
                matrices.translate(0.56F, -0.52F + equipProgress * -0.6F, -0.72F);

                float f = -0.4F * MathHelper.sin(MathHelper.sqrt(swingProgress) * 3.1415927F);
                float g = 0.2F * MathHelper.sin(MathHelper.sqrt(swingProgress) * 6.2831855F);
                float h = -0.2F * MathHelper.sin(swingProgress * 3.1415927F);

                matrices.translate(f, g, h);

                int i = arm == Arm.RIGHT ? 1 : -1;
                float f2 = MathHelper.sin(swingProgress * swingProgress * 3.1415927F);

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f2 * -20.0F)));

                float g2 = MathHelper.sin(MathHelper.sqrt(swingProgress) * 3.1415927F);

                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * g2 * -20.0F));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g2 * -80.0F));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
            }

            case "Smooth" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);

                var swingPower = power.getValue() * 10.0F;
                var f = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (45.0F + f * (-swingPower / 4.0F))));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (sin2 * -(swingPower / 4.0F))));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (sin2 * -swingPower)));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-45.0F));
            }

            case "Self 2" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-30));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (-angle.getValue() - (power.getValue() * 10) * anim)));
            }

            case "Forward" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                matrices.translate(0, 0, -0.3 * sin2);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sin2 * -35));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sin2 * 35));
            }

            case "Self" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (-angle.getValue() - (power.getValue() * 10) * anim)));
            }

            case "Down" -> {
                matrices.translate(0.56F, -0.52F - (anim * power.getValue() / 24), -0.72F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-30));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
            }

            case "Touch" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                matrices.scale(1F, 1F, (float) (1 + anim * power.getValue() / 4));
                matrices.translate(0, 0, -0.265f);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100));
            }

            case "Curt" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);

                var sqrtSwing = MathHelper.sqrt(swingProgress);
                var sinMain = MathHelper.sin(sqrtSwing * (float) Math.PI);
                var sinExtra = MathHelper.sin(swingProgress * (float) Math.PI);

                matrices.translate(
                        0.4f - sinMain * 0.2f,
                        -0.2f + sinMain * 0.3f,
                        -0.5f - sinExtra * 0.2f
                );

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(91));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40 + sinMain * -100));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60));
            }

            case "Pander" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                matrices.scale(0.8f, 0.8f, 0.8f);

                var anim2 = 1.0F - equipProgress;

                matrices.translate(
                        0.3 - anim * 0.15f,
                        0.2f - anim2 * 0.12f,
                        -0.15f - anim * 0.13f
                );

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(76 - (10 * anim)));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-16 - (8 * anim)));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-83 - (26 * anim)));
            }

            case "BlockHit" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);

                var f = MathHelper.sin((float) (swingProgress * swingProgress * Math.PI));

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0f));

                var g = MathHelper.sin((float) (MathHelper.sqrt(swingProgress) * Math.PI));

                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f * -20.0f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(g * -20.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -80.0f));

                matrices.translate(0.4f, 0.2f, 0.2f);
                matrices.translate(-0.5f, 0.08f, 0.0f);

                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(20.0F));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(20.0F));
            }
        }
    }

    public boolean auraCheck() {
        if (!auraOnly.getValue()) return true;
        AttackAura hitAura = AttackAura.get();
        return hitAura != null && hitAura.isEnabled() && AttackAura.target != null;
    }

    public void onEatAnimsHands(MatrixStack matrices, float tickDelta, Arm arm, ItemStack stack, PlayerEntity player) {
        float f = (float) player.getItemUseTimeLeft() - tickDelta + 1.0F;
        float g = f / (float) stack.getMaxUseTime(player);
        if (g < 0.8F) {
            float h = MathHelper.abs(MathHelper.cos(f / 5.0F * (float) Math.PI) * 0.015F);
            matrices.translate(0.0F, h, 0.0F);
        }

        float h = 1.0F - (float) Math.pow((double) g, (double) 27.0F);
        int i = arm == Arm.RIGHT ? 1 : -1;
        matrices.translate(h * 0.6F * (float) i, h * -0.5F, h * 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * h * 90.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(h * 10.0F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * h * 30.0F));
    }

    private void applyEquipOffset(MatrixStack matrices, Arm arm, float equipProgress) {
        int i = arm == Arm.RIGHT ? 1 : -1;
        matrices.translate((float) i * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
    }
}
