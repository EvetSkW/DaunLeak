package daunleak.base.utils.render;

import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayDeque;

public final class TargetOrbsRenderer {

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/particles/glow.png");

    private static final int MAX_ORBS = 16;
    private static final int TRAIL_LENGTH = 10;

    @SuppressWarnings("unchecked")
    private final ArrayDeque<Vec3d>[] orbTrails = new ArrayDeque[MAX_ORBS];
    @SuppressWarnings("unchecked")
    private final ArrayDeque<Vec3d>[] soulTrails = new ArrayDeque[MAX_ORBS];
    private boolean orbTrailsInit = false;

    private long lastOrbSampleTime = 0L;
    private long lastSoulSampleTime = 0L;
    private long lastTimeMs = 0L;
    private double stableTimeSec = 0.0D;

    private final Animation appear = new Animation();
    private LivingEntity lastTarget;
    private Vec3d lastTargetPos;
    private float lastTargetHeight = 1.8F;

    public TargetOrbsRenderer() {
        initTrails();
    }

    private void initTrails() {
        if (!orbTrailsInit) {
            for (int i = 0; i < MAX_ORBS; i++) {
                orbTrails[i] = new ArrayDeque<>();
                soulTrails[i] = new ArrayDeque<>();
            }
            orbTrailsInit = true;
        }
    }

    public void reset() {
        for (int i = 0; i < MAX_ORBS; i++) {
            if (orbTrails[i] != null) {
                orbTrails[i].clear();
            }
            if (soulTrails[i] != null) {
                soulTrails[i].clear();
            }
        }
        lastOrbSampleTime = 0L;
        lastSoulSampleTime = 0L;
        lastTimeMs = 0L;
        stableTimeSec = 0.0D;
        lastTarget = null;
        lastTargetPos = null;
        appear.run(0.0D, 0.0D, Easings.EXPO_OUT);
    }

