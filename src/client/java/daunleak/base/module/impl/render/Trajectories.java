package daunleak.base.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@ModuleInfo(
        name = "Trajectories",
        desc = "Траектория полёта бросаемых снарядов",
        category = Category.RENDER
)
public class Trajectories extends Module {

    private static final int MAX_STEPS = 200;

    public final MultiBooleanSetting items = new MultiBooleanSetting(this, "Предметы",
            BooleanSetting.of("Жемчуг эндера", true),
            BooleanSetting.of("Стрелы", true),
            BooleanSetting.of("Трезубец", true));

    public final ModeSetting mode = new ModeSetting(this, "Вид", "Обычный", "Молния", "Цепи");

    public final BooleanSetting fromHand = new BooleanSetting(this, "Из рук", true);
    public final BooleanSetting flying = new BooleanSetting(this, "Летящие снаряды", true);
    public final BooleanSetting showLine = new BooleanSetting(this, "Линия траектории", true);
    public final BooleanSetting glow = new BooleanSetting(this, "Свечение линии", false)
            .setVisible(() -> showLine.getValue() && mode.is("Обычный"));
    public final BooleanSetting showIcon = new BooleanSetting(this, "Иконка предмета", true);
    public final BooleanSetting showTime = new BooleanSetting(this, "Время до падения", true);
    public final SliderSetting lineWidth = new SliderSetting(this, "Толщина линии", 2f, 1f, 5f, 0.5f)
            .setVisible(() -> showLine.getValue());

    public final SliderSetting indicatorSize = new SliderSetting(this, "Размер метки", 0.5f, 0.1f, 2f, 0.1f);

    private static final int HELD_KEY = 0;

    private final BufferAllocator allocator = new BufferAllocator(1 << 17);
    private final Map<Integer, SmoothedState> smoothed = new LinkedHashMap<>();
    private final List<SmoothedState> renderStates = new ArrayList<>();

    @Override
    protected void onDisable() {
        smoothed.clear();
        renderStates.clear();
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        float partial = e.getTickDelta();
        updateSmoothedPredictions(partial);
        if (renderStates.isEmpty()) {
            return;
        }

        MatrixStack stack = e.getMatrixStack();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f matrix = stack.peek().getPositionMatrix();

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

        if (showLine.getValue()) {
            if (mode.is("Обычный")) {
                List<RibbonData> ribbons = new ArrayList<>(renderStates.size());
                for (SmoothedState state : renderStates) {
                    RibbonData data = buildRibbon(state, cam);
                    if (data != null) ribbons.add(data);
                }

                if (glow.getValue()) {
                    VertexConsumer glowBuf = immediate.getBuffer(GLOW_RIBBON_LAYER);
                    for (RibbonData data : ribbons) {
                        emitGlowRibbon(glowBuf, matrix, data);
                    }
                }

                VertexConsumer ribbonBuf = immediate.getBuffer(RIBBON_LAYER);
                for (RibbonData data : ribbons) {
                    emitRibbon(ribbonBuf, matrix, data);
                }
            } else if (mode.is("Молния")) {
                renderLightningTrajectories(immediate, stack, matrix, cam);
            } else if (mode.is("Цепи")) {
                renderChainTrajectories(immediate, matrix, cam);
            }
        }

        VertexConsumer fill = immediate.getBuffer(FILL_LAYER);
        for (SmoothedState state : renderStates) {
            drawLandingMarkerFill(fill, matrix, cam, state);
        }

        VertexConsumer lines = immediate.getBuffer(LINE_LAYER);
        for (SmoothedState state : renderStates) {
            drawLandingMarkerLines(lines, matrix, cam, state);
        }

        immediate.draw();
    }

    @EventHandler
    public void onDisplay(EventDisplay e) {
        if (mc.player == null || renderStates.isEmpty()) {
            return;
        }

        if (!showIcon.getValue() && !showTime.getValue()) {
            return;
        }

        for (SmoothedState state : renderStates) {
            Vec3d screen = Projection.worldSpaceToScreenSpace(state.impact.add(0, 0.25, 0));
            if (screen.z <= 0 || screen.z >= 1) {
                continue;
            }

            float centerX = (float) screen.x;
            float centerY = (float) screen.y;

            boolean hasIcon = showIcon.getValue() && !state.icon.isEmpty();
            boolean hasTime = showTime.getValue();

            String timeText = String.format(Locale.ROOT, "%.1fs", state.ticks / 20f);
            float fontSize = 7f;
            float textWidth = hasTime ? Fonts.gt_regular.getWidth(timeText, fontSize) : 0f;

            float paddingH = 4f;
            float paddingV = 3f;
            float gap = 4f;
            float iconSize = 12f;

            float contentWidth = 0f;
            if (hasIcon) contentWidth += iconSize;
            if (hasIcon && hasTime) contentWidth += gap;
            if (hasTime) contentWidth += textWidth;

            float badgeWidth = contentWidth + paddingH * 2;
            float badgeHeight = Math.max(iconSize, hasTime ? fontSize + 2 : 0) + paddingV * 2;

            float badgeX = centerX - badgeWidth / 2f;
            float badgeY = centerY - badgeHeight / 2f;

            RenderUtil.Render2D.rect(badgeX, badgeY, badgeWidth, badgeHeight, ColorUtil.getColor(11, 11, 11, 140), 4);

            float currX = badgeX + paddingH;

            if (hasIcon) {
                float iconY = badgeY + (badgeHeight - iconSize) / 2f;
                ItemRender.drawItemWithContext(
                        e.getDrawContext(),
                        state.icon,
                        currX,
                        iconY,
                        iconSize / 16f,
                        1f
                );
                currX += iconSize + gap;
            }

            if (hasTime) {
                float textY = badgeY + (badgeHeight - fontSize) / 2f - 0.5f;
                Fonts.gt_regular.draw(timeText, currX, textY, fontSize, ColorUtil.getColor(255));
            }
        }
    }

