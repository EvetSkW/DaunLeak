package daunleak.base.utils.render;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class TargetLightningRenderer {

    private static final Minecraft mc = Minecraft.getInstance();
    private static final int MAX_STRANDS = 16;
    private static final int SEGMENTS_PER_STRAND = 20;
    private static final int WHITE = 0xFFFFFFFF;

    public static final RenderPipeline LIGHTNING_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/aura_target_lightning"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderType LIGHTNING_LAYER = RenderType.create(
            "aura_target_lightning",
            RenderSetup.builder(LIGHTNING_PIPELINE)
                    .sortOnUpload()
                    .createRenderSetup()
    );

    private final Animation appear = new Animation();
    private final List<LineSegment> lineList = new ArrayList<>();
    private final Random random = new Random();

    private final Strand[] strands = new Strand[MAX_STRANDS];
    private boolean strandsInitialized = false;

    private LivingEntity lastTarget;
    private Vec3 lastTargetPos;
    private float lastTargetWidth = 0.6F;
    private float lastTargetHeight = 1.8F;
    private boolean animationTarget;
    private long lastFrameNanos;

    public TargetLightningRenderer() {
        initStrands();
    }

    private void initStrands() {
        if (!strandsInitialized) {
            long now = System.currentTimeMillis();
            for (int i = 0; i < MAX_STRANDS; i++) {
                strands[i] = new Strand();
                respawnStrand(strands[i], now, 1.0F);
                strands[i].spawnTime = now - (long) (random.nextDouble() * strands[i].lifetimeMs);
            }
            strandsInitialized = true;
        }
    }

    public void render(EventRender3D event, LivingEntity activeTarget, float alphaProgress, float tickDelta,
                       MultiBufferSource.BufferSource immediate,
                       float lengthFactor, float thickness, float radius, float speed,
                       boolean enableGlow, boolean colorOnHit, int hitColor,
                       String colorMode, int customColor) {
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }

        initStrands();

        long nowNanos = System.nanoTime();
        long nowMillis = System.currentTimeMillis();
        this.lastFrameNanos = nowNanos;

        boolean present = valid(activeTarget);
        if (present) {
            this.lastTarget = activeTarget;
            this.lastTargetPos = activeTarget.getPosition(tickDelta);
            this.lastTargetWidth = activeTarget.getBbWidth();
            this.lastTargetHeight = activeTarget.getBbHeight();
        }

        if (dead(this.lastTarget)) {
            present = false;
        }
        updateAnimations(present);

        this.appear.update();
        float appearValue = (float) this.appear.getValue();
        float totalAlpha = appearValue * alphaProgress;

        if (this.lastTarget == null || totalAlpha <= 0.005F) {
            if (!present && appearValue <= 0.01F) {
                this.lastTarget = null;
                this.lineList.clear();
            }
            return;
        }

        LivingEntity renderTarget = present ? activeTarget : this.lastTarget;
        Vec3 basePos;
        float width;
        float height;
        if (renderTarget != null && renderTarget.isAlive()) {
            basePos = renderTarget.getPosition(tickDelta);
            width = renderTarget.getBbWidth();
            height = renderTarget.getBbHeight();
            this.lastTargetPos = basePos;
            this.lastTargetWidth = width;
            this.lastTargetHeight = height;
        } else if (this.lastTargetPos != null) {
            basePos = this.lastTargetPos;
            width = this.lastTargetWidth;
            height = this.lastTargetHeight;
        } else {
            return;
        }

        float hurtFactor = 0.0F;
        if (colorOnHit && renderTarget != null && renderTarget.hurtTime > 0) {
            hurtFactor = (float) Math.sin(renderTarget.hurtTime * (Math.PI / 10.0D));
        }

        float spd = Math.max(0.1F, speed);
        double timeSec = (nowMillis % 100000000L) * 0.001D * spd;
        // Radius setting from ghostRadius
        double baseRadius = (width / 0.6D) * Math.max(0.05F, radius);

        this.lineList.clear();

        int activeStrands = Mth.clamp((int) (6 * Math.max(0.4F, lengthFactor)), 3, MAX_STRANDS);
        long electricStep = (long) (nowMillis / 40L);

        for (int i = 0; i < activeStrands; i++) {
            Strand strand = this.strands[i];
            if (strand == null) {
                strand = new Strand();
                this.strands[i] = strand;
                respawnStrand(strand, nowMillis, spd);
            }

            if (nowMillis - strand.spawnTime >= strand.lifetimeMs) {
                respawnStrand(strand, nowMillis, spd);
            }

            float life = (float) (nowMillis - strand.spawnTime) / (float) strand.lifetimeMs;
            life = Mth.clamp(life, 0.0F, 1.0F);

            float lifeFade;
            if (life < 0.15F) {
                lifeFade = life / 0.15F;
            } else if (life > 0.75F) {
                lifeFade = (1.0F - life) / 0.25F;
            } else {
                lifeFade = 1.0F;
            }
            lifeFade = Mth.clamp(lifeFade, 0.0F, 1.0F);

            float flicker = 0.90F + 0.10F * (float) Math.sin((nowMillis * 0.024D) + i * 4.3D);
            float strandAlpha = totalAlpha * lifeFade * flicker;
            if (strandAlpha <= 0.01F) {
                continue;
            }

            double elapsedSec = (nowMillis - strand.spawnTime) / 1000.0D;
            double curOrbit = strand.baseAngle + elapsedSec * strand.rotSpeed * spd;

            Vec3[] points = new Vec3[SEGMENTS_PER_STRAND + 1];
            int[] segColors = new int[SEGMENTS_PER_STRAND + 1];

            for (int seg = 0; seg <= SEGMENTS_PER_STRAND; seg++) {
                double t = (double) seg / SEGMENTS_PER_STRAND;
                double angle = curOrbit + strand.angleSpan * t;
                double yNorm = strand.yStartNorm + (strand.yEndNorm - strand.yStartNorm) * t;
                double y = yNorm * height;

                double env = Math.sin(Math.PI * t);
                double envTaper = Math.pow(Math.max(0.0D, env), 0.6D);
                double r = baseRadius * strand.radiusMult * (1.0D + 0.14D * env);

                // Dynamic continuous electric jitter
                double waveX = Math.sin(t * 18.0D + timeSec * 12.0D + i * 2.5D) * 0.05D;
                double waveY = Math.cos(t * 16.0D - timeSec * 9.0D + i * 1.8D) * 0.04D;
                double waveZ = Math.cos(t * 18.0D + timeSec * 12.0D + i * 2.5D) * 0.05D;

                double randSeed = Math.sin(seg * 17.3D + i * 43.1D + electricStep * 73.9D);
                double crackleX = Math.sin(randSeed * 43758.5453D) * 0.05D;
                double crackleY = Math.cos(randSeed * 22578.1459D) * 0.03D;
                double crackleZ = Math.sin(randSeed * 63145.8912D) * 0.05D;

                int jitterIdx = Mth.clamp((int) (t * (strand.jitter.length - 1)), 0, strand.jitter.length - 1);
                double jx = (strand.jitter[jitterIdx].x * 0.6D + waveX + crackleX) * envTaper;
                double jy = (strand.jitter[jitterIdx].y * 0.6D + waveY + crackleY) * envTaper;
                double jz = (strand.jitter[jitterIdx].z * 0.6D + waveZ + crackleZ) * envTaper;

                points[seg] = basePos.add(Math.cos(angle) * r + jx, y + jy, Math.sin(angle) * r + jz);

                int strandHueIndex = (int) (i * 40 + seg * 5 + Math.toDegrees(curOrbit) + timeSec * 120.0D);
                int segColor = resolveColor(colorMode, customColor, strandHueIndex);
                if (hurtFactor > 0.01F) {
                    segColor = blendColor(segColor, hitColor, hurtFactor);
                }
                segColors[seg] = segColor;
            }

            // Bright, vivid single stripe lightning lines
            float outerHalfThick = (enableGlow ? 0.030F : 0.018F) * thickness;
            float midHalfThick = 0.015F * thickness;
            float coreHalfThick = 0.006F * thickness;

            for (int seg = 0; seg < SEGMENTS_PER_STRAND; seg++) {
                Vec3 p1 = points[seg];
                Vec3 p2 = points[seg + 1];

                double segT = (seg + 0.5D) / SEGMENTS_PER_STRAND;
                double segEnv = Math.pow(Math.max(0.0D, Math.sin(Math.PI * segT)), 0.5D);
                float segAlpha = strandAlpha * (float) (0.35D + 0.65D * segEnv);
                if (segAlpha <= 0.005F) continue;

                int brightCol1 = ColorUtil.multBright(segColors[seg], 1.25F);
                int brightCol2 = ColorUtil.multBright(segColors[seg + 1], 1.25F);

                int midCol1 = replaceAlpha(brightCol1, (int) (250 * segAlpha));
                int midCol2 = replaceAlpha(brightCol2, (int) (250 * segAlpha));
                int core1 = replaceAlpha(WHITE, (int) (255 * segAlpha));
                int core2 = replaceAlpha(WHITE, (int) (255 * segAlpha));

                // Optional soft outer halo line if saturation/enableGlow is on
                if (enableGlow) {
                    int softCol1 = replaceAlpha(segColors[seg], (int) (90 * segAlpha));
                    int softCol2 = replaceAlpha(segColors[seg + 1], (int) (90 * segAlpha));
                    this.lineList.add(new LineSegment(p1, p2, softCol1, softCol2, outerHalfThick));
                }

                // Vivid color electric stripe
                this.lineList.add(new LineSegment(p1, p2, midCol1, midCol2, midHalfThick));
                // Ultra-bright plasma core
                this.lineList.add(new LineSegment(p1, p2, core1, core2, coreHalfThick));
            }
        }

        Vec3 cameraPos = mc.gameRenderer.mainCamera().position();
        Matrix4f matrix = event.getMatrixStack().last().pose();

        // Render pure lightning lines
        if (!this.lineList.isEmpty()) {
            VertexConsumer consumer = immediate.getBuffer(LIGHTNING_LAYER);
            for (LineSegment line : this.lineList) {
                drawBillboardQuad(consumer, matrix, cameraPos,
                        (float) line.start.x, (float) line.start.y, (float) line.start.z,
                        (float) line.end.x, (float) line.end.y, (float) line.end.z,
                        line.halfThickness, line.color1, line.color2);
            }
            immediate.endBatch(LIGHTNING_LAYER);
        }
    }

    private void respawnStrand(Strand strand, long now, float speed) {
        strand.spawnTime = now;
        long baseLifetime = (long) (340L / Math.max(0.2F, speed));
        strand.lifetimeMs = baseLifetime + random.nextInt((int) Math.max(40L, (long) (200L / Math.max(0.2F, speed))));

        strand.baseAngle = random.nextDouble() * Math.PI * 2.0D;
        double spanDeg = 65.0D + random.nextDouble() * 85.0D;
        strand.angleSpan = Math.toRadians(random.nextBoolean() ? spanDeg : -spanDeg);

        strand.yStartNorm = 0.06D + random.nextDouble() * 0.76D;
        double heightDelta = (0.22D + random.nextDouble() * 0.46D) * (random.nextBoolean() ? 1.0D : -1.0D);
        strand.yEndNorm = Mth.clamp(strand.yStartNorm + heightDelta, 0.05D, 0.95D);

        strand.radiusMult = 0.94D + random.nextDouble() * 0.26D;
        strand.rotSpeed = (0.35D + random.nextDouble() * 0.50D) * (random.nextBoolean() ? 1.0D : -1.0D);

        double jitterAmp = 0.065D + random.nextDouble() * 0.04D;
        for (int i = 0; i < strand.jitter.length; i++) {
            double jx = (random.nextDouble() - 0.5D) * 2.0D * jitterAmp;
            double jy = (random.nextDouble() - 0.5D) * 2.0D * jitterAmp;
            double jz = (random.nextDouble() - 0.5D) * 2.0D * jitterAmp;
            strand.jitter[i] = new Vec3(jx, jy, jz);
        }
    }

    public void reset() {
        this.lastTarget = null;
        this.lastTargetPos = null;
        this.animationTarget = false;
        this.lastFrameNanos = 0L;
        this.lineList.clear();
        this.appear.run(0.0D, 0.0D, Easings.EXPO_OUT);
    }

    public void release() {
        reset();
    }

    private void updateAnimations(boolean present) {
        if (present == this.animationTarget) {
            return;
        }
        this.animationTarget = present;
        float target = present ? 1.0F : 0.0F;
        this.appear.run(target, 0.25D, Easings.SINE_OUT);
    }

    private int resolveColor(String mode, int customColor, int index) {
        int baseColor;
        if ("Кастомный".equalsIgnoreCase(mode) || "Кастом".equalsIgnoreCase(mode) || "Custom".equalsIgnoreCase(mode)) {
            baseColor = ColorUtil.fade(10, index, customColor, ColorUtil.multBright(customColor, 0.75F));
        } else if ("Градиент".equalsIgnoreCase(mode)) {
            baseColor = ColorUtil.fade(index);
        } else {
            baseColor = ColorUtil.getClientColor1(index);
        }

        if (((baseColor >> 24) & 0xFF) == 0) {
            baseColor |= 0xFF000000;
        }
        return baseColor;
    }

    private static boolean valid(LivingEntity entity) {
        return entity != null && entity.isAlive() && !entity.isRemoved();
    }

    private static boolean dead(LivingEntity entity) {
        return entity != null && (entity.isDeadOrDying() || entity.deathTime > 0 || entity.getHealth() <= 0.0F);
    }

    private void drawBillboardQuad(VertexConsumer consumer, Matrix4f matrix, Vec3 cameraPos,
                                   float x1, float y1, float z1,
                                   float x2, float y2, float z2,
                                   float halfThickness, int color1, int color2) {
        if (((color1 >> 24) & 0xFF) <= 0 && ((color2 >> 24) & 0xFF) <= 0) {
            return;
        }

        float ax = (float) (x1 - cameraPos.x);
        float ay = (float) (y1 - cameraPos.y);
        float az = (float) (z1 - cameraPos.z);

        float bx = (float) (x2 - cameraPos.x);
        float by = (float) (y2 - cameraPos.y);
        float bz = (float) (z2 - cameraPos.z);

        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;

        float midX = (ax + bx) * 0.5F;
        float midY = (ay + by) * 0.5F;
        float midZ = (az + bz) * 0.5F;

        float nx = dy * midZ - dz * midY;
        float ny = dz * midX - dx * midZ;
        float nz = dx * midY - dy * midX;

        float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1.0E-6F) {
            nx = 0.0F;
            ny = halfThickness;
            nz = 0.0F;
        } else {
            float inv = halfThickness / nLen;
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }

        consumer.addVertex(matrix, ax - nx, ay - ny, az - nz).setColor(color1);
        consumer.addVertex(matrix, ax + nx, ay + ny, az + nz).setColor(color1);
        consumer.addVertex(matrix, bx + nx, by + ny, bz + nz).setColor(color2);
        consumer.addVertex(matrix, bx - nx, by - ny, bz - nz).setColor(color2);
    }

    private static int replaceAlpha(int color, int alpha) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private static int blendColor(int first, int second, float factor) {
        float f = Mth.clamp(factor, 0.0F, 1.0F);
        int r1 = (first >> 16) & 0xFF, g1 = (first >> 8) & 0xFF, b1 = first & 0xFF;
        int r2 = (second >> 16) & 0xFF, g2 = (second >> 8) & 0xFF, b2 = second & 0xFF;

        int r = (int) (r1 + (r2 - r1) * f);
        int g = (int) (g1 + (g2 - g1) * f);
        int b = (int) (b1 + (b2 - b1) * f);
        int a = (first >> 24) & 0xFF;

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static final class Strand {
        long spawnTime;
        long lifetimeMs;
        double baseAngle;
        double angleSpan;
        double yStartNorm;
        double yEndNorm;
        double radiusMult;
        double rotSpeed;
        final Vec3[] jitter = new Vec3[16];
    }

    private static final class LineSegment {
        final Vec3 start;
        final Vec3 end;
        final int color1;
        final int color2;
        final float halfThickness;

        LineSegment(Vec3 start, Vec3 end, int color1, int color2, float halfThickness) {
            this.start = start;
            this.end = end;
            this.color1 = color1;
            this.color2 = color2;
            this.halfThickness = halfThickness;
        }
    }
}
