package daunleak.base.module.impl.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.math.Axis;
import daunleak.base.manager.event_impl.*;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.taskript.StopWatch;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@ModuleInfo(
        name = "Particles",
        desc = "Кастомные частицы при ударах и беге",
        category = Category.RENDER
)
public class Particles extends Module implements ModulePreview {

    public ButtonSetting previewButton = PreviewSettings.button(this);

    public BooleanSetting onAttack = new BooleanSetting(this,"При атаке",true);
    public SliderSetting onAtSizs = new SliderSetting(this,"Кол в атаке",20,5,50,1).setVisible(() -> onAttack.getValue());
    public BooleanSetting totem = new BooleanSetting(this,"При тотеме",true);
    public SliderSetting onTtSizs = new SliderSetting(this,"Кол при тотеме",75,20,150,1).setVisible(() -> totem.getValue());
    public BooleanSetting perka = new BooleanSetting(this,"При кидании",true);
    public SliderSetting onPerkSizs = new SliderSetting(this,"Кол при кидании",3,1,8,1).setVisible(() -> perka.getValue());
    public BooleanSetting worlds = new BooleanSetting(this,"В мире",true);
    public SliderSetting onworldsSizs = new SliderSetting(this,"Кол в мире",10,2,60,1).setVisible(() -> worlds.getValue());
    public BooleanSetting move = new BooleanSetting(this,"При движении",true);
    private final ModeSetting particleMode = new ModeSetting(this, "Тип частиц","Circle","Bloom","Star","Heart","Snow","Dollar","Pumpkin");
    private final SliderSetting size = new SliderSetting(this, "Размер", 0.5F, 0.0F, 1F, 0.1F);
    public BooleanSetting glows = new BooleanSetting(this,"Свечения",true);
    private final SliderSetting glowsiz = new SliderSetting(this, "Сила свечения", 0.5F, 0.0F, 1F, 0.1F).setVisible(() -> glows.getValue());
    public BooleanSetting rotations = new BooleanSetting(this,"Ротация",true);

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 4F, 0F, 2F);

    public final List<Particle> targetParticles = new ArrayList<>();
    public final List<Particle> totemParticles = new ArrayList<>();
    public final List<Particle> frameParticles = new ArrayList<>();
    public final List<Particle> worldParticles = new ArrayList<>();

    private long totemSpawnStartTime = 0;
    private Entity totemTargetEntity = null;
    private int totemParticlesLeftToSpawn = 0;
    private int totalTotemParticlesToSpawn = 0;

    @Override
    public void toggle() {
        super.toggle();
        clear();
    }

    @EventHandler
    public void onEvent(WorldLoadEvent event) {
        clear();
    }

    private void spawnParticle(List<Particle> particles, Vec3 position, Vec3 velocity, boolean isWorld) {
        float particleSize = 0.05F + (this.size.getValue() * 0.2F);
        int color = ColorUtil.fade(particles.size() * 100);

        ParticleType type = switch (this.particleMode.getValue()) {
            case "Heart" -> ParticleType.HEART;
            case "Star" -> ParticleType.STAR;
            case "Snow" -> ParticleType.SNOOW;
            case "Bloom" -> ParticleType.BLOOM;
            case "Circle" -> ParticleType.CIRCLE;
            case "Client" -> ParticleType.STAR_NEW;
            case "Dollar" -> ParticleType.DOLLAR;
            case "Pumpkin" -> ParticleType.PUMPKIN;
            default ->  ParticleType.BLOOM;
        };

        particles.add(new Particle(type,
                position.add(0, particleSize, 0),
                velocity,
                particles.size(),
                (int) MathUtil.step(MathUtil.randomValue(0, 360), 15),
                color,
                particleSize,
                1.1F,
                isWorld,
                false)
        );
    }

    public void spawnParticleTotem(List<Particle> particles, Vec3 position, Vec3 velocity) {
        float particleSize = 0.05F + (this.size.getValue() * 0.2F);

        ParticleType type = switch (this.particleMode.getValue()) {
            case "Heart" -> ParticleType.HEART;
            case "Star" -> ParticleType.STAR;
            case "Snow" -> ParticleType.SNOOW;
            case "Circle" -> ParticleType.CIRCLE;
            case "Bloom" -> ParticleType.BLOOM;
            case "Client" -> ParticleType.STAR_NEW;
            case "Dollar" -> ParticleType.DOLLAR;
            case "Pumpkin" -> ParticleType.PUMPKIN;
            default ->  ParticleType.BLOOM;
        };

        int[] colors = new int[]{
                ColorUtil.getColor(221, 218, 127),
                ColorUtil.getColor(127, 221, 144),
                ColorUtil.getColor(255, 215, 0),
                ColorUtil.getColor(50, 205, 50)
        };
        int col = colors[MathUtil.randomInt(0, colors.length - 1)];
        particles.add(new Particle(type,
                position.add(0, particleSize, 0),
                velocity,
                particles.size(),
                (int) MathUtil.step(MathUtil.randomValue(0, 360), 15),
                col,
                particleSize,
                1.1F,
                false,
                true)
        );
    }

    @EventHandler
    public void onEvent(AttackEvent event) {
        if (onAttack.getValue()) spawnAttackBurst(event.getTarget());
    }

    public void spawnAttackBurst(Entity target) {
        if (target == null) return;

        float motion = 1.1F;
        for (int i = 0; i < onAtSizs.getValue(); i++) {
            spawnParticle(targetParticles,
                    new Vec3(target.getX() + MathUtil.randomValue(-0.035F, 0.035F),
                            target.getY() + MathUtil.randomValue(0.1F, target.getBbHeight()),
                            target.getZ() + MathUtil.randomValue(-0.035F, 0.035F)),
                    new Vec3(MathUtil.randomValue(-motion + 0.2F, motion - 0.2F),
                            MathUtil.randomValue(-motion, motion / 2 ),
                            MathUtil.randomValue(-motion + 0.2F, motion - 0.2F)),
                    false);
        }
    }

    public void spawnTotemBurst(Entity target, int count) {
        if (target == null) return;

        for (int i = 0; i < count; i++) {
            double angle = MathUtil.randomValue(0, Math.PI * 2);
            double speedXZ = MathUtil.randomValue(2.5, 4.0) * 0.1F;

            spawnParticleTotem(totemParticles,
                    new Vec3(target.getX() + MathUtil.randomValue(-0.2, 0.2),
                            target.getY() + MathUtil.randomValue(0.1F, target.getBbHeight()),
                            target.getZ() + MathUtil.randomValue(-0.2, 0.2)),
                    new Vec3(Math.cos(angle) * speedXZ,
                            MathUtil.randomValue(0.0, target.getBbHeight() / 4),
                            Math.sin(angle) * speedXZ));
        }
    }

    public void spawnThrowBurst(Entity target) {
        if (target == null) return;

        Vec3 pos = target.position().add(0, target.getBbHeight() * 0.6F, 0);
        for (int i = 0; i < onPerkSizs.getValue() * 8; i++) {
            spawnParticle(frameParticles,
                    pos.add(MathUtil.randomValue(-0.1, 0.1),
                            MathUtil.randomValue(-0.1, 0.1),
                            MathUtil.randomValue(-0.1, 0.1)),
                    new Vec3(MathUtil.randomValue(-0.15, 0.15),
                            MathUtil.randomValue(-0.15, 0.15),
                            MathUtil.randomValue(-0.15, 0.15)),
                    true);
        }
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
    public void previewSpawn(PreviewContext ctx) {
        Entity target = ctx.dummy();
        if (target == null) return;

        List<Runnable> demos = new ArrayList<>(3);
        if (onAttack.getValue()) demos.add(() -> spawnAttackBurst(target));
        if (totem.getValue()) demos.add(() -> spawnTotemBurst(target, onTtSizs.getValue().intValue()));
        if (perka.getValue()) demos.add(() -> spawnThrowBurst(target));
        if (demos.isEmpty()) demos.add(() -> spawnAttackBurst(target));

        demos.get(Math.floorMod(ctx.phase(), demos.size())).run();
    }

    @Override
    public void previewStop() {
        clear();
    }

    @EventHandler
    public void onPacket(EventPacket e) {
        if (!(e.getPacket() instanceof ClientboundEntityEventPacket packet)) return;

        if (packet.getEventId() == 35) {
            Entity entity = packet.getEntity(mc.level);
            if (entity == null) return;

            if (totem.getValue()) {
                this.totemTargetEntity = entity;
                this.totalTotemParticlesToSpawn = (int) onTtSizs.getValue().intValue();
                this.totemParticlesLeftToSpawn = this.totalTotemParticlesToSpawn;
                this.totemSpawnStartTime = System.currentTimeMillis();
            }
        }
    }

    @EventHandler
    public void onEvent(EventTick e) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;

        if (perka.getValue()) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof ThrownEnderpearl || entity instanceof Arrow || entity instanceof ThrownTrident)) {
                    continue;
                }
                if (entity instanceof ThrownTrident trident && trident.onGround()) {
                    continue;
                }

                boolean isMoving = entity.xOld != entity.getX() || entity.yOld != entity.getY() || entity.zOld != entity.getZ();
                if (!isMoving) continue;

                Vec3 pos = entity.position();

                for (int i = 0; i < onPerkSizs.getValue(); i++) {
                    spawnParticle(
                            frameParticles,
                            new Vec3(
                                    pos.x + Mth.nextDouble(RandomSource.create(), -0.1, 0.1),
                                    pos.y + Mth.nextDouble(RandomSource.create(), -0.1, 0.1),
                                    pos.z + Mth.nextDouble(RandomSource.create(), -0.1, 0.1)
                            ),
                            new Vec3(
                                    Mth.nextDouble(RandomSource.create(), -0.15, 0.15),
                                    Mth.nextDouble(RandomSource.create(), -0.15, 0.15 ),
                                    Mth.nextDouble(RandomSource.create(), -0.15, 0.15)
                            ),
                            true
                    );
                }
            }
        }
    }

    @EventHandler
    public void onEvent(MotionEvent e) {
        if(move.getValue() && hasPlayerMoved()) {
            spawnParticle(frameParticles,
                    new Vec3(mc.player.getX() + MathUtil.randomValue(-0.1, 0.1),
                            mc.player.getY() + MathUtil.randomValue(0, mc.player.getBbHeight()),
                            mc.player.getZ() + MathUtil.randomValue(-0.1, 0.1)),
                    new Vec3(MathUtil.randomValue(-0.3, 0.3),
                            MathUtil.randomValue(-0.03, 0.3),
                            MathUtil.randomValue(-0.3, 0.3)),
                    true);
        }

        if (worlds.getValue()) {
            if (mc.level == null || mc.player == null) return;

            int r = 24;
            for (int i = 0; i < onworldsSizs.getValue(); i++) {
                Vec3 additional = mc.player.position().add(
                        MathUtil.randomValue(-r, r),
                        0,
                        MathUtil.randomValue(-r, r)
                );

                BlockPos topPos = mc.level.getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING,
                        BlockPos.containing(additional)
                );

                double x = topPos.getX() + MathUtil.randomValue(-3, 3);
                double z = topPos.getZ() + MathUtil.randomValue(-3, 3);
                double y = mc.player.getY() + MathUtil.randomValue(mc.player.getBbHeight(), r);

                Vec3 spawnPos = new Vec3(x, y, z);

                while (!mc.level.isEmptyBlock(BlockPos.containing(spawnPos)) && spawnPos.y < mc.level.getMaxY()) {
                    spawnPos = spawnPos.add(0, 1, 0);
                }

                spawnParticle(
                        worldParticles,
                        spawnPos,
                        new Vec3(
                                mc.player.getDeltaMovement().x + MathUtil.randomValue(-0.6F, 0.6F),
                                MathUtil.randomValue(-0.01, 0.44),
                                mc.player.getDeltaMovement().z + MathUtil.randomValue(-0.6F, 0.6F)
                        ),
                        true
                );
            }
        }

        if (totemParticlesLeftToSpawn > 0 && totemTargetEntity != null) {
            if (totemTargetEntity.isAlive() || mc.level.getEntity(totemTargetEntity.getId()) != null) {

                long elapsed = System.currentTimeMillis() - totemSpawnStartTime;
                long totalDuration = 1500;

                if (elapsed < totalDuration) {
                    int expectedSpawnedSoFar = (int) ((double) elapsed / totalDuration * totalTotemParticlesToSpawn);
                    int currentSpawned = totalTotemParticlesToSpawn - totemParticlesLeftToSpawn;
                    int toSpawnThisTick = expectedSpawnedSoFar - currentSpawned;

                    if (toSpawnThisTick > totemParticlesLeftToSpawn) {
                        toSpawnThisTick = totemParticlesLeftToSpawn;
                    }

                    for (int i = 0; i < toSpawnThisTick; i++) {
                        double angle = MathUtil.randomValue(0, Math.PI * 2);
                        double speedXZ = MathUtil.randomValue(2.5, 4.0) * 0.1F;
                        double motionX = Math.cos(angle) * speedXZ;
                        double motionZ = Math.sin(angle) * speedXZ;
                        double motionY = MathUtil.randomValue(0.0, totemTargetEntity.getBbHeight() / 4);

                        spawnParticleTotem(totemParticles,
                                new Vec3(totemTargetEntity.getX() + MathUtil.randomValue(-0.2, 0.2),
                                        totemTargetEntity.getY() + MathUtil.randomValue(0.1F, totemTargetEntity.getBbHeight()),
                                        totemTargetEntity.getZ() + MathUtil.randomValue(-0.2, 0.2)),
                                new Vec3(motionX, motionY, motionZ));

                        totemParticlesLeftToSpawn--;
                    }
                } else {
                    for (int i = 0; i < totemParticlesLeftToSpawn; i++) {
                        double angle = MathUtil.randomValue(0, Math.PI * 2);
                        double speedXZ = MathUtil.randomValue(2.5, 4.0) * 0.1F;
                        double motionX = Math.cos(angle) * speedXZ;
                        double motionZ = Math.sin(angle) * speedXZ;
                        double motionY = MathUtil.randomValue(0.0, totemTargetEntity.getBbHeight() / 4);

                        spawnParticleTotem(totemParticles,
                                new Vec3(totemTargetEntity.getX() + MathUtil.randomValue(-0.2, 0.2),
                                        totemTargetEntity.getY() + MathUtil.randomValue(0.1F, totemTargetEntity.getBbHeight()),
                                        totemTargetEntity.getZ() + MathUtil.randomValue(-0.2, 0.2)),
                                new Vec3(motionX, motionY, motionZ));
                    }
                    totemParticlesLeftToSpawn = 0;
                    totemTargetEntity = null;
                }
            } else {
                totemParticlesLeftToSpawn = 0;
                totemTargetEntity = null;
            }
        }

        removeExpiredParticles(frameParticles, 3000);
        removeExpiredParticles(totemParticles, 3500);
        removeExpiredParticles(worldParticles, 3500);
        removeExpiredParticles(targetParticles, 6000);
    }

    private boolean hasPlayerMoved() {
        return mc.player.xOld != mc.player.getX()
                || mc.player.yOld != mc.player.getY()
                || mc.player.zOld != mc.player.getZ();
    }

    private void removeExpiredParticles(List<Particle> particles, long lifespan) {
        particles.removeIf(particle -> particle.time().finished(lifespan));
    }

    private long lastUpdateTime = System.nanoTime();
    private final ByteBufferBuilder boxAllocator = new ByteBufferBuilder(1 << 12);

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxAllocator.clear();
    }

    @EventHandler
    public void onEvent(EventRender3D event) {
        PoseStack matrix = event.getMatrixStack();
        long now = System.nanoTime();
        double deltaTime = (now - lastUpdateTime) / 1_000_000_000.0;
        lastUpdateTime = now;

        matrix.pushPose();
        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(boxAllocator);

        if(glows.getValue()) {
            renderParticlesGlow(matrix, immediate, targetParticles, 2000, 2500, deltaTime);
            renderParticlesGlow(matrix, immediate, totemParticles, 1000, 1500, deltaTime);
            renderParticlesGlow(matrix, immediate, worldParticles, 1000, 1500, deltaTime);
            renderParticlesGlow(matrix, immediate, frameParticles, 750, 1000, deltaTime);
        }
        renderParticles(matrix, immediate, targetParticles, 2000, 2500, deltaTime);
        renderParticles(matrix, immediate, totemParticles, 1000, 1500, deltaTime);
        renderParticles(matrix, immediate, worldParticles, 1000, 1500, deltaTime);
        renderParticles(matrix, immediate, frameParticles, 750, 1000, deltaTime);

        immediate.endBatch();
        matrix.popPose();
    }

    private static final Map<ParticleType, RenderType> RENDER_LAYER_CACHE = new ConcurrentHashMap<>();
    private static final RenderPipeline TEXTURED_QUADS_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/textured_quads"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private void renderParticles(PoseStack matrix, MultiBufferSource.BufferSource immediate, List<Particle> particles, long fadeInTime, long fadeOutTime, double deltaTime) {
        if (particles.isEmpty()) return;

        matrix.pushPose();
        for (Particle particle : particles) {
            particle.update(deltaTime);

            boolean notFinishedFadeIn = !particle.time().finished(fadeInTime);
            boolean finishedFadeOut = particle.time().finished(fadeOutTime);

            if (notFinishedFadeIn) {
                particle.animation().run(1, 0.5F, Easings.LINEAR, true);
            } else if (finishedFadeOut) {
                particle.animation().run(0, 2, Easings.LINEAR, true);
            }

            if (particle.animation.isAlive()) {
                particle.animation.update();
            }

            float animValue = particle.animation.get();
            int alpha = (int) (animValue * 255);
            if (alpha <= 0) continue;

            int color = ColorUtil.replAlpha(particle.color(), alpha);
            Vec3 v = particle.position();
            renderParticle(matrix, immediate, particle, (float) v.x, (float) v.y, (float) v.z, particle.size * animValue, color, alpha);
        }
        matrix.popPose();
    }

    private void renderParticle(PoseStack matrix, MultiBufferSource.BufferSource immediate,
                                Particle particle, float x, float y, float z,
                                float pos, int color, int alpha) {
        matrix.pushPose();
        setupOrientationMatrix(matrix, x, y, z);
        matrix.rotate(mc.gameRenderer.mainCamera().rotation());
        if(rotations.getValue()) matrix.rotate(Axis.ZP.rotationDegrees(particle.rotate()));

        PoseStack.Pose entry = matrix.last();
        Matrix4f matrix4f = entry.pose();
        Matrix3f normalMatrix = entry.normal();

        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(particle.type().texture()));

        drawTexturedQuad(buffer, matrix4f, normalMatrix, -pos, -pos, pos * 2, pos * 2, color, alpha);

        if (particle.type == ParticleType.BLOOM && glows.getValue()) {
            drawTexturedQuad(buffer, matrix4f, normalMatrix, -pos / 2, -pos / 2, pos, pos, color, alpha);
        }
        matrix.popPose();
    }

    private void renderParticlesGlow(PoseStack matrix, MultiBufferSource.BufferSource immediate, List<Particle> particles, long fadeInTime, long fadeOutTime, double deltaTime) {
        if (particles.isEmpty()) return;

        matrix.pushPose();
        for (Particle particle : particles) {

            float animValue = particle.animation.get();
            int alpha = (int) (animValue * 255 * glowsiz.getValue());
            if (alpha <= 0) continue;

            int color = ColorUtil.replAlpha(particle.color(), alpha);
            Vec3 v = particle.position();
            renderParticle2(matrix, immediate, particle, (float) v.x, (float) v.y, (float) v.z, particle.size  * animValue, color, alpha);
        }
        matrix.popPose();
    }

    private void renderParticle2(PoseStack matrix, MultiBufferSource.BufferSource immediate,
                                 Particle particle, float x, float y, float z,
                                 float pos, int color, int alpha) {
        matrix.pushPose();
        setupOrientationMatrix(matrix, x, y, z);
        matrix.rotate(mc.gameRenderer.mainCamera().rotation());
        if(rotations.getValue()) matrix.rotate(Axis.ZP.rotationDegrees(particle.rotate()));

        PoseStack.Pose entry = matrix.last();
        Matrix4f matrix4f = entry.pose();
        Matrix3f normalMatrix = entry.normal();

        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(ParticleType.BLOOM.texture));

        drawTexturedQuad(buffer, matrix4f, normalMatrix, -pos * 3, -pos * 3, pos * 6, pos * 6, color, alpha);

        matrix.popPose();
    }

    public static final Function<Identifier, RenderType> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(TEXTURED_QUADS_PIPELINE)
                        .withTexture("Sampler0", texture)
                        .sortOnUpload()
                        .createRenderSetup();
                return RenderType.create("wtex", setup);
            });

    private static final Vector3f REUSABLE_NORMAL = new Vector3f(0, 0, 1);

    private void drawTexturedQuad(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float y, float width, float height, int color, int alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        REUSABLE_NORMAL.set(0, 0, 1);
        normalMatrix.transform(REUSABLE_NORMAL);
        REUSABLE_NORMAL.normalize();

        float x1 = x;
        float y1 = y;
        float x2 = x + width;
        float y2 = y + height;

        buffer.addVertex(matrix, x1, y1, 0.0f).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y1, 0.0f).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y2, 0.0f).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x1, y2, 0.0f).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
    }

    public static void setupOrientationMatrix(PoseStack matrix, float x, float y, float z) {
        setupOrientationMatrix(matrix, (double) x, y, z);
    }

    public static void setupOrientationMatrix(PoseStack matrix, double x, double y, double z) {
        final Vec3 renderPos = mc.getEntityRenderDispatcher().camera.position();
        matrix.translate(x - renderPos.x, y - renderPos.y, z - renderPos.z);
    }

    private void clear() {
        targetParticles.clear();
        frameParticles.clear();
        totemParticles.clear();
        worldParticles.clear();
        totemParticlesLeftToSpawn = 0;
        totalTotemParticlesToSpawn = 0;
        totemTargetEntity = null;
        totemSpawnStartTime = 0;
    }

    @Getter
    @Accessors(fluent = true)
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public enum ParticleType {
        HEART("heart",true),
        STAR("star",true),
        BLOOM("glow",true),
        CIRCLE("circle",true),
        STAR_NEW("client",true),
        SNOOW("snowflake",true),
        DOLLAR("dollar",true),
        PUMPKIN("pumpkin",true);;

        Identifier texture;
        boolean rotatable;

        ParticleType(String name, boolean rotatable) {
            this.texture = Identifier.fromNamespaceAndPath("client", "textures/particles/" + name + ".png");
            this.rotatable = rotatable;
        }
    }

    @Getter
    @Accessors(fluent = true)
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class Particle {
        ParticleType type;
        @NonFinal Vec3 position;
        @NonFinal Vec3 velocity;
        int index;
        int color;
        float size;
        private static final double BASE_VELOCITY = 0.05;
        double speedMultiplier;
        boolean isWorldParticle;
        boolean isTotem;

        StopWatch time = new StopWatch();
        Animation animation = new Animation();

        @NonFinal private float rotate = 0;

        public Particle(ParticleType type, Vec3 position, Vec3 velocity, int index, int rotate, int color, float size,
                        double speedMultiplier, boolean isWorldParticle, boolean isTotem) {
            this.type = type;
            this.position = position;
            this.velocity = isTotem ? velocity.scale(0.08) : velocity.scale(BASE_VELOCITY);
            this.index = index;
            this.color = color;
            this.rotate = rotate;
            this.size = size;
            this.speedMultiplier = speedMultiplier;
            this.isWorldParticle = isWorldParticle;
            this.isTotem = isTotem;
            this.time.reset();
        }

        public void update(double deltaTime) {
            double ticks = deltaTime * 120.0;
            if (ticks <= 0) return;

            double bounciness = 0.85;
            double gravity = isWorldParticle ? 0.0001 : 0.0005;

            double nextX = position.x + velocity.x * ticks;
            double nextY = position.y + velocity.y * ticks;
            double nextZ = position.z + velocity.z * ticks;

            if (isBlockSolid(nextX, position.y, position.z)) {
                velocity = new Vec3(-velocity.x * bounciness, velocity.y, velocity.z);
            } else {
                position = new Vec3(nextX, position.y, position.z);
            }

            if (isBlockSolid(position.x, nextY, position.z)) {
                velocity = new Vec3(velocity.x,  -velocity.y * bounciness, velocity.z);
            } else {
                position = new Vec3(position.x, nextY, position.z);
            }

            if (isBlockSolid(position.x, position.y, nextZ)) {
                velocity = new Vec3(velocity.x, velocity.y, -velocity.z * bounciness);
            } else {
                position = new Vec3(position.x, position.y, nextZ);
            }

            velocity = velocity.subtract(0, gravity * ticks, 0);
            rotate += ( 2.0f) * ticks;
        }
    }

    public static boolean isBlockSolid(final double x, final double y, final double z) {
        if (mc.level == null) return false;
        BlockPos pos = BlockPos.containing(x, y, z);
        return mc.level.getBlockState(pos).isCollisionShapeFullBlock(mc.level, pos);
    }
}