    private void updateSmoothedPredictions(float partial) {
        for (SmoothedState state : smoothed.values()) {
            state.active = false;
        }

        if (fromHand.getValue()) {
            collectFromHand(partial);
        }

        if (flying.getValue()) {
            collectFlying(partial);
        }

        smoothed.entrySet().removeIf(entry -> !entry.getValue().active);

        renderStates.clear();
        renderStates.addAll(smoothed.values());
    }

    private void pushRaw(int key, Prediction raw) {
        if (raw == null) {
            return;
        }

        SmoothedState state = smoothed.get(key);
        if (state == null) {
            state = SmoothedState.from(raw, key);
            smoothed.put(key, state);
        } else {
            state.updateInstant(raw, key);
        }
        state.active = true;
    }

    private void collectFromHand(float partial) {
        ItemStack main = mc.player.getMainHandStack();
        ItemStack off = mc.player.getOffHandStack();

        if (items.getValue("Жемчуг эндера")) {
            if (main.isOf(Items.ENDER_PEARL)) {
                pushRaw(HELD_KEY, simulateThrow(main, partial, 1.5, 0.03, false));
            } else if (off.isOf(Items.ENDER_PEARL)) {
                pushRaw(HELD_KEY, simulateThrow(off, partial, 1.5, 0.03, true));
            }
        }

        if (items.getValue("Стрелы")) {
            if (mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.BOW) {
                float pull = BowItem.getPullProgress(mc.player.getItemUseTime());
                if (pull >= 0.1f) {
                    boolean offHand = mc.player.getActiveHand() == net.minecraft.util.Hand.OFF_HAND;
                    pushRaw(HELD_KEY, simulateThrow(new ItemStack(Items.ARROW), partial, pull * 3.0, 0.05, offHand));
                }
            } else {
                ItemStack crossbow = null;
                boolean crossbowOffHand = false;
                if (main.isOf(Items.CROSSBOW)) {
                    crossbow = main;
                } else if (off.isOf(Items.CROSSBOW)) {
                    crossbow = off;
                    crossbowOffHand = true;
                }

                if (crossbow != null && isCrossbowCharged(crossbow)) {
                    pushRaw(HELD_KEY, simulateThrow(getCrossbowProjectile(crossbow), partial, 3.15, 0.05, crossbowOffHand));
                }
            }
        }

        if (items.getValue("Трезубец")
                && mc.player.isUsingItem()
                && mc.player.getActiveItem().getItem() == Items.TRIDENT) {
            int useTime = mc.player.getItemUseTime();
            if (useTime > 0) {
                float force = Math.min(useTime / 10f, 1.0f);
                if (force < 0.1f) {
                    force = 0.1f;
                }
                boolean offHand = mc.player.getActiveHand() == net.minecraft.util.Hand.OFF_HAND;
                pushRaw(HELD_KEY, simulateThrow(new ItemStack(Items.TRIDENT), partial, 2.5 * force, 0.05, offHand));
            }
        }
    }

    private ItemStack getCrossbowProjectile(ItemStack crossbow) {
        ChargedProjectilesComponent charged = crossbow.get(DataComponentTypes.CHARGED_PROJECTILES);
        if (charged != null && !charged.getProjectiles().isEmpty()) {
            return charged.getProjectiles().getFirst();
        }
        return new ItemStack(Items.ARROW);
    }

    private void collectFlying(float partial) {
        for (Entity entity : mc.world.getEntities()) {
            if (entity.getVelocity().lengthSquared() < 0.0004) {
                continue;
            }

            double gravity;
            ItemStack icon;
            if (entity instanceof EnderPearlEntity) {
                if (!items.getValue("Жемчуг эндера")) continue;
                gravity = 0.03;
                icon = new ItemStack(Items.ENDER_PEARL);
            } else if (entity instanceof TridentEntity trident) {
                if (!items.getValue("Трезубец")) continue;
                if (trident.isOnGround() || trident.isNoClip()) continue;
                gravity = 0.05;
                icon = new ItemStack(Items.TRIDENT);
            } else if (entity instanceof ArrowEntity || entity instanceof PersistentProjectileEntity) {
                if (!items.getValue("Стрелы")) continue;
                if (entity instanceof ArrowEntity arrow && arrow.isOnGround()) continue;
                gravity = 0.05;
                icon = new ItemStack(Items.ARROW);
            } else {
                continue;
            }

            Vec3d pos = entity.getLerpedPos(partial);
            Vec3d vel = entity.getVelocity();
            Entity owner = entity instanceof ProjectileEntity projectile ? projectile.getOwner() : null;

            pushRaw(entity.getId(), simulate(pos, vel, gravity, entity, owner, icon));
        }
    }