    public void render(EventRender3D event, LivingEntity target, float alphaProgress,
                       VertexConsumerProvider.Immediate immediate,
                       int numOrbs, float baseSizePx, float radiusConst, float speed,
                       boolean saturation, boolean colorOnHit, int hitColor, String colorMode, int customColor) {
        if (mc.world == null || mc.player == null) {
            reset();
            return;
        }

        initTrails();

        boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
        if (hasTarget) {
            lastTarget = target;
            lastTargetPos = target.getLerpedPos(event.getTickDelta());
            lastTargetHeight = target.getHeight();
        }

        float partialTicks = event.getTickDelta();
        LivingEntity renderTarget = hasTarget ? target : lastTarget;
        Vec3d vec;
        float height;
        if (renderTarget != null && renderTarget.isAlive()) {
            vec = renderTarget.getLerpedPos(partialTicks);
            height = renderTarget.getHeight();
            lastTargetPos = vec;
            lastTargetHeight = height;
        } else if (lastTargetPos != null) {
            vec = lastTargetPos;
            height = lastTargetHeight;
        } else {
            return;
        }

        float aPC = alphaProgress;
        if (aPC <= 0.001f) {
            return;
        }

        long currentMs = System.currentTimeMillis();
        if (lastTimeMs == 0L) {
            lastTimeMs = currentMs;
        }
        double deltaSec = MathHelper.clamp((currentMs - lastTimeMs) / 1000.0D, 0.0D, 0.1D);
        lastTimeMs = currentMs;
        stableTimeSec += deltaSec * Math.max(0.1F, speed);

        double bx = vec.x;
        double by = vec.y;
        double bz = vec.z;

        final float upperPosition = Math.max(0.4f, height);
        final float lowerPosition = 0.2F;
        final int orbsCount = MathHelper.clamp(numOrbs, 1, MAX_ORBS);
        final int trailLength = TRAIL_LENGTH;
        final int trailPointsMax = trailLength;

        final float headScale = 1.6f;
        final float tailScale = 1f;
        final float sizeEasePow = 1.1f;
        final float alphaEasePow = 0.5f;

        double rotPhase = stableTimeSec * 0.7D;
        double vertPhase = stableTimeSec * 0.7D;

        float hurtPC = 0.0F;
        if (colorOnHit && renderTarget != null && renderTarget.hurtTime > 0) {
            hurtPC = (float) Math.sin((double) renderTarget.hurtTime * (Math.PI / 20.0D));
        }

        int baseCol = resolveColor(colorMode, customColor);
        int redCol = hitColor;

        float radius = radiusConst;
        double angleStep = 360.0D / orbsCount;

        for (int k = 0; k < orbsCount; k++) {
            for (int j = 0; j < trailLength; j++) {
                float kf = (float) j / (float) trailLength;
                float s = kf * kf * (3f - 2f * kf);
                float ease = 1f - s;

                final double segPhaseSec = 0.035D;
                final double tj = (rotPhase - j * segPhaseSec) % 1.0D;
                final double tvj = vertPhase - j * segPhaseSec;
                final double cyc = (Math.sin(2.0D * Math.PI * tvj) + 1.0D) * 0.5D;

                float dynRadius = radius * (0.85f + 0.15f * ease);
                final double baseAngleRad = Math.toRadians(k * angleStep + tj * 360.0D);
                double offX = Math.cos(baseAngleRad) * dynRadius;
                double offZ = Math.sin(baseAngleRad) * dynRadius;
                double offY = lowerPosition + (upperPosition - lowerPosition) * cyc;

                double px = bx + offX;
                double py = by + offY;
                double pz = bz + offZ;

                if (j == 0) {
                    if (currentMs - lastOrbSampleTime >= 20) {
                        pushOrbPoint(k, px, py, pz, trailPointsMax);
                        if (k == orbsCount - 1) {
                            lastOrbSampleTime = currentMs;
                        }
                    }
                }
            }
            radius *= -1.0f;
        }

        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
        MatrixStack matrices = event.getMatrixStack();

        RenderLayer bloomLayer = RotationProcess.ROMB_ESP.apply(BLOOM_TEXTURE);
        VertexConsumer consumer = immediate.getBuffer(bloomLayer);

        for (int k = 0; k < orbsCount; k++) {
            ArrayDeque<Vec3d> q = orbTrails[k];
            if (q == null || q.isEmpty()) continue;

            int idx = 0;
            int qSize = q.size();
            for (Vec3d p : q) {
                float inv = 1f - (float) idx / Math.max(1, qSize - 1);
                float noise = 0.9f + 0.1f * (float) Math.sin(idx * 18.9898 + k * 28.233);
                float sizeScale = tailScale + (headScale - tailScale) * (float) Math.pow(inv, sizeEasePow);
                float dynSize = baseSizePx * 0.35f * sizeScale;

                int finalAlpha = MathHelper.clamp((int) (255f * aPC * Math.pow(inv, alphaEasePow) * noise), 0, 255);
                int mixed = ColorUtil.overCol(ColorUtil.multAlpha(baseCol, aPC), ColorUtil.multAlpha(redCol, aPC), hurtPC);
                int color = ColorUtil.replAlpha(mixed, finalAlpha);
                int haloCol = ColorUtil.replAlpha(mixed, (int) (finalAlpha * 0.45f));

                double relX = p.x - cameraPos.x;
                double relY = p.y - cameraPos.y;
                double relZ = p.z - cameraPos.z;

                drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize * 1.3f, haloCol);
                drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize, color);

                if (saturation) {
                    drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize, color);
                }

