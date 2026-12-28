package daunleak.base.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.render.TargetOrbsRenderer;
import daunleak.base.utils.render.TargetLightningRenderer;

import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.InputStream;
import java.io.FileInputStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.Function;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

import static net.minecraft.client.gl.RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET;

@ModuleInfo(
        name = "Target Esp",
        desc = "Подсветка текущей цели атаки",
        category = Category.RENDER
)
public class TargetEsp extends Module implements ModulePreview {

    private static final Path SAVED_CUSTOM_IMAGE = Path.of("C:/Exclsuive/client1_21_11/targetesp.png");

    public ButtonSetting previewButton = PreviewSettings.button(this);

    public ModeSetting type = new ModeSetting(this, "Режим", "Призраки", "Картинка", "Кольцо", "Кубики", "Кристаллы", "Цепи", "Молнии");

    public ModeSetting typeGhost = new ModeSetting(this, "Тип призраков", "1", "2", "3", "4", "5", "6").setVisible(() -> type.is("Призраки"));
    public ModeSetting typeImages = new ModeSetting(this, "Тип картинки", "1", "2", "3").setVisible(() -> type.is("Картинка"));
    public ModeSetting typeRing = new ModeSetting(this, "Тип кольца", "1", "2", "3", "4").setVisible(() -> type.is("Кольцо"));

    public ModeSetting colorMode = new ModeSetting(this, "Цвет", "Theme", "Кастом").setVisible(() -> !type.is("Цепи"));
    public ColorSetting customColor = new ColorSetting(this, "Цвет кастом", 0xFF00FFFF).setVisible(() -> !type.is("Цепи") && colorMode.is("Кастом"));

    public SliderSetting speed = new SliderSetting(this, "Скорость", 1.0F, 0.1F, 3.0F, 0.05F).setVisible(() -> !type.is("Цепи") && !(type.is("Картинка") && (typeImages.is("1") || typeImages.is("2"))));
    public SliderSetting opacity = new SliderSetting(this, "Прозрачность", 1.0F, 0.1F, 1.0F, 0.05F).setVisible(() -> !type.is("Цепи"));
    public SliderSetting size = new SliderSetting(this, "Размер", 1.0F, 0.2F, 3.0F, 0.05F).setVisible(() -> !(type.is("Картинка") && (typeImages.is("1") || typeImages.is("2"))));
    public SliderSetting length = new SliderSetting(this, "Длина", 1.0F, 0.2F, 3.0F, 0.05F).setVisible(() -> !type.is("Цепи") && !type.is("Кристаллы") && !type.is("Кристалики") && !type.is("Кольцо") && !(type.is("Картинка") && (typeImages.is("1") || typeImages.is("2"))));

    public BooleanSetting saturation = new BooleanSetting(this, "Насыщенность", true);

    public BooleanSetting colorOnHit = new BooleanSetting(this, "Цвет при ударе", true);
    public ModeSetting hitColorMode = new ModeSetting(this, "Цвет удара", "Основной", "Кастом").setVisible(() -> colorOnHit.getValue());
    public ColorSetting customHitColor = new ColorSetting(this, "Кастомный цвет удара", 0xFFFF3333).setVisible(() -> colorOnHit.getValue() && hitColorMode.is("Кастом"));

    public SliderSetting sizeGlow = new SliderSetting(this, "Сила свечения", 0.35F, 0.1F, 0.75F, 0.05F).setVisible(() -> type.is("Призраки") && (typeGhost.is("1") || typeGhost.is("2") || typeGhost.is("3") || typeGhost.is("4")));
    public SliderSetting sizeGlowOFF = new SliderSetting(this, "Размер свечения", 0.7F, 0.1F, 2F, 0.05F).setVisible(() -> type.is("Призраки") && (typeGhost.is("1") || typeGhost.is("2") || typeGhost.is("3") || typeGhost.is("4")));
    public SliderSetting ghostRadius = new SliderSetting(this, "Радиус", 0.6F, 0.1F, 3.0F, 0.05F).setVisible(() -> (type.is("Призраки") && (typeGhost.is("2") || typeGhost.is("4"))) || type.is("Молнии"));

    public SliderSetting speed_2 = new SliderSetting(this, "Скорость картинки", 1000, 500, 3000, 100).setVisible(() -> type.is("Картинка") && (typeImages.is("1") || typeImages.is("2")));

    public ButtonSetting loadCustomImage = new ButtonSetting(this, "Загрузить PNG", this::openFileChooser).setVisible(() -> type.is("Картинка") && typeImages.is("3"));
    public ButtonSetting deleteCustomImage = new ButtonSetting(this, "Удалить картинку", this::deleteCustomImage).setVisible(() -> type.is("Картинка") && typeImages.is("3"));

    private final TargetOrbsRenderer orbsRenderer = new TargetOrbsRenderer();
    private final TargetLightningRenderer lightningRenderer = new TargetLightningRenderer();

    private String customImagePath = null;
    private Identifier customImageIdentifier = null;
    private boolean customImageLoaded = false;

    private float ring2Angle = 0f;
    private long ring2LastUpdateMs = 0;
    private static final int RING2_GLOW_MAX = 8192;
    private final float[] ring2GlowX = new float[RING2_GLOW_MAX];
    private final float[] ring2GlowY = new float[RING2_GLOW_MAX];
    private final float[] ring2GlowZ = new float[RING2_GLOW_MAX];
    private final long[] ring2GlowTime = new long[RING2_GLOW_MAX];
    private final int[] ring2GlowHue = new int[RING2_GLOW_MAX];
    private int ring2GlowHead = 0;
    private int ring2GlowCount = 0;

    private static final int BUBLIK_TRAIL_MAX = 8192;
    private final float[] bublikTrailX = new float[BUBLIK_TRAIL_MAX];
    private final float[] bublikTrailY = new float[BUBLIK_TRAIL_MAX];
    private final float[] bublikTrailZ = new float[BUBLIK_TRAIL_MAX];
    private final long[] bublikTrailTime = new long[BUBLIK_TRAIL_MAX];
    private final int[] bublikTrailHue = new int[BUBLIK_TRAIL_MAX];
    private int bublikTrailHead = 0;
    private int bublikTrailCount = 0;

    private float chainSpawnAnimation = 0f;
    private Vec3d chainLastRenderPosition = null;
    private LivingEntity chainLastTarget = null;