    private Prediction simulateThrow(ItemStack icon, float partial, double speed, double gravity, boolean offHand) {
        float yaw = mc.player.getYaw(partial);
        float pitch = mc.player.getPitch(partial);

        double dx = -MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE) * MathHelper.cos(pitch * MathHelper.RADIANS_PER_DEGREE);
        double dy = -MathHelper.sin(pitch * MathHelper.RADIANS_PER_DEGREE);
        double dz = MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE) * MathHelper.cos(pitch * MathHelper.RADIANS_PER_DEGREE);

        Vec3d velocity = new Vec3d(dx, dy, dz).normalize().multiply(speed);
        Vec3d playerVel = mc.player.getVelocity();
        velocity = velocity.add(playerVel.x, mc.player.isOnGround() ? 0 : playerVel.y, playerVel.z);

        Vec3d lerped = mc.player.getLerpedPos(partial);
        double eyeY = lerped.y + mc.player.getStandingEyeHeight();
        Vec3d start = new Vec3d(lerped.x, eyeY, lerped.z)
                .add(new Vec3d(dx, dy, dz).normalize().multiply(0.2));

        Prediction prediction = simulate(start, velocity, gravity, mc.player, mc.player, icon);
        if (prediction == null) {
            return null;
        }

        Vec3d forward = new Vec3d(dx, dy, dz).normalize();
        Vec3d right = Vec3d.fromPolar(0, yaw + 90);
        if (offHand) {
            right = right.multiply(-1);
        }
        Vec3d handOffset = right.multiply(0.65).add(0, -0.45, 0).add(forward.multiply(0.3));

        List<Vec3d> points = prediction.points;
        int blend = Math.min(10, points.size());
        for (int i = 0; i < blend; i++) {
            float w = (1f - (float) i / blend);
            w *= w;
            points.set(i, points.get(i).add(handOffset.multiply(w)));
        }

        return prediction;
    }

    private Prediction simulate(Vec3d pos, Vec3d vel, double gravity, Entity ignore, Entity owner, ItemStack icon) {
        List<Vec3d> points = new ArrayList<>(128);
        points.add(pos);

        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = gravity * step;

        for (int tick = 0; tick < MAX_STEPS; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3d next = pos.add(vel.multiply(step));

                HitResult blockHit = mc.world.raycast(new RaycastContext(
                        pos, next,
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,
                        ignore));

                Vec3d segmentEnd = blockHit.getType() == HitResult.Type.BLOCK
                        ? ((BlockHitResult) blockHit).getPos()
                        : next;

                Entity hitEntity = null;
                Vec3d entityImpact = null;
                double closest = Double.MAX_VALUE;
                Box sweep = new Box(pos, segmentEnd).expand(0.25);

                for (Entity ent : mc.world.getOtherEntities(ignore, sweep,
                        other -> other instanceof LivingEntity && other.isAlive()
                                && other != owner && !other.isSpectator())) {
                    Vec3d clip = ent.getBoundingBox().expand(0.25).raycast(pos, segmentEnd).orElse(null);
                    if (clip == null) continue;
                    double dist = clip.squaredDistanceTo(pos);
                    if (dist < closest) {
                        closest = dist;
                        hitEntity = ent;
                        entityImpact = clip;
                    }
                }

                if (hitEntity != null) {
                    points.add(entityImpact);
                    return new Prediction(densify(points), entityImpact, tick + 1, hitEntity, icon);
                }

                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    points.add(segmentEnd);
                    return new Prediction(densify(points), segmentEnd, tick + 1, null, icon);
                }

                points.add(next);
                pos = next;
                vel = vel.multiply(drag).subtract(0, stepGravity, 0);

                if (pos.y < mc.world.getBottomY() - 16) {
                    return null;
                }
            }
        }

        return null;
    }

    private static List<Vec3d> densify(List<Vec3d> points) {
        if (points.size() < 2) {
            return points;
        }
        List<Vec3d> out = new ArrayList<>(points.size() * 2);
        out.add(points.getFirst());
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3d a = points.get(i);
            Vec3d b = points.get(i + 1);
            out.add(a.lerp(b, 0.33));
            out.add(a.lerp(b, 0.66));
            out.add(b);
        }
        return out;
    }

    private static final class RibbonData {
        Vec3d[] rel;
        Vec3d[] side;
        float[] alpha;
        float[] halfW;
        int cr, cg, cb;
    }

    private RibbonData buildRibbon(SmoothedState state, Vec3d cam) {
        List<Vec3d> points = state.points;

        int start = 0;
        while (points.size() - start > 2 && points.get(start).squaredDistanceTo(cam) < 0.16) start++;

        int n = points.size() - start;
        if (n < 2) return null;

        boolean livingHit = state.hitEntity instanceof LivingEntity;
        int baseColor = livingHit ? ColorUtil.getColor(255, 64, 64, 255) : ColorUtil.fade(1);

        RibbonData data = new RibbonData();
        data.cr = channel(baseColor, 16);
        data.cg = channel(baseColor, 8);
        data.cb = channel(baseColor, 0);
        data.rel = new Vec3d[n];
        data.side = new Vec3d[n];
        data.alpha = new float[n];
        data.halfW = new float[n];

        double tanHalfFov = Math.tan(Math.toRadians(mc.options.getFov().getValue().floatValue()) / 2.0);
        double pxToWorld = 2.0 * tanHalfFov / Math.max(1, mc.getWindow().getFramebufferHeight());
        float widthPx = lineWidth.getValue();

        for (int i = 0; i < n; i++) data.rel[i] = points.get(start + i).subtract(cam);

        double dist = 0;
        Vec3d prevSide = new Vec3d(0, 1, 0);
        for (int i = 0; i < n; i++) {
            Vec3d tangent = data.rel[Math.min(i + 1, n - 1)].subtract(data.rel[Math.max(i - 1, 0)]);
            Vec3d s = tangent.crossProduct(data.rel[i]);
            if (s.lengthSquared() < 1.0e-8) s = prevSide; else s = s.normalize();
            data.side[i] = prevSide = s;

            data.halfW[i] = (float) (0.5 * widthPx * data.rel[i].length() * pxToWorld);

            if (i > 0) dist += points.get(start + i).distanceTo(points.get(start + i - 1));
            data.alpha[i] = (float) MathHelper.clamp((dist - 0.10) / 0.55, 0.0, 1.0);
        }

        return data;
    }

    private static void emitRibbon(VertexConsumer buf, Matrix4f m, RibbonData d) {
        int n = d.rel.length;
        for (int i = 0; i < n - 1; i++) {
            int a1 = (int) (d.alpha[i] * 255);
            int a2 = (int) (d.alpha[i + 1] * 255);
            if (a1 <= 0 && a2 <= 0) continue;

            float t1 = i / (float) (n - 1);
            float t2 = (i + 1) / (float) (n - 1);
            int r1 = lighten(d.cr, t1), g1 = lighten(d.cg, t1), b1 = lighten(d.cb, t1);
            int r2 = lighten(d.cr, t2), g2 = lighten(d.cg, t2), b2 = lighten(d.cb, t2);

            Vec3d c1 = d.rel[i], c2 = d.rel[i + 1];
            Vec3d o1 = d.side[i].multiply(d.halfW[i]), o2 = d.side[i + 1].multiply(d.halfW[i + 1]);
            Vec3d i1 = o1.multiply(0.7), i2 = o2.multiply(0.7);

            vtx(buf, m, c1.subtract(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.subtract(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.add(i2), r2, g2, b2, a2);
            vtx(buf, m, c1.add(i1), r1, g1, b1, a1);

            vtx(buf, m, c1.add(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.add(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.add(o2), r2, g2, b2, 0);
            vtx(buf, m, c1.add(o1), r1, g1, b1, 0);

            vtx(buf, m, c1.subtract(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.subtract(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.subtract(o2), r2, g2, b2, 0);
            vtx(buf, m, c1.subtract(o1), r1, g1, b1, 0);
        }
    }

    private static void emitGlowRibbon(VertexConsumer buf, Matrix4f m, RibbonData d) {
        int n = d.rel.length;
        for (int i = 0; i < n - 1; i++) {
            int a1 = (int) (d.alpha[i] * 0.30f * 255);
            int a2 = (int) (d.alpha[i + 1] * 0.30f * 255);
            if (a1 <= 0 && a2 <= 0) continue;

            Vec3d c1 = d.rel[i], c2 = d.rel[i + 1];
            Vec3d o1 = d.side[i].multiply(d.halfW[i] * 3.0f), o2 = d.side[i + 1].multiply(d.halfW[i + 1] * 3.0f);

            vtx(buf, m, c1, d.cr, d.cg, d.cb, a1);
            vtx(buf, m, c2, d.cr, d.cg, d.cb, a2);
            vtx(buf, m, c2.add(o2), d.cr, d.cg, d.cb, 0);
            vtx(buf, m, c1.add(o1), d.cr, d.cg, d.cb, 0);

            vtx(buf, m, c1, d.cr, d.cg, d.cb, a1);
            vtx(buf, m, c2, d.cr, d.cg, d.cb, a2);
            vtx(buf, m, c2.subtract(o2), d.cr, d.cg, d.cb, 0);
            vtx(buf, m, c1.subtract(o1), d.cr, d.cg, d.cb, 0);
        }
    }

    private static int lighten(int c, float t) {
        return c + (int) ((255 - c) * 0.45f * t);
    }

    private static void vtx(VertexConsumer buf, Matrix4f m, Vec3d v, int r, int g, int b, int a) {
        buf.vertex(m, (float) v.x, (float) v.y, (float) v.z).color(r, g, b, a);
    }

    public static final RenderPipeline LIGHTNING_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/trajectories_lightning"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderLayer LIGHTNING_LAYER = RenderLayer.of(
            "trajectories_lightning",
            RenderSetup.builder(LIGHTNING_PIPELINE)
                    .translucent()
                    .expectedBufferSize(1 << 16)
                    .build()
    );

    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final int WHITE = 0xFFFFFFFF;

    private final List<Sprite> lightningBloomSprites = new ArrayList<>();
    private final List<LineSegment> lightningLineList = new ArrayList<>();

    private static double pseudoRandom(long seed) {
        seed ^= (seed >>> 30);
        seed *= -4658895280553007687L;
        seed ^= (seed >>> 27);
        seed *= -7723592293110705685L;
        seed ^= (seed >>> 31);
        return ((seed & 0xFFFFFFFL) / 268435455.0) * 2.0 - 1.0;
    }

    private static List<Vec3d> resampleByArcLength(List<Vec3d> points, int start, double maxSegmentLength) {
        int size = points.size();
        if (size - start < 2) {
            return points.subList(start, size);
        }

        double totalDist = 0;
        double[] cumDist = new double[size - start];
        for (int i = 1; i < size - start; i++) {
            totalDist += points.get(start + i).distanceTo(points.get(start + i - 1));
            cumDist[i] = totalDist;
        }

        if (totalDist < 0.3) {
            return points.subList(start, size);
        }

        int count = Math.max(2, (int) Math.round(totalDist / maxSegmentLength));
        List<Vec3d> resampled = new ArrayList<>(count + 1);
        resampled.add(points.get(start));

        int segmentIdx = 0;
        for (int i = 1; i < count; i++) {
            double targetDist = (double) i * totalDist / (double) count;
            while (segmentIdx < cumDist.length - 2 && cumDist[segmentIdx + 1] < targetDist) {
                segmentIdx++;
            }
            double d0 = cumDist[segmentIdx];
            double d1 = cumDist[segmentIdx + 1];
            double span = d1 - d0;
            double t = span > 1.0e-6 ? (targetDist - d0) / span : 0.0;
            t = MathHelper.clamp(t, 0.0, 1.0);
            Vec3d p0 = points.get(start + segmentIdx);
            Vec3d p1 = points.get(start + segmentIdx + 1);
            resampled.add(p0.lerp(p1, t));
        }

        resampled.add(points.getLast());
        return resampled;
    }

    private static List<Vec3d> generateDynamicLightning(List<Vec3d> points, Vec3d cam, long seed, double maxDisplacement, double totalLength, long nowMs) {
        List<Vec3d> result = new ArrayList<>(points);
        result = subdivideDynamic(result, cam, seed, maxDisplacement, totalLength, 1.0, nowMs);
        result = subdivideDynamic(result, cam, seed + 77193L, maxDisplacement * 0.45, totalLength, 0.55, nowMs);
        return result;
    }

    private static List<Vec3d> subdivideDynamic(List<Vec3d> points, Vec3d cam, long seed, double maxDisplacement, double totalLength, double scale, long nowMs) {
        int size = points.size();
        if (size < 2) {
            return points;
        }

        List<Vec3d> out = new ArrayList<>(size * 2);
        out.add(points.getFirst());

        long jitterTick = (nowMs / 42L);
        double currentDist = 0.0;

        for (int i = 0; i < size - 1; i++) {
            Vec3d p0 = points.get(i);
            Vec3d p1 = points.get(i + 1);
            Vec3d mid = p0.lerp(p1, 0.5);

            Vec3d segment = p1.subtract(p0);
            double segLen = segment.length();
            currentDist += segLen * 0.5;

            if (segLen > 0.12) {
                Vec3d dir = segment.normalize();
                Vec3d toCam = mid.subtract(cam);
                Vec3d normal1 = dir.crossProduct(toCam);
                if (normal1.lengthSquared() < 1.0e-6) {
                    normal1 = dir.crossProduct(Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0));
                    if (normal1.lengthSquared() < 1.0e-6) {
                        normal1 = new Vec3d(1, 0, 0);
                    } else {
                        normal1 = normal1.normalize();
                    }
                } else {
                    normal1 = normal1.normalize();
                }

                Vec3d normal2 = dir.crossProduct(normal1).normalize();

                float prog = totalLength > 0 ? (float) (currentDist / totalLength) : 0.5f;
                float env = (float) Math.sin(prog * Math.PI);
                float fadeStart = (float) MathHelper.clamp(currentDist / 0.8, 0.0, 1.0);
                float fadeEnd = (float) MathHelper.clamp((totalLength - currentDist) / 0.8, 0.0, 1.0);
                env = env * fadeStart * fadeEnd;

                double distCam = mid.distanceTo(cam);
                float distScale = (float) MathHelper.clamp(1.0 - (distCam - 15.0) / 65.0, 0.25, 1.0);

                long segSeed = seed + (long) i * 19349663L + jitterTick * 77193L;
                double randVal1 = pseudoRandom(segSeed);
                double randVal2 = pseudoRandom(segSeed + 31109L);

                double wave = Math.sin(currentDist * 2.5 - nowMs * 0.007 + seed * 0.05);
                double wave2 = Math.cos(currentDist * 2.0 - nowMs * 0.005 + seed * 0.03);

                double disp1 = (randVal1 * 0.72 + wave * 0.28);
                double disp2 = (randVal2 * 0.65 + wave2 * 0.25);

                double amount = maxDisplacement * (double) env * (double) distScale * scale;
                Vec3d offset = normal1.multiply(disp1 * amount).add(normal2.multiply(disp2 * amount * 0.75));
                mid = mid.add(offset);
            }

            currentDist += segLen * 0.5;
            out.add(mid);
            out.add(p1);
        }

        return out;
    }

    private void renderLightningTrajectories(VertexConsumerProvider.Immediate immediate, MatrixStack matrices, Matrix4f matrix, Vec3d cam) {
        this.lightningLineList.clear();
        this.lightningBloomSprites.clear();

        long nowMs = System.currentTimeMillis();
        float userWidth = Math.max(0.5F, lineWidth.getValue());
        float glowHalfThick = 0.022F * userWidth;
        float coreHalfThick = 0.008F * userWidth;

        for (SmoothedState state : renderStates) {
            List<Vec3d> points = state.points;
            int start = 0;
            while (points.size() - start > 2 && points.get(start).squaredDistanceTo(cam) < 0.16) {
                start++;
            }

            if (points.size() - start < 2) {
                continue;
            }

            List<Vec3d> resampled = resampleByArcLength(points, start, 1.4);
            if (resampled.size() < 2) {
                continue;
            }

            double totalLen = 0.0;
            for (int i = 1; i < resampled.size(); i++) {
                totalLen += resampled.get(i).distanceTo(resampled.get(i - 1));
            }

            long baseSeed = (long) state.id * 73856093L + 133742L;
            boolean livingHit = state.hitEntity instanceof LivingEntity;
            int baseHitColor = ColorUtil.getColor(255, 64, 64, 255);

            // Primary main bolt
            List<Vec3d> bolt1 = generateDynamicLightning(resampled, cam, baseSeed, 0.30, totalLen, nowMs);
            addBoltLinesAndNodes(bolt1, livingHit, baseHitColor, totalLen, glowHalfThick, coreHalfThick, userWidth, nowMs, 1.0f);

            // Secondary companion twisting bolt
            List<Vec3d> bolt2 = generateDynamicLightning(resampled, cam, baseSeed + 49271L, 0.22, totalLen, nowMs);
            addBoltLinesAndNodes(bolt2, livingHit, baseHitColor, totalLen, glowHalfThick * 0.85f, coreHalfThick * 0.85f, userWidth, nowMs, 0.8f);

            // Extra third micro filament for long shots
            if (totalLen > 5.0) {
                List<Vec3d> bolt3 = generateDynamicLightning(resampled, cam, baseSeed + 99182L, 0.16, totalLen, nowMs);
                addBoltLinesAndNodes(bolt3, livingHit, baseHitColor, totalLen, glowHalfThick * 0.65f, coreHalfThick * 0.65f, userWidth, nowMs, 0.6f);
            }

            // Branch forks
            long branchTick = nowMs / 80L;
            for (int i = 2; i < bolt1.size() - 2; i += 3) {
                Vec3d pt = bolt1.get(i);
                if (pt.distanceTo(cam) >= 45.0) {
                    continue;
                }

                long branchSeed = baseSeed + (long) i * 19349663L + branchTick * 31109L;
                if (pseudoRandom(branchSeed + 777L) <= 0.15) {
                    continue;
                }

                Vec3d fwd = bolt1.get(i + 1).subtract(bolt1.get(i - 1));
                if (fwd.lengthSquared() <= 1.0e-6) {
                    continue;
                }
                fwd = fwd.normalize();

                Vec3d toCam = pt.subtract(cam);
                Vec3d branchSide = fwd.crossProduct(toCam);
                if (branchSide.lengthSquared() <= 1.0e-6) {
                    continue;
                }
                branchSide = branchSide.normalize();

                double sideSign = (i % 2 == 0) ? 1.0 : -1.0;
                double branchRand = pseudoRandom(branchSeed + 555L) * 0.3;
                Vec3d branchDir = fwd.multiply(0.4).add(branchSide.multiply(sideSign * (0.8 + branchRand))).normalize();

                Vec3d pMid = pt.add(branchDir.multiply(0.35));
                Vec3d pEnd = pt.add(branchDir.multiply(0.75)).add(fwd.multiply(0.2));

                int branchCol = livingHit ? baseHitColor : ColorUtil.fade((int) (i * 20.0 + nowMs * 0.05));
                int bGlow = replaceAlpha(branchCol, 150);
                int bCore = replaceAlpha(WHITE, 200);

                this.lightningLineList.add(new LineSegment(pt, pMid, bGlow, glowHalfThick * 0.75F));
                this.lightningLineList.add(new LineSegment(pt, pMid, bCore, coreHalfThick * 0.75F));
                this.lightningLineList.add(new LineSegment(pMid, pEnd, replaceAlpha(bGlow, 80), glowHalfThick * 0.5F));
                this.lightningLineList.add(new LineSegment(pMid, pEnd, replaceAlpha(bCore, 100), coreHalfThick * 0.5F));

                this.lightningBloomSprites.add(new Sprite(pEnd, 0.10F * userWidth, replaceAlpha(branchCol, 120)));
            }
        }

        if (!this.lightningLineList.isEmpty()) {
            VertexConsumer consumer = immediate.getBuffer(LIGHTNING_LAYER);
            for (LineSegment line : this.lightningLineList) {
                drawBillboardQuad(consumer, matrix, cam,
                        (float) line.start.x, (float) line.start.y, (float) line.start.z,
                        (float) line.end.x, (float) line.end.y, (float) line.end.z,
                        line.halfThickness, line.color);
            }
            immediate.draw(LIGHTNING_LAYER);
        }

        if (!this.lightningBloomSprites.isEmpty()) {
            RenderLayer bloomLayer = RotationProcess.ROMB_ESP.apply(BLOOM_TEXTURE);
            VertexConsumer bloomConsumer = immediate.getBuffer(bloomLayer);
            Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();

            for (Sprite sprite : this.lightningBloomSprites) {
                double relX = sprite.pos.x - cam.x;
                double relY = sprite.pos.y - cam.y;
                double relZ = sprite.pos.z - cam.z;

                drawGlowBillboard(bloomConsumer, matrices, cameraRotation,
                        relX, relY, relZ, sprite.scale, sprite.color);
            }
            immediate.draw(bloomLayer);
        }
    }

    private void addBoltLinesAndNodes(List<Vec3d> points, boolean livingHit, int baseHitColor,
                                     double totalLen, float glowThick, float coreThick, float userWidth,
                                     long nowMs, float intensity) {
        int n = points.size();
        if (n < 2) return;

        double curDist = 0.0;
        for (int i = 0; i < n - 1; i++) {
            Vec3d p1 = points.get(i);
            Vec3d p2 = points.get(i + 1);
            curDist += p1.distanceTo(p2);

            float prog = totalLen > 0 ? (float) (curDist / totalLen) : 0.5F;
            int strandColor = livingHit ? baseHitColor : ColorUtil.fade((int) (curDist * 25.0 + nowMs * 0.05));

            int glowColor = replaceAlpha(strandColor, (int) (190 * intensity));
            int coreColor = replaceAlpha(WHITE, (int) (245 * intensity));

            this.lightningLineList.add(new LineSegment(p1, p2, glowColor, glowThick));
            this.lightningLineList.add(new LineSegment(p1, p2, coreColor, coreThick));

            if (i % 2 == 0) {
                float nodeScale = (0.13F + (i % 4 == 0 ? 0.04F : 0.0F)) * userWidth;
                int nodeColor = replaceAlpha(strandColor, (int) (160 * intensity));
                this.lightningBloomSprites.add(new Sprite(p1, nodeScale, nodeColor));
            }
        }
    }

    private static void drawBillboardQuad(VertexConsumer consumer, Matrix4f matrix, Vec3d cameraPos,
                                          float x1, float y1, float z1,
                                          float x2, float y2, float z2,
                                          float halfThickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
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

        consumer.vertex(matrix, ax - nx, ay - ny, az - nz).color(color);
        consumer.vertex(matrix, ax + nx, ay + ny, az + nz).color(color);
        consumer.vertex(matrix, bx + nx, by + ny, bz + nz).color(color);
        consumer.vertex(matrix, bx - nx, by - ny, bz - nz).color(color);
    }

    private static void drawGlowBillboard(VertexConsumer consumer, MatrixStack matrices,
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

    private static int replaceAlpha(int color, int alpha) {
        return (MathHelper.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private static final class Sprite {
        final Vec3d pos;
        final float scale;
        final int color;

        Sprite(Vec3d pos, float scale, int color) {
            this.pos = pos;
            this.scale = scale;
            this.color = color;
        }
    }

    private static final class LineSegment {
        final Vec3d start;
        final Vec3d end;
        final int color;
        final float halfThickness;

        LineSegment(Vec3d start, Vec3d end, int color, float halfThickness) {
            this.start = start;
            this.end = end;
            this.color = color;
            this.halfThickness = halfThickness;
        }
    }

    private void renderChainTrajectories(VertexConsumerProvider.Immediate immediate, Matrix4f matrix, Vec3d cam) {
        VertexConsumer buf = immediate.getBuffer(CHAIN_LAYER);

        for (SmoothedState state : renderStates) {
            List<Vec3d> points = state.points;
            int start = 0;
            while (points.size() - start > 2 && points.get(start).squaredDistanceTo(cam) < 0.16) {
                start++;
            }

            int n = points.size() - start;
            if (n < 2) continue;

            boolean livingHit = state.hitEntity instanceof LivingEntity;
            int baseColor = livingHit ? ColorUtil.getColor(255, 64, 64, 255) : ColorUtil.fade(1);
            int cr = channel(baseColor, 16);
            int cg = channel(baseColor, 8);
            int cb = channel(baseColor, 0);

            float userWidth = lineWidth.getValue();

            float halfWidth = 0.14f * (userWidth / 2.0f);
            float textureRepeatLength = 0.85f;

            Vec3d[] rel = new Vec3d[n];
            Vec3d[] side = new Vec3d[n];
            float[] uCoord = new float[n];
            float[] alpha = new float[n];

            for (int i = 0; i < n; i++) {
                rel[i] = points.get(start + i).subtract(cam);
            }

            double totalDist = 0.0;
            Vec3d prevSide = new Vec3d(0, 1, 0);

            for (int i = 0; i < n; i++) {
                if (i > 0) {
                    totalDist += points.get(start + i).distanceTo(points.get(start + i - 1));
                }
                uCoord[i] = (float) (totalDist / textureRepeatLength);
                alpha[i] = (float) MathHelper.clamp((totalDist - 0.10) / 0.45, 0.0, 1.0);

                Vec3d tangent = rel[Math.min(i + 1, n - 1)].subtract(rel[Math.max(i - 1, 0)]);
                Vec3d s = tangent.crossProduct(rel[i]);
                if (s.lengthSquared() < 1.0e-8) {
                    s = prevSide;
                } else {
                    s = s.normalize();
                }
                side[i] = prevSide = s;
            }

            for (int i = 0; i < n - 1; i++) {
                int a1 = (int) (alpha[i] * 255);
                int a2 = (int) (alpha[i + 1] * 255);
                if (a1 <= 0 && a2 <= 0) continue;

                Vec3d c1 = rel[i];
                Vec3d c2 = rel[i + 1];
                Vec3d o1 = side[i].multiply(halfWidth);
                Vec3d o2 = side[i + 1].multiply(halfWidth);

                float u1 = uCoord[i];
                float u2 = uCoord[i + 1];

                vtxTex(buf, matrix, c1.subtract(o1), cr, cg, cb, a1, u1, 1.0f);
                vtxTex(buf, matrix, c2.subtract(o2), cr, cg, cb, a2, u2, 1.0f);
                vtxTex(buf, matrix, c2.add(o2), cr, cg, cb, a2, u2, 0.0f);
                vtxTex(buf, matrix, c1.add(o1), cr, cg, cb, a1, u1, 0.0f);
            }
        }
    }

    private static void vtxTex(VertexConsumer buf, Matrix4f m, Vec3d v, int r, int g, int b, int a, float u, float val) {
        buf.vertex(m, (float) v.x, (float) v.y, (float) v.z)
                .color(r, g, b, a)
                .texture(u, val)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0, 0, 1);
    }

    private void drawLandingMarkerFill(VertexConsumer fill, Matrix4f matrix, Vec3d cam, SmoothedState state) {

    }

    private void drawLandingMarkerLines(VertexConsumer lines, Matrix4f matrix, Vec3d cam, SmoothedState state) {
        float radius = indicatorSize.getValue();
        if (radius <= 0.01f) {
            return;
        }

        Vec3d impact = state.impact;
        boolean livingHit = state.hitEntity instanceof LivingEntity;
        int baseColor = livingHit ? ColorUtil.getColor(255, 64, 64, 255) : ColorUtil.fade(1);

        float cx = (float) (impact.x - cam.x);
        float cy = (float) (impact.y - cam.y) + 0.02f;
        float cz = (float) (impact.z - cam.z);

        int xcr = channel(baseColor, 16);
        int xcg = channel(baseColor, 8);
        int xcb = channel(baseColor, 0);
        int xca = alphaOf(baseColor);

        float cross = Math.max(0.15f, radius * 0.5f);
        drawLine(lines, matrix, cx - cross, cy, cz, cx + cross, cy, cz, xcr, xcg, xcb, xca);
        drawLine(lines, matrix, cx, cy, cz - cross, cx, cy, cz + cross, xcr, xcg, xcb, xca);
    }

    private static void drawLine(VertexConsumer buffer, Matrix4f matrix,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 int r, int g, int b, int a) {
        buffer.vertex(matrix, x0, y0, z0).color(r, g, b, a);
        buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
    }

    private static int channel(int color, int shift) {
        return (color >> shift) & 0xFF;
    }

    private static int alphaOf(int color) {
        int a = (color >> 24) & 0xFF;
        return a == 0 ? 255 : a;
    }

    private static boolean isCrossbowCharged(ItemStack stack) {
        ChargedProjectilesComponent charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        return charged != null && !charged.isEmpty();
    }

    private record Prediction(List<Vec3d> points, Vec3d impact, int ticks, Entity hitEntity, ItemStack icon) {
    }

    private static final class SmoothedState {
        int id;
        List<Vec3d> points = new ArrayList<>();
        Vec3d impact = Vec3d.ZERO;
        int ticks;
        Entity hitEntity;
        ItemStack icon = ItemStack.EMPTY;
        boolean active;

        static SmoothedState from(Prediction raw, int id) {
            SmoothedState state = new SmoothedState();
            state.id = id;
            state.points = new ArrayList<>(raw.points());
            state.impact = raw.impact();
            state.ticks = raw.ticks();
            state.hitEntity = raw.hitEntity();
            state.icon = raw.icon().copy();
            return state;
        }

        void updateInstant(Prediction raw, int id) {
            this.id = id;
            points = new ArrayList<>(raw.points());
            impact = raw.impact();
            ticks = raw.ticks();
            hitEntity = raw.hitEntity();
            icon = raw.icon().copy();
        }
    }

    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "trajectories_line"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "trajectories_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer LINE_LAYER = RenderLayer.of(
            "trajectories_line",
            RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(1 << 14).build()
    );

    private static final RenderLayer FILL_LAYER = RenderLayer.of(
            "trajectories_fill",
            RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(1 << 12).build()
    );

    private static final RenderPipeline RIBBON_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "trajectories_ribbon"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer RIBBON_LAYER = RenderLayer.of(
            "trajectories_ribbon",
            RenderSetup.builder(RIBBON_PIPELINE).expectedBufferSize(1 << 15).build()
    );

    private static final RenderPipeline GLOW_RIBBON_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "trajectories_glow_ribbon"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer GLOW_RIBBON_LAYER = RenderLayer.of(
            "trajectories_glow_ribbon",
            RenderSetup.builder(GLOW_RIBBON_PIPELINE).expectedBufferSize(1 << 15).build()
    );

    private static final RenderPipeline CHAIN_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "trajectories_chain"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer CHAIN_LAYER = RenderLayer.of(
            "trajectories_chain",
            RenderSetup.builder(CHAIN_PIPELINE)
                    .texture("Sampler0", Identifier.of("client", "textures/visuals/chain.png"))
                    .translucent()
                    .expectedBufferSize(1 << 16)
                    .build()
    );
}