                if (++idx >= trailPointsMax) break;
            }
        }

        immediate.draw(bloomLayer);
    }

    private void pushOrbPoint(int index, double x, double y, double z, int maxPoints) {
        if (index < 0 || index >= MAX_ORBS) return;
        ArrayDeque<Vec3d> q = orbTrails[index];
        if (q == null) {
            q = new ArrayDeque<>();
            orbTrails[index] = q;
        }
        q.addFirst(new Vec3d(x, y, z));
        while (q.size() > maxPoints) {
            q.removeLast();
        }
    }

    private void pushSoulPoint(int index, double x, double y, double z, int maxPoints) {
        if (index < 0 || index >= MAX_ORBS) return;
        ArrayDeque<Vec3d> q = soulTrails[index];
        if (q == null) {
            q = new ArrayDeque<>();
            soulTrails[index] = q;
        }
        q.addFirst(new Vec3d(x, y, z));
        while (q.size() > maxPoints) {
            q.removeLast();
        }
    }

    public void renderSouls(EventRender3D event, LivingEntity target, float alphaProgress,
                            VertexConsumerProvider.Immediate immediate,
                            int numOrbs, float baseSizePx, float radiusConst, float speed,
                            boolean saturation, boolean colorOnHit, int hitColor, String colorMode, int customColor) {
        if (mc.world == null || mc.player == null) {
            reset();
            return;
        }

        initTrails();

        boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
        if (hasTarget) {
            lastTarget = target;
            lastTargetPos = target.getLerpedPos(event.getTickDelta());
            lastTargetHeight = target.getHeight();
        }

        float partialTicks = event.getTickDelta();
        LivingEntity renderTarget = hasTarget ? target : lastTarget;
        Vec3d vec;
        float height;
        if (renderTarget != null && renderTarget.isAlive()) {
            vec = renderTarget.getLerpedPos(partialTicks);
            height = renderTarget.getHeight();
            lastTargetPos = vec;
            lastTargetHeight = height;
        } else if (lastTargetPos != null) {
            vec = lastTargetPos;
            height = lastTargetHeight;
        } else {
            return;
        }

        float aPC = alphaProgress;
        if (aPC <= 0.001f) {
            return;
        }

        long currentMs = System.currentTimeMillis();
        if (lastTimeMs == 0L) {
            lastTimeMs = currentMs;
        }
        double deltaSec = MathHelper.clamp((currentMs - lastTimeMs) / 1000.0D, 0.0D, 0.1D);
        lastTimeMs = currentMs;
        stableTimeSec += deltaSec * Math.max(0.1F, speed);

        double bx = vec.x;
        double by = vec.y;
        double bz = vec.z;

        final float targetHeight = Math.max(0.6f, height);
        final int soulsCount = 3;
        final int trailLength = 16;

        float hurtPC = 0.0F;
        if (colorOnHit && renderTarget != null && renderTarget.hurtTime > 0) {
            hurtPC = (float) Math.sin((double) renderTarget.hurtTime * (Math.PI / 20.0D));
        }

        float targetWidth = renderTarget != null ? renderTarget.getWidth() : 0.6F;

        float bodyRadius = (targetWidth * 0.9F + 0.25F) * (radiusConst / 0.35F);

        double t = stableTimeSec;
        double[] soulX = new double[soulsCount];
        double[] soulY = new double[soulsCount];
        double[] soulZ = new double[soulsCount];

        for (int k = 0; k < soulsCount; k++) {
            double kAngle = k * (2.0D * Math.PI / soulsCount);
            double kOffset1 = k * 2.399963D;
            double kOffset2 = k * 4.188790D;
            double kOffset3 = k * 1.570796D;

            double wanderAngle = Math.sin(t * 0.95D + kOffset1) * 0.38D + Math.cos(t * 0.55D + kOffset2) * 0.22D;
            double orbitAngle = t * 1.5D + kAngle + wanderAngle;

            double radNoise = 0.80D
                    + 0.18D * Math.sin(t * 1.25D + kOffset2)
                    + 0.10D * Math.cos(t * 0.75D + kOffset1);
            double curRadius = bodyRadius * Math.max(0.45D, radNoise);

            double normHeight = 0.50D
                    + 0.38D * Math.sin(t * 1.15D + kAngle + Math.sin(t * 0.6D + kOffset1) * 0.25D)
                    + 0.10D * Math.cos(t * 1.9D + kOffset3);
            normHeight = MathHelper.clamp(normHeight, 0.05D, 1.05D);
            double baseY = by + 0.08D + (targetHeight * 0.95D) * normHeight;

            double flutterX = bodyRadius * 0.15D * (Math.sin(t * 2.7D + kOffset1) + Math.cos(t * 3.9D + kOffset2));
            double flutterZ = bodyRadius * 0.15D * (Math.cos(t * 2.5D + kOffset2) + Math.sin(t * 4.3D + kOffset3));
            double flutterY = targetHeight * 0.08D * Math.sin(t * 3.1D + kOffset1);

            soulX[k] = bx + Math.cos(orbitAngle) * curRadius + flutterX;
            soulZ[k] = bz + Math.sin(orbitAngle) * curRadius + flutterZ;
            soulY[k] = baseY + flutterY;
        }

        double minDistance = Math.max(0.40D, bodyRadius * 0.60D);
        for (int iter = 0; iter < 2; iter++) {
            for (int a = 0; a < soulsCount; a++) {
                for (int b = a + 1; b < soulsCount; b++) {
                    double dx = soulX[a] - soulX[b];
                    double dy = soulY[a] - soulY[b];
                    double dz = soulZ[a] - soulZ[b];
                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq < minDistance * minDistance && distSq > 1e-6) {
                        double dist = Math.sqrt(distSq);
                        double delta = (minDistance - dist) * 0.5D;
                        double nx = dx / dist;
                        double ny = dy / dist;
                        double nz = dz / dist;
                        soulX[a] += nx * delta;
                        soulY[a] += ny * delta;
                        soulZ[a] += nz * delta;
                        soulX[b] -= nx * delta;
                        soulY[b] -= ny * delta;
                        soulZ[b] -= nz * delta;
                    }
                }
            }
        }

        for (int k = 0; k < soulsCount; k++) {
            if (currentMs - lastSoulSampleTime >= 16) {
                pushSoulPoint(k, soulX[k], soulY[k], soulZ[k], trailLength);
                if (k == soulsCount - 1) {
                    lastSoulSampleTime = currentMs;
                }
            }
        }

        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
        MatrixStack matrices = event.getMatrixStack();

        RenderLayer bloomLayer = RotationProcess.ROMB_ESP.apply(BLOOM_TEXTURE);
        VertexConsumer consumer = immediate.getBuffer(bloomLayer);

        final float headScale = 1.9f;
        final float tailScale = 0.5f;

        for (int k = 0; k < soulsCount; k++) {
            ArrayDeque<Vec3d> q = soulTrails[k];
            if (q == null || q.isEmpty()) continue;

            int idx = 0;
            int qSize = q.size();
            int baseCol = resolveColor(colorMode, customColor, k * 120);

            for (Vec3d p : q) {
                float inv = 1f - (float) idx / Math.max(1, qSize - 1);
                float ease = (float) Math.pow(inv, 0.7);
                float sizeScale = tailScale + (headScale - tailScale) * ease;
                float dynSize = baseSizePx * 0.38f * sizeScale;

                int finalAlpha = MathHelper.clamp((int) (255f * aPC * ease), 0, 255);
                int mixed = ColorUtil.overCol(ColorUtil.multAlpha(baseCol, aPC), ColorUtil.multAlpha(hitColor, aPC), hurtPC);
                int color = ColorUtil.replAlpha(mixed, finalAlpha);
                int haloCol = ColorUtil.replAlpha(mixed, (int) (finalAlpha * 0.40f));
                int coreCol = ColorUtil.replAlpha(0xFFFFFFFF, (int) (finalAlpha * 0.85f * (idx == 0 ? 1.0f : ease)));

                double relX = p.x - cameraPos.x;
                double relY = p.y - cameraPos.y;
                double relZ = p.z - cameraPos.z;

                drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize * 1.4f, haloCol);

                drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize, color);

                if (idx <= 2) {
                    float coreSize = dynSize * (idx == 0 ? 0.65f : 0.45f);
                    drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, coreSize, coreCol);
                }

                if (saturation) {
                    drawBillboard(consumer, matrices, cameraRotation, relX, relY, relZ, dynSize * 1.1f, color);
                }

                if (++idx >= trailLength) break;
            }
        }

        immediate.draw(bloomLayer);
    }

    private void drawBillboard(VertexConsumer consumer, MatrixStack matrices,
                               Quaternionf cameraRotation,
                               double x, double y, double z,
                               float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(cameraRotation);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        consumer.vertex(matrix, -size, -size, 0.0F)
                .color(color)
                .texture(0.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);

        consumer.vertex(matrix, size, -size, 0.0F)
                .color(color)
                .texture(1.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);

        consumer.vertex(matrix, size, size, 0.0F)
                .color(color)
                .texture(1.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);

        consumer.vertex(matrix, -size, size, 0.0F)
                .color(color)
                .texture(0.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);

        matrices.pop();
    }

    private int resolveColor(String mode, int customColor) {
        return resolveColor(mode, customColor, 0);
    }

    private int resolveColor(String mode, int customColor, int index) {
        int color;
        if ("Кастомный".equalsIgnoreCase(mode) || "Кастом".equalsIgnoreCase(mode) || "Custom".equalsIgnoreCase(mode)) {
            color = ColorUtil.fade(10, index, customColor, ColorUtil.multBright(customColor, 0.75F));
        } else if ("Градиент".equalsIgnoreCase(mode)) {
            color = ColorUtil.fade(index);
        } else if ("Радуга".equalsIgnoreCase(mode)) {
            color = ColorUtil.rainbow(3000, index, 1.0f, 1.0f, 1.0f);
        } else {
            color = ColorUtil.getClientColor1(index);
        }
        if (((color >> 24) & 0xFF) == 0) {
            color |= 0xFF000000;
        }
        return color;
    }
}