    private float jelloMoving = 0f;
    private float damageFlashIntensity = 0f;
    private long lastDamageTime = 0L;
    private static final long DAMAGE_FLASH_DURATION = 300L;

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 4F, 0F, 2F);

    private boolean customImageLoadAttempted = false;

    public TargetEsp() {
        loadSavedCustomImage();
    }

    private final BufferAllocator boxAllocator = new BufferAllocator(1 << 18);

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxAllocator.clear();
        if (!customImageLoaded && Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadSavedCustomImage();
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (!customImageLoaded && Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadSavedCustomImage();
        }
    }

    private LivingEntity previewTarget;

    public LivingEntity target = null;
    public Animation alpha = new Animation();
    public Animation alpha_2 = new Animation();

    private float animationNurik = 0.0F;
    private long currentTimeSpirits = 0;

    public int getEspColor(int index) {
        if (colorMode.is("Theme") || colorMode.is("Тема")) {
            return ColorUtil.fade(index);
        } else {
            int c = customColor.getValue();
            return ColorUtil.fade(10, index, c, ColorUtil.multBright(c, 0.75F));
        }
    }

    public int getEspColorSingle() {
        if (colorMode.is("Theme") || colorMode.is("Тема")) {
            return ColorUtil.getClientColor1(1);
        } else {
            return customColor.getValue();
        }
    }

    public int getHitColor(float alphaPC, int defaultColor) {
        if (hitColorMode.is("Кастом")) {
            int custom = customHitColor.getValue();
            int r = (custom >> 16) & 0xFF;
            int g = (custom >> 8) & 0xFF;
            int b = custom & 0xFF;
            return ColorUtil.getColor(r, g, b, MathHelper.clamp((int) (255.0F * alphaPC), 0, 255));
        }
        return defaultColor;
    }

    @Override
    public PreviewSettings previewSettings() {
        return previewSettings;
    }

    @Override
    public boolean previewNeedsDummy() {
        return true;
    }

    @Override
    public void previewStart(PreviewContext ctx) {
        previewTarget = ctx.dummy();
    }

    @Override
    public void previewTick(PreviewContext ctx) {
        previewTarget = ctx.dummy();
    }

    @Override
    public void previewSpawn(PreviewContext ctx) {
        if (ctx.dummy() != null) {
            ctx.dummy().hurtTime = 10;
            lastDamageTime = System.currentTimeMillis();
        }
    }

    @Override
    public void previewStop() {
        previewTarget = null;
        target = null;
        orbsRenderer.reset();
        lightningRenderer.reset();

        ring2Angle = 0f;
        ring2GlowCount = 0;
        ring2GlowHead = 0;
        ring2LastUpdateMs = 0;

        bublikTrailCount = 0;
        bublikTrailHead = 0;

        chainSpawnAnimation = 0f;
        chainLastRenderPosition = null;
        chainLastTarget = null;

        jelloMoving = 0f;
        damageFlashIntensity = 0f;
        lastDamageTime = 0L;
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        orbsRenderer.reset();
        lightningRenderer.reset();
    }

    public void loadSavedCustomImage() {
        if (Files.exists(SAVED_CUSTOM_IMAGE)) {
            loadCustomImageFromFile(SAVED_CUSTOM_IMAGE.toFile(), false);
        } else {
            customImageLoaded = false;
            customImageIdentifier = null;
        }
    }

    public void loadCustomImageFromFile(File file, boolean copyToDefault) {
        if (file == null || !file.exists()) {
            customImageLoaded = false;
            customImageIdentifier = null;
            return;
        }

        new Thread(() -> {
            try {
                File targetFile = file;
                if (copyToDefault) {
                    if (SAVED_CUSTOM_IMAGE.getParent() != null) {
                        Files.createDirectories(SAVED_CUSTOM_IMAGE.getParent());
                    }
                    Files.copy(file.toPath(), SAVED_CUSTOM_IMAGE, StandardCopyOption.REPLACE_EXISTING);
                    targetFile = SAVED_CUSTOM_IMAGE.toFile();
                }

                final File finalFile = targetFile;
                mc.execute(() -> {
                    try {
                        if (customImageIdentifier != null && customImageLoaded) {
                            try {
                                mc.getTextureManager().destroyTexture(customImageIdentifier);
                            } catch (Exception ignored) {}
                        }

                        customImageIdentifier = Identifier.of("client", "custom/target_esp_" + System.currentTimeMillis());

                        try (InputStream stream = new FileInputStream(finalFile)) {
                            NativeImage image = NativeImage.read(stream);
                            NativeImageBackedTexture texture = new NativeImageBackedTexture(
                                    () -> "custom_target_esp",
                                    image
                            );

                            mc.getTextureManager().registerTexture(customImageIdentifier, texture);
                            customImagePath = finalFile.getAbsolutePath();
                            customImageLoaded = true;

                            if (copyToDefault && mc.player != null) {
                                mc.player.sendMessage(net.minecraft.text.Text.literal("§aКастомное изображение загружено: " + finalFile.getName()), false);
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        customImageLoaded = false;
                        customImageIdentifier = null;
                        if (copyToDefault && mc.player != null) {
                            mc.player.sendMessage(net.minecraft.text.Text.literal("§cОшибка при загрузке текстуры: " + e.getMessage()), false);
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                customImageLoaded = false;
                customImageIdentifier = null;
                if (copyToDefault) {
                    mc.execute(() -> {
                        if (mc.player != null) {
                            mc.player.sendMessage(net.minecraft.text.Text.literal("§cОшибка при сохранении изображения: " + e.getMessage()), false);
                        }
                    });
                }
            }
        }).start();
    }

    private void deleteCustomImage() {
        try {
            Files.deleteIfExists(SAVED_CUSTOM_IMAGE);
            if (customImageIdentifier != null && customImageLoaded) {
                try {
                    mc.getTextureManager().destroyTexture(customImageIdentifier);
                } catch (Exception ignored) {}
            }
            customImageLoaded = false;
            customImageIdentifier = null;
            customImagePath = null;
            if (mc.player != null) {
                mc.player.sendMessage(net.minecraft.text.Text.literal("§cКастомное изображение удалено"), false);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void openFileChooser() {
        new Thread(() -> {
            try {
                FileDialog fileDialog = new FileDialog((Frame) null, "Выберите PNG изображение", FileDialog.LOAD);
                fileDialog.setFile("*.png");
                fileDialog.setFilenameFilter((dir, name) -> name.toLowerCase().endsWith(".png"));
                fileDialog.setVisible(true);

                String directory = fileDialog.getDirectory();
                String filename = fileDialog.getFile();

                if (directory != null && filename != null) {
                    File selectedFile = new File(directory, filename);

                    if (selectedFile.exists() && selectedFile.getName().toLowerCase().endsWith(".png")) {
                        loadCustomImageFromFile(selectedFile, true);
                    } else {
                        mc.execute(() -> {
                            if (mc.player != null) {
                                mc.player.sendMessage(net.minecraft.text.Text.literal("§cОшибка: выберите PNG файл"), false);
                            }
                        });
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                mc.execute(() -> {
                    if (mc.player != null) {
                        mc.player.sendMessage(net.minecraft.text.Text.literal("§cОшибка при открытии проводника: " + e.getMessage()), false);
                    }
                });
            }
        }).start();
    }

    @EventHandler
    public void onRender(EventRender3D e) {
        if (type.is("Картинка") && typeImages.is("3") && !customImageLoaded && !customImageLoadAttempted) {
            customImageLoadAttempted = true;
            if (Files.exists(SAVED_CUSTOM_IMAGE)) {
                loadSavedCustomImage();
            }
        }

        alpha.update();

        LivingEntity currentTarget = previewTarget != null ? previewTarget : AttackAura.target;

        if (currentTarget != null) {
            target = currentTarget;
        }

        if (mc.world == null || mc.player == null) return;

        alpha.run(currentTarget != null ? 1 : 0, 0.15F, Easings.SINE_OUT);
        float alphaPC = (float) (alpha.get() * opacity.getValue());

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(boxAllocator);
        float spd = Math.max(0.1F, speed.getValue());
        long speed_f = (long) Math.max(50, 900.0F / spd);

        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("2")) {
            long currentTime = System.currentTimeMillis();
            if (currentTimeSpirits == 0) {
                currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - currentTimeSpirits;
            if (timeDiff > 0) {
                animationNurik += (float) (5L * timeDiff) / speed_f;
            }
            currentTimeSpirits = currentTime;

            MatrixStack matrices = e.getMatrixStack();

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            double x = lerpedPos.x - cameraPos.x;
            double y = lerpedPos.y - cameraPos.y;
            double z = lerpedPos.z - cameraPos.z;

            alpha_2.update();
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);

            float atts = colorOnHit.getValue() ? alpha_2.get() : 0.0f;

            int fadeColor = getEspColor(1);
            int redColor = getHitColor(alphaPC, ColorUtil.getColor(200, 70, 70, (int) (255.0F * alphaPC)));
            int baseColor = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(fadeColor, alphaPC), redColor, atts) : ColorUtil.multAlpha(fadeColor, alphaPC);

            int n2 = 3;
            int n3 = Math.max(3, (int) (12 * length.getValue()));
            int n4 = 3 * n2;

            matrices.push();

            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < n4; i += n2) {
                for (int j = 0; j < n3; j++) {
                    float f2 = animationNurik + (float) j * 0.1F;
                    float f3 = ghostRadius.getValue();
                    float f4 = 0.4F;
                    int n5 = (int) Math.pow((double) i, 2.0F);

                    matrices.push();

                    double particleX = x + (double) (f3 * Math.sin(f2 + (float) n5));
                    double particleY = y + (double) f4 + (double) (0.3F * Math.sin(animationNurik + (float) j * 0.2F))
                            + (double) (0.2F * (float) i);
                    double particleZ = z + (double) (f3 * Math.cos(f2 - (float) n5));

                    matrices.translate(particleX, particleY, particleZ);

                    float scale = (0.006F + (float) j / 2000.0F) * alphaPC * size.getValue();
                    matrices.scale(scale, scale, scale);

                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));

                    Matrix4f matrix = matrices.peek().getPositionMatrix();
                    VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));

                    int n7 = -20;
                    int n8 = 35;

                    consumer.vertex(matrix, (float) n7, (float) (n7 + n8), 0.0f)
                            .color(baseColor)
                            .texture(0.0F, 1.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) (n7 + n8), (float) (n7 + n8), 0.0f)
                            .color(baseColor)
                            .texture(1.0F, 1.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) (n7 + n8), (float) n7, 0.0f)
                            .color(baseColor)
                            .texture(1.0F, 0.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) n7, (float) n7, 0.0f)
                            .color(baseColor)
                            .texture(0.0F, 0.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    if (saturation.getValue()) {
                        n7 = (int) (-20 - 20 * sizeGlowOFF.getValue() * size.getValue());
                        n8 = (int) (35 + 40 * sizeGlowOFF.getValue() * size.getValue());

                        consumer.vertex(matrix, (float) n7, (float) (n7 + n8), 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(0.0F, 1.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) (n7 + n8), (float) (n7 + n8), 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(1.0F, 1.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) (n7 + n8), (float) n7, 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(1.0F, 0.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) n7, (float) n7, 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(0.0F, 0.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);
                    }

                    matrices.pop();
                }
            }

            matrices.pop();
        }
        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("4")) {
            long currentTime = System.currentTimeMillis();
            if (currentTimeSpirits == 0) {
                currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - currentTimeSpirits;
            if (timeDiff > 0) {
                animationNurik += (float) (5L * timeDiff) / speed_f;
            }
            currentTimeSpirits = currentTime;

            MatrixStack matrices = e.getMatrixStack();

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            double x = lerpedPos.x - cameraPos.x;
            double y = lerpedPos.y - cameraPos.y;
            double z = lerpedPos.z - cameraPos.z;

            alpha_2.update();
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);

            float atts = colorOnHit.getValue() ? alpha_2.get() : 0.0f;

            int fadeColor = getEspColor(1);
            int redColor = getHitColor(alphaPC, ColorUtil.getColor(200, 70, 70, (int) (255.0F * alphaPC)));
            int baseColor = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(fadeColor, alphaPC), redColor, atts) : ColorUtil.multAlpha(fadeColor, alphaPC);

            int n2 = 3;
            int n3 = Math.max(4, (int) (24 * length.getValue()));
            int n4 = 3 * n2;

            matrices.push();

            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < n4; i += n2) {
                for (int j = 0; j < n3; j++) {
                    float f2 = animationNurik + (float) j * 0.05F;
                    float f3 = (target.getWidth() / 0.6F) * ghostRadius.getValue();
                    float f4 = 0.45F;
                    int n5 = (int) Math.pow((double) i, 2.0F);

                    matrices.push();

                    double particleX = x + (double) (f3 * Math.sin(f2 + (float) n5));
                    double particleY = y + (double) f4 + (double) (0.1F * Math.sin(animationNurik + (float) j * 0.1F))
                            + (double) (0.2F * (float) i);
                    double particleZ = z + (double) (f3 * Math.cos(f2 - (float) n5));

                    matrices.translate(particleX, particleY, particleZ);

                    float scale = (0.009F + (float) j / 2000.0F) * alphaPC * size.getValue();
                    matrices.scale(scale, scale, scale);

                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));

                    Matrix4f matrix = matrices.peek().getPositionMatrix();
                    VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));

                    int n7 = -12;
                    int n8 = 16;

                    consumer.vertex(matrix, (float) n7, (float) (n7 + n8), 0.0f)
                            .color(baseColor)
                            .texture(0.0F, 1.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) (n7 + n8), (float) (n7 + n8), 0.0f)
                            .color(baseColor)
                            .texture(1.0F, 1.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) (n7 + n8), (float) n7, 0.0f)
                            .color(baseColor)
                            .texture(1.0F, 0.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    consumer.vertex(matrix, (float) n7, (float) n7, 0.0f)
                            .color(baseColor)
                            .texture(0.0F, 0.0F)
                            .overlay(OverlayTexture.DEFAULT_UV)
                            .light(0xF000F0)
                            .normal(0, 0, 1);

                    if (saturation.getValue()) {
                        n7 = (int) (-12 - 20 * sizeGlowOFF.getValue() * size.getValue());
                        n8 = (int) (16 + 40 * sizeGlowOFF.getValue() * size.getValue());

                        consumer.vertex(matrix, (float) n7, (float) (n7 + n8), 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(0.0F, 1.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) (n7 + n8), (float) (n7 + n8), 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(1.0F, 1.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) (n7 + n8), (float) n7, 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(1.0F, 0.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);

                        consumer.vertex(matrix, (float) n7, (float) n7, 0.0f)
                                .color(ColorUtil.replAlpha(baseColor, alphaPC * sizeGlow.getValue()))
                                .texture(0.0F, 0.0F)
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(0xF000F0)
                                .normal(0, 0, 1);
                    }

                    matrices.pop();
                }
            }

            matrices.pop();
        }
        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("1")) {

            long currentTime = System.currentTimeMillis();
            if (currentTimeSpirits == 0) {
                currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - currentTimeSpirits;
            if (timeDiff > 0) {
                animationNurik += (float) (5L * timeDiff) / speed_f;
            }
            currentTimeSpirits = currentTime;

            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));
            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int) (255.0F * alphaPC)));
            float hurtVal = colorOnHit.getValue() ? hurtPC : 0.0f;
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(0), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(0), alphaPC);
            int color2 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(90), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(90), alphaPC);
            int color3 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(180), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(180), alphaPC);
            int color4 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(360), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(360), alphaPC);

            MatrixStack matrices = e.getMatrixStack();

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            long time = System.currentTimeMillis();
            double ghostSpeed = (double) time / speed_f;
            float radius = (target.getWidth() + 0.25F - 0.25F * alphaPC) * size.getValue();
            int ghostCount = 3;
            int cound = Math.max(2, (int) (10 * length.getValue()));

            for (int i = 0; i < ghostCount; i++) {
                for (int s = 0; s < cound; s++) {
                    matrices.push();

                    float f2 = animationNurik + (float) s * 0.1F;

                    double angle = ghostSpeed + (i * (Math.PI * 2 / ghostCount));

                    double offX = Math.cos(angle + f2) * radius;
                    double offZ = Math.sin(angle + f2) * radius;

                    double offY = Math.sin(ghostSpeed + i) * 0.6 + 0.15 * Math.sin(ghostSpeed + (float) s * 0.11F);

                    matrices.translate(
                            lerpedPos.x - cameraPos.x + offX,
                            lerpedPos.y - cameraPos.y + (target.getHeight() / 2.0F) + offY,
                            lerpedPos.z - cameraPos.z + offZ
                    );

                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));

                    float scale = ((0.12F + (float) s / 40.0F) * 1.25F) * alphaPC * size.getValue();
                    matrices.scale(scale, scale, scale);

                    Matrix4f matrix = matrices.peek().getPositionMatrix();
                    VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));

                    drawGradientQuad(consumer, matrix, color, color2, color3, color4, (int) (255 * alphaPC));

                    if (saturation.getValue()) {
                        scale = ((0.12F + (float) s / 40.0F) * (100 * sizeGlowOFF.getValue()) / 10) * alphaPC * size.getValue();
                        matrices.scale(scale, scale, scale);
                        VertexConsumer consumer2 = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png")));

                        drawGradientQuad(consumer2, matrix, color, color2, color3, color4, (int) ((255 * sizeGlow.getValue()) * alphaPC));
                    }

                    matrices.pop();
                }
            }
        }
        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("3")) {

            long currentTime = System.currentTimeMillis();
            if (currentTimeSpirits == 0) {
                currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - currentTimeSpirits;
            if (timeDiff > 0) {
                animationNurik += (float) (5L * timeDiff) / speed_f;
            }
            currentTimeSpirits = currentTime;

            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));
            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int) (255.0F * alphaPC)));
            float hurtVal = colorOnHit.getValue() ? hurtPC : 0.0f;
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(0), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(0), alphaPC);
            int color2 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(90), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(90), alphaPC);
            int color3 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(180), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(180), alphaPC);
            int color4 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(360), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(360), alphaPC);

            MatrixStack matrices = e.getMatrixStack();

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            long time = System.currentTimeMillis();
            double ghostSpeed = (double) time / speed_f;
            float radius = (target.getWidth() + 0.25F - 0.25F * alphaPC) * size.getValue();
            int ghostCount = 3;
            int cound = Math.max(2, (int) (9 * length.getValue()));

            for (int i = 0; i < ghostCount; i++) {
                for (int s = 0; s < cound; s++) {
                    matrices.push();

                    float f2 = animationNurik + (float) s * 0.1F;

                    double angle = ghostSpeed + (i * (Math.PI * 2 / ghostCount));

                    double offX = Math.cos(angle + f2) * radius;
                    double offZ = Math.sin(angle + f2) * radius;

                    double offY = Math.sin(ghostSpeed) * 0.7 + 0.2 * Math.sin(ghostSpeed + (float) s * 0.11F);

                    matrices.translate(
                            lerpedPos.x - cameraPos.x + offX,
                            lerpedPos.y - cameraPos.y + (target.getHeight() / 2.0F) + offY,
                            lerpedPos.z - cameraPos.z + offZ
                    );

                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));

                    float scale = (0.12F + (float) s / 50.0F) * 1.5F * size.getValue();
                    matrices.scale(scale, scale, scale);

                    Matrix4f matrix = matrices.peek().getPositionMatrix();
                    VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));

                    drawGradientQuad(consumer, matrix, color, color2, color3, color4, (int) (255 * alphaPC));

                    if (saturation.getValue()) {
                        scale = (0.12F + (float) s / 50.0F) * (100 * sizeGlowOFF.getValue()) / 10 * size.getValue();
                        matrices.scale(scale, scale, scale);
                        VertexConsumer consumer2 = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png")));

                        drawGradientQuad(consumer2, matrix, color, color2, color3, color4, (int) ((255 * sizeGlow.getValue()) * alphaPC));
                    }

                    matrices.pop();
                }
            }
        }

        if (alphaPC > 0.001f && target != null && type.is("Картинка") && (typeImages.is("1") || typeImages.is("2"))) {

            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));

            alpha_2.update();
            alpha_2.run(hurtPC, 0.15F, Easings.SINE_OUT);

            int redColor = getHitColor(alphaPC, ColorUtil.getColor(185, 80, 80, (int) (255.0F * alphaPC)));
            float hurtVal = colorOnHit.getValue() ? alpha_2.get() : 0.0f;
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(0), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(0), alphaPC);
            int color2 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(90), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(90), alphaPC);
            int color3 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(180), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(180), alphaPC);
            int color4 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(360), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(360), alphaPC);

            MatrixStack matrices = e.getMatrixStack();

            VertexConsumer consumer = immediate
                    .getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/marker.png")));

            if (typeImages.is("2")) {
                consumer = immediate
                        .getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/rhombus.png")));
            }

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            double x = lerpedPos.x;
            double y = lerpedPos.y;
            double z = lerpedPos.z;

            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            matrices.push();
            matrices.translate(x - cameraPos.x, y - cameraPos.y + target.getHeight() / 1.75F, z - cameraPos.z);

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));

            long currentTimeMillis = System.currentTimeMillis();
            float rotate = (float) MathUtil.clamps(0, 360 * 2, ((Math.sin(currentTimeMillis / speed_2.getValue().doubleValue()) + 1F) / 2F) * 360 * 2);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotate));

            float sz = (1.0F - 1.0F * 0.4F * alpha_2.get()) + 0.8F - 0.8F * alphaPC;
            matrices.scale(sz, sz, 1);

            Matrix4f bloomMatrix = matrices.peek().getPositionMatrix();

            drawGradientQuad(consumer, bloomMatrix, color, color2, color3, color4, (int) (255 * alphaPC));

            if (saturation.getValue()) {
                drawGradientQuad(consumer, bloomMatrix, color, color2, color3, color4, (int) (255 * alphaPC));
            }

            matrices.pop();
        }

        if (alphaPC > 0.001f && target != null && type.is("Картинка") && typeImages.is("3") && customImageLoaded && customImageIdentifier != null) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));

            alpha_2.update();
            alpha_2.run(hurtPC, 0.15F, Easings.SINE_OUT);

            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            double x = lerpedPos.x;
            double y = lerpedPos.y;
            double z = lerpedPos.z;

            matrices.push();

            float heightOffset = 0.5F * length.getValue();
            matrices.translate(
                    x - cameraPos.x,
                    y - cameraPos.y + target.getHeight() * heightOffset,
                    z - cameraPos.z
            );

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));

            long currentTimeMillis = System.currentTimeMillis();
            float rotate = (float) MathUtil.clamps(0, 360 * 2, ((Math.sin(currentTimeMillis * spd / 1000.0) + 1F) / 2F) * 360 * 2);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotate));

            float sz = ((size.getValue() - size.getValue() * 0.3F * alpha_2.get()) + 0.5F - 0.5F * alphaPC) * size.getValue();
            matrices.scale(sz, sz, 1);

            Matrix4f matrix = matrices.peek().getPositionMatrix();

            try {
                VertexConsumer consumer = immediate.getBuffer(CUSTOM_IMAGE_LAYER.apply(customImageIdentifier));

                int tint = (colorMode.is("Theme") || colorMode.is("Тема")) ? 0xFFFFFF : (getEspColorSingle() & 0xFFFFFF);
                if (colorOnHit.getValue() && alpha_2.get() > 0.01f) {
                    int hitC = hitColorMode.is("Кастом") ? (customHitColor.getValue() & 0xFFFFFF) : 0xFF3333;
                    tint = ColorUtil.overCol(tint, hitC, alpha_2.get());
                }
                int vertexColor = ColorUtil.getColor((tint >> 16) & 0xFF, (tint >> 8) & 0xFF, tint & 0xFF, (int) (255 * alphaPC));

                consumer.vertex(matrix, -0.5f, -0.5f, 0.0f)
                        .color(vertexColor)
                        .texture(0, 1)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(0xF000F0)
                        .normal(0, 0, 1);

                consumer.vertex(matrix, 0.5f, -0.5f, 0.0f)
                        .color(vertexColor)
                        .texture(1, 1)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(0xF000F0)
                        .normal(0, 0, 1);

                consumer.vertex(matrix, 0.5f, 0.5f, 0.0f)
                        .color(vertexColor)
                        .texture(1, 0)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(0xF000F0)
                        .normal(0, 0, 1);

                consumer.vertex(matrix, -0.5f, 0.5f, 0.0f)
                        .color(vertexColor)
                        .texture(0, 0)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(0xF000F0)
                        .normal(0, 0, 1);
            } catch (Exception ex) {
                ex.printStackTrace();
            }

            matrices.pop();
        }

        if (alphaPC > 0.001f && target != null && type.is("Кольцо") && typeRing.is("3")) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));

            alpha_2.update();
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);

            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int) (255.0F * alphaPC)));
            float hurtVal = colorOnHit.getValue() ? alpha_2.get() : 0.0f;
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(0), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(0), alphaPC);
            int color2 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(90), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(90), alphaPC);
            int color3 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(180), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(180), alphaPC);
            int color4 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(360), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(360), alphaPC);

            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            double duration = 1400.0 / spd;
            double elapsed = System.currentTimeMillis() % duration;
            boolean down = elapsed > duration / 2.0;
            double raw = elapsed / (duration / 2.0);
            raw = down ? raw - 1.0 : 1.0 - raw;
            double progress = raw < 0.5
                    ? 2.0 * raw * raw
                    : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;

            float height = target.getHeight();
            float yBase = 0.12F + (float) progress * (height - 0.24F);
            float direction = down ? -1F : 1F;
            double spin = System.currentTimeMillis() / (duration * 0.55);
            float radius = (target.getWidth() - 0.15F) * size.getValue();
            int count = (int) (80 * alphaPC);

            long nowMs = System.currentTimeMillis();
            final int SPAWN_TRAIL = 60;
            for (int s = 0; s < SPAWN_TRAIL; s++) {
                float pc = s / (float) SPAWN_TRAIL;
                double angle = pc * MathHelper.TAU + spin;
                double xOffset = Math.cos(angle) * radius;
                double zOffset = Math.sin(angle) * radius;

                int slot = bublikTrailHead & (BUBLIK_TRAIL_MAX - 1);
                bublikTrailX[slot] = (float) (lerpedPos.x + xOffset);
                bublikTrailY[slot] = (float) (lerpedPos.y + yBase);
                bublikTrailZ[slot] = (float) (lerpedPos.z + zOffset);
                bublikTrailTime[slot] = nowMs;
                bublikTrailHue[slot] = (int) (pc * 360);
                bublikTrailHead++;
                if (bublikTrailCount < BUBLIK_TRAIL_MAX) bublikTrailCount++;
            }

            long trailLifeMs = 280L;
            int total = Math.min(bublikTrailCount, BUBLIK_TRAIL_MAX);
            for (int i = 0; i < total; i++) {
                int slot = (bublikTrailHead - 1 - i) & (BUBLIK_TRAIL_MAX - 1);
                long age = nowMs - bublikTrailTime[slot];
                if (age >= trailLifeMs) continue;

                float life = 1f - (float) age / trailLifeMs;
                float trailAlpha = alphaPC * life * life * 0.7f;
                if (trailAlpha <= 0.01f) continue;

                double wx = bublikTrailX[slot] - cameraPos.x;
                double wy = bublikTrailY[slot] - cameraPos.y;
                double wz = bublikTrailZ[slot] - cameraPos.z;

                int hue = bublikTrailHue[slot];
                int trailColor = getEspColor(hue);
                int blended = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(trailColor, trailAlpha), ColorUtil.multAlpha(redColor, trailAlpha), alpha_2.get()) : ColorUtil.multAlpha(trailColor, trailAlpha);

                matrices.push();
                matrices.translate(wx, wy, wz);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
                float trailSize = 0.12f * life * size.getValue();
                matrices.scale(trailSize, trailSize, trailSize);

                drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"))),
                        matrices.peek().getPositionMatrix(), blended, blended, blended, blended,
                        MathHelper.clamp((int) (255 * trailAlpha), 0, 255));
                matrices.pop();
            }

            for (int layer = 2; layer >= 0; layer--) {
                float layerAlpha = alphaPC * (1F - layer * 0.28F);
                float yLayer = yBase + direction * layer * 0.075F;
                float radiusLayer = radius + layer * 0.025F;

                for (int i = 0; i < count; i++) {
                    float pc = i / (float) count;
                    double angle = pc * MathHelper.TAU + spin + layer * 0.18;
                    double x = Math.cos(angle) * radiusLayer;
                    double z = Math.sin(angle) * radiusLayer;
                    float sz = (0.2F + layer * 0.018F) * size.getValue();
                    int localAlpha = (int) ((layer == 0 ? 255 : 105) * layerAlpha);

                    if (layer != 0) continue;

                    matrices.push();
                    matrices.translate(
                            lerpedPos.x - cameraPos.x + x,
                            lerpedPos.y - cameraPos.y + yLayer,
                            lerpedPos.z - cameraPos.z + z
                    );
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.toDegrees(-angle) + (float) (spin * 80.0)));
                    matrices.scale(sz * 1.25F, sz * 1.25F, sz);
                    drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png"))),
                            matrices.peek().getPositionMatrix(), color, color2, color3, color4, localAlpha);

                    if (saturation.getValue()) {
                        drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"))),
                                matrices.peek().getPositionMatrix(), color, color2, color3, color4, localAlpha / 2);
                    }

                    matrices.pop();
                }
            }
        }

        if (alphaPC > 0.001f && target != null && type.is("Кольцо") && typeRing.is("1")) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));
            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC)));
            float hurtVal = colorOnHit.getValue() ? hurtPC : 0.0f;

            double duration = 1800.0 / spd;
            double elapsed  = System.currentTimeMillis() % duration;
            boolean side    = elapsed > duration / 2.0;
            double raw      = elapsed / (duration / 2.0);
            raw = side ? (raw - 1.0) : 1.0 - raw;
            double progress = raw < 0.5
                    ? 2.0 * raw * raw
                    : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;

            float height2 = target.getHeight();
            double eased  = (height2 / 1.7) * (progress > 0.5 ? 1.0 - progress : progress) * (side ? -1 : 1) / 0.7;

            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            matrices.push();
            matrices.translate(lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z);
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            float radius = ((target.getWidth() - 0.1F) + 0.35F - 0.35F * alphaPC) * size.getValue();
            float yBase  = (float)(height2 * progress);
            float yTop   = (float)(height2 * progress + eased);

            VertexConsumer fillBuf = immediate.getBuffer(RING_FILL_LAYER);
            for (int seg = 0; seg < 360; seg++) {
                float a0 = (float) Math.toRadians(seg);
                float a1 = (float) Math.toRadians(seg + 1);
                int c0 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(seg), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(seg), alphaPC);
                int c1 = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(seg + 1), alphaPC), redColor, hurtVal) : ColorUtil.multAlpha(getEspColor(seg + 1), alphaPC);
                float x0 = (float)(Math.cos(a0) * radius), z0 = (float)(Math.sin(a0) * radius);
                float x1 = (float)(Math.cos(a1) * radius), z1 = (float)(Math.sin(a1) * radius);
                fillBuf.vertex(matrix, x0, yBase, z0).color(ColorUtil.replAlpha(c0, (int)(120 * alphaPC)));
                fillBuf.vertex(matrix, x1, yBase, z1).color(ColorUtil.replAlpha(c1, (int)(120 * alphaPC)));
                fillBuf.vertex(matrix, x1, yTop,  z1).color(ColorUtil.replAlpha(c1, 0));
                fillBuf.vertex(matrix, x0, yTop,  z0).color(ColorUtil.replAlpha(c0, 0));
            }

            VertexConsumer lineBuf = immediate.getBuffer(RING_LINE_LAYER);
            for (int seg = 0; seg < 360; seg++) {
                float a0 = (float) Math.toRadians(seg);
                float a1 = (float) Math.toRadians(seg + 1);
                int c = ColorUtil.multAlpha(colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multBright(getEspColor(1), 0.7F), redColor, hurtVal) : ColorUtil.multBright(getEspColor(1), 0.7F), alphaPC);
                lineBuf.vertex(matrix, (float)(Math.cos(a0) * radius), yBase, (float)(Math.sin(a0) * radius)).color(ColorUtil.replAlpha(c, (int)(150 * alphaPC)));
                lineBuf.vertex(matrix, (float)(Math.cos(a1) * radius), yBase, (float)(Math.sin(a1) * radius)).color(ColorUtil.replAlpha(c, (int)(150 * alphaPC)));
            }

            matrices.pop();
        }

        if (type.is("Кольцо") && typeRing.is("2")) {
            renderRing2(e, currentTarget, alphaPC, immediate);
        }

        if (alphaPC > 0.001f && target != null && type.is("Кубики")) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));

            alpha_2.update();
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);

            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int)(255.0f * alphaPC)));
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(1), alphaPC), redColor, alpha_2.get()) : ColorUtil.multAlpha(getEspColor(1), alphaPC);

            MatrixStack matrices = e.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d targetPos = target.getLerpedPos(e.getTickDelta());

            float time = (float) ((Math.cos(System.currentTimeMillis() * spd / 2000D))) * 360 + (alpha_2.get() * 20);
            int cound = 12;
            float width = target.getWidth() * 1.5f * size.getValue();
            float sizeFI = (1f - 0.3F * alpha_2.get()) * alphaPC;

            Camera camera = mc.gameRenderer.getCamera();

            if (saturation.getValue()) {
                for (int i = 0; i < 360; i += cound) {
                    float val = 1.2f - 0.5f;
                    float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                    float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                    double x = targetPos.x + sin;
                    double z = targetPos.z + cos;
                    double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                    matrices.push();
                    matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                    matrices.multiply(camera.getRotation());
                    float gs = 0.6f * sizeFI * size.getValue();
                    matrices.scale(gs, gs, gs);
                    drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_1.png"))),
                            matrices.peek().getPositionMatrix(),
                            ColorUtil.multAlpha(color, 0.3f), ColorUtil.multAlpha(color, 0.3f),
                            ColorUtil.multAlpha(color, 0.3f), ColorUtil.multAlpha(color, 0.3f),
                            (int)(alphaPC * 0.35f * 255));
                    matrices.pop();
                }
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d cubePos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetPos.x - cubePos.x),
                        (float)(targetPos.y - cubePos.y),
                        (float)(targetPos.z - cubePos.z)
                ).normalize();

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), directionToTarget));
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float sz = 0.06f * sizeFI * size.getValue();
                drawCubeFillTESP(immediate.getBuffer(RING_FILL_LAYER), matrix, sz,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 0.2f * 255)));
                matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d cubePos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetPos.x - cubePos.x),
                        (float)(targetPos.y - cubePos.y),
                        (float)(targetPos.z - cubePos.z)
                ).normalize();

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), directionToTarget));
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float sz = 0.06f * sizeFI * size.getValue();
                drawCubeOutlineTESP(immediate.getBuffer(RING_LINE_LAYER), matrix, sz,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 255)));
                matrices.pop();
            }
        }

        if (alphaPC > 0.001f && target != null && (type.is("Кристаллы") || type.is("Кристалики"))) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));

            alpha_2.update();
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);

            int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int)(255.0f * alphaPC)));
            int color = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(getEspColor(1), alphaPC), redColor, alpha_2.get()) : ColorUtil.multAlpha(getEspColor(1), alphaPC);

            MatrixStack matrices = e.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d targetPos = target.getLerpedPos(e.getTickDelta());
            Vec3d targetCenter = new Vec3d(targetPos.x, targetPos.y + target.getHeight() * 0.5, targetPos.z);

            float time = (float) ((System.currentTimeMillis() % 3600000L) * spd / 12.0) + (alpha_2.get() * 20);
            int cound = 12;
            float width = target.getWidth() * 1.5f * size.getValue();
            float sizeFI = (1f - 0.3F * alpha_2.get()) * alphaPC;

            Camera camera = mc.gameRenderer.getCamera();

            if (saturation.getValue()) {
                for (int i = 0; i < 360; i += cound) {
                    float val = 1.2f - 0.5f;
                    float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                    float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                    double x = targetPos.x + sin;
                    double z = targetPos.z + cos;
                    double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                    matrices.push();
                    matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                    matrices.multiply(camera.getRotation());
                    float gs = 0.9f * sizeFI * size.getValue();
                    matrices.scale(gs, gs, gs);
                    drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_1.png"))),
                            matrices.peek().getPositionMatrix(),
                            ColorUtil.multAlpha(color, 0.15f), ColorUtil.multAlpha(color, 0.15f),
                            ColorUtil.multAlpha(color, 0.15f), ColorUtil.multAlpha(color, 0.15f),
                            (int)(alphaPC * 0.15f * 255));
                    matrices.pop();
                }
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d crystalPos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetCenter.x - crystalPos.x),
                        (float)(targetCenter.y - crystalPos.y),
                        (float)(targetCenter.z - crystalPos.z)
                );
                if (directionToTarget.lengthSquared() > 1e-6f) {
                    directionToTarget.normalize();
                } else {
                    directionToTarget.set(0, 0, 1);
                }

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), directionToTarget));
                float spinAngle = (System.currentTimeMillis() % 36000L) * 0.1f * spd + i * 15f;
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(spinAngle));

                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float sz = 0.10f * sizeFI * size.getValue();
                drawCrystalFillTESP(immediate.getBuffer(RING_FILL_LAYER), matrix, sz,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 0.25f * 255)));
                matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d crystalPos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetCenter.x - crystalPos.x),
                        (float)(targetCenter.y - crystalPos.y),
                        (float)(targetCenter.z - crystalPos.z)
                );
                if (directionToTarget.lengthSquared() > 1e-6f) {
                    directionToTarget.normalize();
                } else {
                    directionToTarget.set(0, 0, 1);
                }

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), directionToTarget));
                float spinAngle = (System.currentTimeMillis() % 36000L) * 0.1f * spd + i * 15f;
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(spinAngle));

                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float sz = 0.10f * sizeFI * size.getValue();
                drawCrystalOutlineTESP(immediate.getBuffer(RING_LINE_LAYER), matrix, sz,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 255)));
                matrices.pop();
            }
        }

        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("5")) {
            int count = 4;
            float orbSz = 0.70F * size.getValue();
            float orbRad = 0.35F * length.getValue();
            int hitCol = hitColorMode.is("Кастом") ? customHitColor.getValue() : ColorUtil.getColor(255, 60, 60, 255);
            orbsRenderer.render(e, target, alphaPC, immediate,
                    count,
                    orbSz,
                    orbRad,
                    spd,
                    saturation.getValue(),
                    colorOnHit.getValue(),
                    hitCol,
                    colorMode.getValue(),
                    customColor.getValue());
        }

        if (alphaPC > 0.001f && target != null && type.is("Призраки") && typeGhost.is("6")) {
            int count = 3;
            float orbSz = 0.85F * size.getValue();
            float orbRad = 0.40F * length.getValue();
            int hitCol = hitColorMode.is("Кастом") ? customHitColor.getValue() : ColorUtil.getColor(255, 60, 60, 255);
            orbsRenderer.renderSouls(e, target, alphaPC, immediate,
                    count,
                    orbSz,
                    orbRad,
                    spd,
                    saturation.getValue(),
                    colorOnHit.getValue(),
                    hitCol,
                    colorMode.getValue(),
                    customColor.getValue());
        }

        if (type.is("Кольцо") && typeRing.is("4")) {
            renderJello(e, currentTarget, alphaPC, immediate);
        }

        if (type.is("Цепи")) {
            renderChains(e, currentTarget, alphaPC, immediate);
        }

        if (type.is("Молнии")) {
            int hitCol = hitColorMode.is("Кастом") ? customHitColor.getValue() : ColorUtil.getColor(255, 60, 60, 255);
            lightningRenderer.render(
                    e,
                    currentTarget,
                    alphaPC,
                    e.getTickDelta(),
                    immediate,
                    length.getValue(),
                    size.getValue(),
                    ghostRadius.getValue(),
                    spd,
                    saturation.getValue(),
                    colorOnHit.getValue(),
                    hitCol,
                    colorMode.getValue(),
                    customColor.getValue()
            );
        }

        immediate.draw();
    }
    private static final RenderPipeline RING_FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ring_esp_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    private static final RenderPipeline RING_LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ring_esp_line"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    private static final RenderLayer RING_FILL_LAYER = RenderLayer.of("ring_esp_fill",
            RenderSetup.builder(RING_FILL_PIPELINE).expectedBufferSize(1 << 16).build());
    private static final RenderLayer RING_LINE_LAYER = RenderLayer.of("ring_esp_line",
            RenderSetup.builder(RING_LINE_PIPELINE).expectedBufferSize(1 << 14).build());

    public static final RenderPipeline ROMB_ESP_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/wtex")
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final Function<Identifier, RenderLayer> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(ROMB_ESP_PIPELINE)
                        .texture("Sampler0", texture)
                        .translucent()
                        .expectedBufferSize(1536)
                        .build();
                return RenderLayer.of("wtex", setup);
            });

    public static final RenderPipeline CUSTOM_IMAGE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/custom_target_esp")
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final Function<Identifier, RenderLayer> CUSTOM_IMAGE_LAYER =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(CUSTOM_IMAGE_PIPELINE)
                        .texture("Sampler0", texture)
                        .translucent()
                        .expectedBufferSize(1536)
                        .build();
                return RenderLayer.of("custom_target_esp", setup);
            });

    private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix, int color, int color2, int color3, int color4, int alpha) {
        buffer.vertex(matrix, -0.5f, -0.5f, 0.0f).color(ColorUtil.replAlpha(color, alpha)).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, 0.5f, -0.5f, 0.0f).color(ColorUtil.replAlpha(color2, alpha)).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, 0.5f, 0.5f, 0.0f).color(ColorUtil.replAlpha(color3, alpha)).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, -0.5f, 0.5f, 0.0f).color(ColorUtil.replAlpha(color4, alpha)).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
    }

    private static void drawCubeFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m, -s, -s, -s).color(color);

        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m,  s,  s, -s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s, -s, -s).color(color);
        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m, -s, -s, -s).color(color);
        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
    }

    private static void drawCubeOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.vertex(m, -s, -s, -s).color(color); buf.vertex(m,  s, -s, -s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s, -s,  s).color(color); buf.vertex(m, -s, -s,  s).color(color);
        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s, -s, -s).color(color);

        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s,  s, -s).color(color); buf.vertex(m,  s,  s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);
        buf.vertex(m, -s,  s,  s).color(color); buf.vertex(m, -s,  s, -s).color(color);

        buf.vertex(m, -s, -s, -s).color(color); buf.vertex(m, -s,  s, -s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s, -s,  s).color(color); buf.vertex(m,  s,  s,  s).color(color);
        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);
    }

    private static void drawCrystalFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
        float w = s * 0.9f;
        float h = s * 0.9f;
        float lf = s * 2.6f;
        float lr = s * 1.3f;

        buf.vertex(m,  w,  0,   0).color(color);
        buf.vertex(m,  0,  h,   0).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);

        buf.vertex(m,  0,  h,   0).color(color);
        buf.vertex(m, -w,  0,   0).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);

        buf.vertex(m, -w,  0,   0).color(color);
        buf.vertex(m,  0, -h,   0).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);

        buf.vertex(m,  0, -h,   0).color(color);
        buf.vertex(m,  w,  0,   0).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);
        buf.vertex(m,  0,  0,  lf).color(color);

        buf.vertex(m,  0,  h,   0).color(color);
        buf.vertex(m,  w,  0,   0).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);

        buf.vertex(m, -w,  0,   0).color(color);
        buf.vertex(m,  0,  h,   0).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);

        buf.vertex(m,  0, -h,   0).color(color);
        buf.vertex(m, -w,  0,   0).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);

        buf.vertex(m,  w,  0,   0).color(color);
        buf.vertex(m,  0, -h,   0).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0,  0, -lr).color(color);
    }

    private static void drawCrystalOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
        float w = s * 0.9f;
        float h = s * 0.9f;
        float lf = s * 2.6f;
        float lr = s * 1.3f;

        buf.vertex(m,  w,  0,  0).color(color); buf.vertex(m,  0,  h,  0).color(color);
        buf.vertex(m,  0,  h,  0).color(color); buf.vertex(m, -w,  0,  0).color(color);
        buf.vertex(m, -w,  0,  0).color(color); buf.vertex(m,  0, -h,  0).color(color);
        buf.vertex(m,  0, -h,  0).color(color); buf.vertex(m,  w,  0,  0).color(color);

        buf.vertex(m,  w,  0,  0).color(color); buf.vertex(m,  0,  0, lf).color(color);
        buf.vertex(m,  0,  h,  0).color(color); buf.vertex(m,  0,  0, lf).color(color);
        buf.vertex(m, -w,  0,  0).color(color); buf.vertex(m,  0,  0, lf).color(color);
        buf.vertex(m,  0, -h,  0).color(color); buf.vertex(m,  0,  0, lf).color(color);

        buf.vertex(m,  w,  0,  0).color(color); buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0,  h,  0).color(color); buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m, -w,  0,  0).color(color); buf.vertex(m,  0,  0, -lr).color(color);
        buf.vertex(m,  0, -h,  0).color(color); buf.vertex(m,  0,  0, -lr).color(color);
    }

    private void renderRing2(EventRender3D e, LivingEntity currentTarget, float alphaPC, VertexConsumerProvider.Immediate immediate) {
        if (alphaPC <= 0.001f || currentTarget == null) {
            ring2Angle = 0f;
            ring2GlowCount = 0;
            ring2GlowHead = 0;
            return;
        }

        float partialTicks = e.getTickDelta();
        Vec3d vec = currentTarget.getLerpedPos(partialTicks);
        float height = currentTarget.getHeight();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();

        float spd = Math.max(0.1F, speed.getValue());
        double duration = 1800.0 / spd;
        double elapsed = System.currentTimeMillis() % duration;
        boolean side = elapsed > duration / 2.0;
        double progress = elapsed / (duration / 2.0);
        progress = side ? (progress - 1.0) : 1.0 - progress;
        progress = progress < 0.5 ? 2.0 * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 2.0) / 2.0;

        double baseX = vec.x;
        double baseY = vec.y;
        double baseZ = vec.z;

        long nowMs = System.currentTimeMillis();
        float dt = ring2LastUpdateMs == 0 ? 0.016f : Math.min((nowMs - ring2LastUpdateMs) / 1000f, 0.1f);
        ring2LastUpdateMs = nowMs;
        ring2Angle += 360.0f * dt * spd;

        float ringH = (float) (height * progress);
        float radius = currentTarget.getWidth() * 0.7f * size.getValue();

        final int SPAWN = 180;
        for (int s = 0; s < SPAWN; s++) {
            float spawnAngle = (360f / SPAWN) * s;
            double rad = Math.toRadians(spawnAngle);
            int slot = ring2GlowHead & (RING2_GLOW_MAX - 1);
            ring2GlowX[slot] = (float) (baseX + Math.cos(rad) * radius);
            ring2GlowY[slot] = (float) (baseY + ringH);
            ring2GlowZ[slot] = (float) (baseZ + Math.sin(rad) * radius);
            ring2GlowTime[slot] = nowMs;
            ring2GlowHue[slot] = (int) (spawnAngle * 8);
            ring2GlowHead++;
            if (ring2GlowCount < RING2_GLOW_MAX) ring2GlowCount++;
        }

        if (ring2GlowCount == 0) return;

        int hurtTicks = currentTarget.hurtTime;
        float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));
        int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC)));

        MatrixStack matrices = e.getMatrixStack();
        long trailLifeMs = 160L;

        int total = Math.min(ring2GlowCount, RING2_GLOW_MAX);
        for (int i = 0; i < total; i++) {
            int slot = (ring2GlowHead - 1 - i) & (RING2_GLOW_MAX - 1);
            long age = nowMs - ring2GlowTime[slot];
            if (age >= trailLifeMs) continue;

            float life = 1f - (float) age / trailLifeMs;
            float a = alphaPC * life * life;
            if (a <= 0.01f) continue;

            double wx = ring2GlowX[slot] - cam.x;
            double wy = ring2GlowY[slot] - cam.y;
            double wz = ring2GlowZ[slot] - cam.z;

            int hue = ring2GlowHue[slot];
            int color = getEspColor(hue);
            int blended = colorOnHit.getValue() ? ColorUtil.overCol(ColorUtil.multAlpha(color, a), ColorUtil.multAlpha(redColor, a), hurtPC) : ColorUtil.multAlpha(color, a);
            int finalColor = ColorUtil.replAlpha(blended, MathHelper.clamp((int) (255 * a), 0, 255));

            matrices.push();
            matrices.translate(wx, wy, wz);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
            float dotSize = 0.1f * size.getValue();
            matrices.scale(dotSize, dotSize, dotSize);

            drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"))),
                    matrices.peek().getPositionMatrix(), finalColor, finalColor, finalColor, finalColor, MathHelper.clamp((int) (255 * a), 0, 255));

            if (saturation.getValue()) {
                drawGradientQuad(immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"))),
                        matrices.peek().getPositionMatrix(), finalColor, finalColor, finalColor, finalColor, MathHelper.clamp((int) (255 * a), 0, 255));
            }

            matrices.pop();
        }
    }

    private void renderChains(EventRender3D e, LivingEntity currentTarget, float alphaPC, VertexConsumerProvider.Immediate immediate) {
        boolean chainTargetAlive = currentTarget != null && currentTarget.isAlive();

        if (chainTargetAlive && chainSpawnAnimation < 1.0f) {
            chainSpawnAnimation += 0.04f;
        } else if (!chainTargetAlive && chainSpawnAnimation > 0.0f) {
            chainSpawnAnimation -= 0.08f;
        }
        chainSpawnAnimation = MathHelper.clamp(chainSpawnAnimation, 0f, 1f);

        if (currentTarget != null) chainLastTarget = currentTarget;

        if (chainSpawnAnimation > 0f && chainLastTarget != null) {
            int hurtTicks = chainLastTarget.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));
            renderChainsInternal(chainLastTarget, e.getMatrixStack(), e.getTickDelta(), chainSpawnAnimation * alphaPC, hurtPC, immediate);
        } else if (chainSpawnAnimation <= 0f) {
            chainLastRenderPosition = null;
            chainLastTarget = null;
        }
    }

    private void renderChainsInternal(LivingEntity chainTarget, MatrixStack ms, float partialTicks, float alphaPC, float hurtPC, VertexConsumerProvider.Immediate immediate) {
        if (chainTarget == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d interpolated = chainTarget.getLerpedPos(partialTicks);

        double entX = interpolated.x - cam.x;
        double entY = interpolated.y - cam.y - 0.5f;
        double entZ = interpolated.z - cam.z;

        float movingValue = (System.currentTimeMillis() % 3600000) / 10f;
        float gradusX = (float) (20 * Math.min(1 + Math.sin(Math.toRadians(movingValue)), 1));
        float gradusZ = (float) (20 * (Math.min(1 + Math.sin(Math.toRadians(movingValue)), 2) - 1));

        float radiusAnim = 1.25f - 0.5f * alphaPC;
        float width = chainTarget.getWidth() * 1.8f * radiusAnim * size.getValue();

        int baseColor = ColorUtil.fade(1);
        int redColor = getHitColor(alphaPC, ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC)));
        int blendedColor = colorOnHit.getValue() ? ColorUtil.overCol(baseColor, redColor, hurtPC) : baseColor;

        int linksStep = 18;
        int totalAngle = 360 * 2;
        float chainSize = 4f * size.getValue();
        float down = 1f;

        for (int chain = 0; chain < 2; chain++) {
            float val = 1.2f - 0.5f * (chain == 0 ? 1.0f : 0.9f);

            ms.push();
            ms.translate(entX, entY + chainTarget.getHeight() / 2.0f, entZ);

            float x = 0, y = 0, z = 0;

            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(chain == 0 ? gradusX : -gradusX));
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(chain == 0 ? gradusZ : -gradusZ));

            int alphaVal = MathHelper.clamp((int) (alphaPC * 255), 0, 255);
            int color = ColorUtil.replAlpha(blendedColor, alphaVal);

            VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/chain.png")));
            Matrix4f matrix = ms.peek().getPositionMatrix();

            int modif = linksStep / 2;
            for (int i = 0; i < totalAngle; i += modif) {
                float prevSin = (float) (x + (chain == 0 ? gradusX : -gradusX) / 100F + Math.sin(Math.toRadians(i - modif + movingValue * 0.5f)) * width * val);
                float prevCos = (float) (z + (chain == 0 ? -gradusZ : gradusZ) / 100F + Math.cos(Math.toRadians(i - modif + movingValue * 0.5f)) * width * val);
                float sin = (float) (x + (chain == 0 ? gradusX : -gradusX) / 100F + Math.sin(Math.toRadians(i + movingValue * 0.5f)) * width * val);
                float cos = (float) (z + (chain == 0 ? -gradusZ : gradusZ) / 100F + Math.cos(Math.toRadians(i + movingValue * 0.5f)) * width * val);

                int r = (color >> 16) & 0xFF;
                int g = (color >> 8) & 0xFF;
                int b = color & 0xFF;
                int a = (color >> 24) & 0xFF;

                buffer.vertex(matrix, prevSin, y, prevCos).color(r, g, b, a).texture(1f / 360f * (float) (i - modif) * chainSize, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                buffer.vertex(matrix, sin, y, cos).color(r, g, b, a).texture(1f / 360f * (float) i * chainSize, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                buffer.vertex(matrix, sin, y + down, cos).color(r, g, b, a).texture(1f / 360f * (float) i * chainSize, 1 - 0.01f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                buffer.vertex(matrix, prevSin, y + down, prevCos).color(r, g, b, a).texture(1f / 360f * (float) (i - modif) * chainSize, 1 - 0.01f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
            }

            ms.pop();

            if (saturation.getValue()) {
                ms.push();
                ms.translate(entX, entY + chainTarget.getHeight() / 2.0f, entZ);

                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(chain == 0 ? gradusX : -gradusX));
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(chain == 0 ? gradusZ : -gradusZ));

                VertexConsumer satBuffer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/chain.png")));
                Matrix4f satMatrix = ms.peek().getPositionMatrix();

                for (int i = 0; i < totalAngle; i += modif) {
                    float prevSin = (float) (x + (chain == 0 ? gradusX : -gradusX) / 100F + Math.sin(Math.toRadians(i - modif + movingValue * 0.5f)) * width * val);
                    float prevCos = (float) (z + (chain == 0 ? -gradusZ : gradusZ) / 100F + Math.cos(Math.toRadians(i - modif + movingValue * 0.5f)) * width * val);
                    float sin = (float) (x + (chain == 0 ? gradusX : -gradusX) / 100F + Math.sin(Math.toRadians(i + movingValue * 0.5f)) * width * val);
                    float cos = (float) (z + (chain == 0 ? -gradusZ : gradusZ) / 100F + Math.cos(Math.toRadians(i + movingValue * 0.5f)) * width * val);

                    int r2 = (color >> 16) & 0xFF;
                    int g2 = (color >> 8) & 0xFF;
                    int b2 = color & 0xFF;
                    int a2 = (color >> 24) & 0xFF;

                    satBuffer.vertex(satMatrix, prevSin, y, prevCos).color(r2, g2, b2, a2).texture(1f / 360f * (float) (i - modif) * chainSize, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                    satBuffer.vertex(satMatrix, sin, y, cos).color(r2, g2, b2, a2).texture(1f / 360f * (float) i * chainSize, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                    satBuffer.vertex(satMatrix, sin, y + down, cos).color(r2, g2, b2, a2).texture(1f / 360f * (float) i * chainSize, 1 - 0.01f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                    satBuffer.vertex(satMatrix, prevSin, y + down, prevCos).color(r2, g2, b2, a2).texture(1f / 360f * (float) (i - modif) * chainSize, 1 - 0.01f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
                }

                ms.pop();
            }
        }
    }

    private static float easeOutCubic(float x) {
        return 1.0f - (float) Math.pow(1.0f - x, 3);
    }

    private static float easeOutQuad(float x) {
        return 1.0f - (1.0f - x) * (1.0f - x);
    }

    private int applyDamageFlash(int color, LivingEntity entity) {
        if (!colorOnHit.getValue()) return color;

        if (entity != null && entity.hurtTime > 0) {
            lastDamageTime = System.currentTimeMillis();
        }

        float targetIntensity = 0f;
        long timeSinceDamage = System.currentTimeMillis() - lastDamageTime;
        if (timeSinceDamage < DAMAGE_FLASH_DURATION) {
            float progress = (float) timeSinceDamage / DAMAGE_FLASH_DURATION;
            targetIntensity = 1.0f - easeOutCubic(progress);
        }

        damageFlashIntensity = MathHelper.lerp(0.1f, damageFlashIntensity, targetIntensity);
        if (damageFlashIntensity < 0.05f) return color;

        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF, a = (color >> 24) & 0xFF;
        int hitR = 255, hitG = 50, hitB = 50;
        if (hitColorMode.is("Кастом")) {
            int custom = customHitColor.getValue();
            hitR = (custom >> 16) & 0xFF;
            hitG = (custom >> 8) & 0xFF;
            hitB = custom & 0xFF;
        }
        int finalR = (int) MathHelper.lerp(damageFlashIntensity, r, hitR);
        int finalG = (int) MathHelper.lerp(damageFlashIntensity, g, hitG);
        int finalB = (int) MathHelper.lerp(damageFlashIntensity, b, hitB);

        return (a << 24) | (finalR << 16) | (finalG << 8) | finalB;
    }

    private static void drawJelloQuad(VertexConsumer buffer, Matrix4f matrix, float size, int r, int g, int b, int a) {
        float half = size / 2.0f;
        buffer.vertex(matrix, -half, -half, 0.0f).color(r, g, b, a).texture(0.0f, 0.0f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix,  half, -half, 0.0f).color(r, g, b, a).texture(1.0f, 0.0f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix,  half,  half, 0.0f).color(r, g, b, a).texture(1.0f, 1.0f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, -half,  half, 0.0f).color(r, g, b, a).texture(0.0f, 1.0f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
    }

    private void renderJello(EventRender3D event, LivingEntity currentTarget, float alphaPC, VertexConsumerProvider.Immediate immediate) {
        float spd = Math.max(0.1F, speed.getValue());
        jelloMoving += 4f * spd;

        float alpha = alphaPC;
        if (alpha <= 0.0F) return;

        LivingEntity entityToRender = currentTarget != null ? currentTarget : this.target;
        if (entityToRender == null) return;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d targetPos = entityToRender.getLerpedPos(event.getTickDelta());
        Vec3d renderPos = targetPos.subtract(cameraPos);

        float entityWidth = entityToRender.getWidth() * 1.65f * size.getValue();
        float entityHeight = entityToRender.getHeight() - 0.15f;
        float alphaAnim = (currentTarget != null) ? easeOutCubic(alpha) : easeOutQuad(alpha);

        int color = applyDamageFlash(getEspColorSingle(), entityToRender);

        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        MatrixStack matrices = event.getMatrixStack();
        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png")));

        float scale = Math.max(0.5f, 0.7f - 0.2f * alphaAnim);
        float sizeBase = 0.2f * size.getValue();
        float sizeLarge = 0.2f * size.getValue();

        matrices.push();
        matrices.translate(renderPos.x, renderPos.y, renderPos.z);

        for (int i = 0; i < 360; i += 2) {
            double rad = Math.toRadians(i + jelloMoving);
            float xOffset = (float) (Math.cos(rad) * entityWidth * scale);
            float zOffset = (float) (Math.sin(rad) * entityWidth * scale);

            for (int j = 0; j < 15; ++j) {
                float yOffsetLayer = entityHeight / 1.7f + (entityHeight / 2.0f) * (float) Math.cos(Math.toRadians(jelloMoving / 1.5f + j * 2.0f));

                matrices.push();
                matrices.translate(xOffset, yOffsetLayer, zOffset);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));

                Matrix4f matrix = matrices.peek().getPositionMatrix();
                int finalAlpha = MathHelper.clamp((int) (255 * alphaAnim * ((float) j / 15.0f) * 0.05f * opacity.getValue()), 0, 255);

                drawJelloQuad(buffer, matrix, sizeBase, r, g, b, finalAlpha);

                matrices.pop();
            }
        }
        matrices.pop();

        matrices.push();
        matrices.translate(renderPos.x, renderPos.y, renderPos.z);

        for (int i = 0; i < 360; i += 2) {
            double rad = Math.toRadians(i + jelloMoving);
            float xOffset = (float) (Math.cos(rad) * entityWidth * scale);
            float zOffset = (float) (Math.sin(rad) * entityWidth * scale);
            float yOffset = entityHeight / 1.75f + (entityHeight / 2.0f) * (float) Math.cos(Math.toRadians(jelloMoving / 1.5f + 30.0f));

            matrices.push();
            matrices.translate(xOffset, yOffset, zOffset);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));

            Matrix4f matrix = matrices.peek().getPositionMatrix();
            int finalAlpha = MathHelper.clamp((int) (255 * alphaAnim * 0.2f * opacity.getValue()), 0, 255);

            drawJelloQuad(buffer, matrix, sizeLarge, r, g, b, finalAlpha);

            matrices.pop();
        }
        matrices.pop();
    }
}
