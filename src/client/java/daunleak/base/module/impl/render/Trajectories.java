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
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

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

    private final ByteBufferBuilder allocator = new ByteBufferBuilder(1 << 17);
    private final Map<Integer, SmoothedState> smoothed = new LinkedHashMap<>();
    private final List<SmoothedState> renderStates = new ArrayList<>();

    @Override
    protected void onDisable() {
        smoothed.clear();
        renderStates.clear();
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.player == null || mc.level == null) {
            return;
        }

        float partial = e.getTickDelta();
        updateSmoothedPredictions(partial);
        if (renderStates.isEmpty()) {
            return;
        }

        PoseStack stack = e.getMatrixStack();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f matrix = stack.last().pose();

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(allocator);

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

        immediate.endBatch();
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
            Vec3 screen = Projection.worldSpaceToScreenSpace(state.impact.add(0, 0.25, 0));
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
        ItemStack main = mc.player.getMainHandItem();
        ItemStack off = mc.player.getOffhandItem();

        if (items.getValue("Жемчуг эндера")) {
            if (main.is(Items.ENDER_PEARL)) {
                pushRaw(HELD_KEY, simulateThrow(main, partial, 1.5, 0.03, false));
            } else if (off.is(Items.ENDER_PEARL)) {
                pushRaw(HELD_KEY, simulateThrow(off, partial, 1.5, 0.03, true));
            }
        }

        if (items.getValue("Стрелы")) {
            if (mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.BOW) {
                float pull = BowItem.getPowerForTime(mc.player.getTicksUsingItem());
                if (pull >= 0.1f) {
                    boolean offHand = mc.player.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND;
                    pushRaw(HELD_KEY, simulateThrow(new ItemStack(Items.ARROW), partial, pull * 3.0, 0.05, offHand));
                }
            } else {
                ItemStack crossbow = null;
                boolean crossbowOffHand = false;
                if (main.is(Items.CROSSBOW)) {
                    crossbow = main;
                } else if (off.is(Items.CROSSBOW)) {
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
                && mc.player.getUseItem().getItem() == Items.TRIDENT) {
            int useTime = mc.player.getTicksUsingItem();
            if (useTime > 0) {
                float force = Math.min(useTime / 10f, 1.0f);
                if (force < 0.1f) {
                    force = 0.1f;
                }
                boolean offHand = mc.player.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND;
                pushRaw(HELD_KEY, simulateThrow(new ItemStack(Items.TRIDENT), partial, 2.5 * force, 0.05, offHand));
            }
        }
    }

    private ItemStack getCrossbowProjectile(ItemStack crossbow) {
        ChargedProjectiles charged = crossbow.get(DataComponents.CHARGED_PROJECTILES);
        if (charged != null) {
            return charged.itemCopies().findFirst().orElse(new ItemStack(Items.ARROW));
        }
        return new ItemStack(Items.ARROW);
    }

    private void collectFlying(float partial) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity.getDeltaMovement().lengthSqr() < 0.0004) {
                continue;
            }

            double gravity;
            ItemStack icon;
            if (entity instanceof ThrownEnderpearl) {
                if (!items.getValue("Жемчуг эндера")) continue;
                gravity = 0.03;
                icon = new ItemStack(Items.ENDER_PEARL);
            } else if (entity instanceof ThrownTrident trident) {
                if (!items.getValue("Трезубец")) continue;
                if (trident.onGround() || trident.isNoPhysics()) continue;
                gravity = 0.05;
                icon = new ItemStack(Items.TRIDENT);
            } else if (entity instanceof Arrow || entity instanceof AbstractArrow) {
                if (!items.getValue("Стрелы")) continue;
                if (entity instanceof Arrow arrow && arrow.onGround()) continue;
                gravity = 0.05;
                icon = new ItemStack(Items.ARROW);
            } else {
                continue;
            }

            Vec3 pos = entity.getPosition(partial);
            Vec3 vel = entity.getDeltaMovement();
            Entity owner = entity instanceof Projectile projectile ? projectile.getOwner() : null;

            pushRaw(entity.getId(), simulate(pos, vel, gravity, entity, owner, icon));
        }
    }

    private Prediction simulateThrow(ItemStack icon, float partial, double speed, double gravity, boolean offHand) {
        float yaw = mc.player.getViewYRot(partial);
        float pitch = mc.player.getViewXRot(partial);

        double dx = -Mth.sin(yaw * Mth.DEG_TO_RAD) * Mth.cos(pitch * Mth.DEG_TO_RAD);
        double dy = -Mth.sin(pitch * Mth.DEG_TO_RAD);
        double dz = Mth.cos(yaw * Mth.DEG_TO_RAD) * Mth.cos(pitch * Mth.DEG_TO_RAD);

        Vec3 velocity = new Vec3(dx, dy, dz).normalize().scale(speed);
        Vec3 playerVel = mc.player.getDeltaMovement();
        velocity = velocity.add(playerVel.x, mc.player.onGround() ? 0 : playerVel.y, playerVel.z);

        Vec3 lerped = mc.player.getPosition(partial);
        double eyeY = lerped.y + mc.player.getEyeHeight();
        Vec3 start = new Vec3(lerped.x, eyeY, lerped.z)
                .add(new Vec3(dx, dy, dz).normalize().scale(0.2));

        Prediction prediction = simulate(start, velocity, gravity, mc.player, mc.player, icon);
        if (prediction == null) {
            return null;
        }

        Vec3 forward = new Vec3(dx, dy, dz).normalize();
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        if (offHand) {
            right = right.scale(-1);
        }
        Vec3 handOffset = right.scale(0.65).add(0, -0.45, 0).add(forward.scale(0.3));

        List<Vec3> points = prediction.points;
        int blend = Math.min(10, points.size());
        for (int i = 0; i < blend; i++) {
            float w = (1f - (float) i / blend);
            w *= w;
            points.set(i, points.get(i).add(handOffset.scale(w)));
        }

        return prediction;
    }

    private Prediction simulate(Vec3 pos, Vec3 vel, double gravity, Entity ignore, Entity owner, ItemStack icon) {
        List<Vec3> points = new ArrayList<>(128);
        points.add(pos);

        double step = 0.25;
        double drag = Math.pow(0.99, step);
        double stepGravity = gravity * step;

        for (int tick = 0; tick < MAX_STEPS; tick++) {
            for (int sub = 0; sub < 4; sub++) {
                Vec3 next = pos.add(vel.scale(step));

                HitResult blockHit = mc.level.clip(new ClipContext(
                        pos, next,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        ignore));

                Vec3 segmentEnd = blockHit.getType() == HitResult.Type.BLOCK
                        ? ((BlockHitResult) blockHit).getLocation()
                        : next;

                Entity hitEntity = null;
                Vec3 entityImpact = null;
                double closest = Double.MAX_VALUE;
                AABB sweep = new AABB(pos, segmentEnd).inflate(0.25);

                for (Entity ent : mc.level.getEntities(ignore, sweep,
                        other -> other instanceof LivingEntity && other.isAlive()
                                && other != owner && !other.isSpectator())) {
                    Vec3 clip = ent.getBoundingBox().inflate(0.25).clip(pos, segmentEnd).orElse(null);
                    if (clip == null) continue;
                    double dist = clip.distanceToSqr(pos);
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
                vel = vel.scale(drag).subtract(0, stepGravity, 0);

                if (pos.y < mc.level.getMinY() - 16) {
                    return null;
                }
            }
        }

        return null;
    }

    private static List<Vec3> densify(List<Vec3> points) {
        if (points.size() < 2) {
            return points;
        }
        List<Vec3> out = new ArrayList<>(points.size() * 2);
        out.add(points.getFirst());
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            out.add(a.lerp(b, 0.33));
            out.add(a.lerp(b, 0.66));
            out.add(b);
        }
        return out;
    }

    private static final class RibbonData {
        Vec3[] rel;
        Vec3[] side;
        float[] alpha;
        float[] halfW;
        int cr, cg, cb;
    }

    private RibbonData buildRibbon(SmoothedState state, Vec3 cam) {
        List<Vec3> points = state.points;

        int start = 0;
        while (points.size() - start > 2 && points.get(start).distanceToSqr(cam) < 0.16) start++;

        int n = points.size() - start;
        if (n < 2) return null;

        boolean livingHit = state.hitEntity instanceof LivingEntity;
        int baseColor = livingHit ? ColorUtil.getColor(255, 64, 64, 255) : ColorUtil.fade(1);

        RibbonData data = new RibbonData();
        data.cr = channel(baseColor, 16);
        data.cg = channel(baseColor, 8);
        data.cb = channel(baseColor, 0);
        data.rel = new Vec3[n];
        data.side = new Vec3[n];
        data.alpha = new float[n];
        data.halfW = new float[n];

        double tanHalfFov = Math.tan(Math.toRadians(mc.options.fov().get().floatValue()) / 2.0);
        double pxToWorld = 2.0 * tanHalfFov / Math.max(1, mc.getWindow().getHeight());
        float widthPx = lineWidth.getValue();

        for (int i = 0; i < n; i++) data.rel[i] = points.get(start + i).subtract(cam);

        double dist = 0;
        Vec3 prevSide = new Vec3(0, 1, 0);
        for (int i = 0; i < n; i++) {
            Vec3 tangent = data.rel[Math.min(i + 1, n - 1)].subtract(data.rel[Math.max(i - 1, 0)]);
            Vec3 s = tangent.cross(data.rel[i]);
            if (s.lengthSqr() < 1.0e-8) s = prevSide; else s = s.normalize();
            data.side[i] = prevSide = s;

            data.halfW[i] = (float) (0.5 * widthPx * data.rel[i].length() * pxToWorld);

            if (i > 0) dist += points.get(start + i).distanceTo(points.get(start + i - 1));
            data.alpha[i] = (float) Mth.clamp((dist - 0.10) / 0.55, 0.0, 1.0);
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

            Vec3 c1 = d.rel[i], c2 = d.rel[i + 1];
            Vec3 o1 = d.side[i].scale(d.halfW[i]), o2 = d.side[i + 1].scale(d.halfW[i + 1]);
            Vec3 i1 = o1.scale(0.7), i2 = o2.scale(0.7);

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

            Vec3 c1 = d.rel[i], c2 = d.rel[i + 1];
            Vec3 o1 = d.side[i].scale(d.halfW[i] * 3.0f), o2 = d.side[i + 1].scale(d.halfW[i + 1] * 3.0f);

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

    private static void vtx(VertexConsumer buf, Matrix4f m, Vec3 v, int r, int g, int b, int a) {
        buf.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor(r, g, b, a);
    }

    public static final RenderPipeline LIGHTNING_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/trajectories_lightning"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderType LIGHTNING_LAYER = RenderType.create(
            "trajectories_lightning",
            RenderSetup.builder(LIGHTNING_PIPELINE)
                    .sortOnUpload()
                    .createRenderSetup()
    );

    private static final Identifier BLOOM_TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/particles/glow.png");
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

    private static List<Vec3> resampleByArcLength(List<Vec3> points, int start, double maxSegmentLength) {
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
        List<Vec3> resampled = new ArrayList<>(count + 1);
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
            t = Mth.clamp(t, 0.0, 1.0);
            Vec3 p0 = points.get(start + segmentIdx);
            Vec3 p1 = points.get(start + segmentIdx + 1);
            resampled.add(p0.lerp(p1, t));
        }

        resampled.add(points.getLast());
        return resampled;
    }

    private static List<Vec3> generateDynamicLightning(List<Vec3> points, Vec3 cam, long seed, double maxDisplacement, double totalLength, long nowMs) {
        List<Vec3> result = new ArrayList<>(points);
        result = subdivideDynamic(result, cam, seed, maxDisplacement, totalLength, 1.0, nowMs);
        result = subdivideDynamic(result, cam, seed + 77193L, maxDisplacement * 0.45, totalLength, 0.55, nowMs);
        return result;
    }

    private static List<Vec3> subdivideDynamic(List<Vec3> points, Vec3 cam, long seed, double maxDisplacement, double totalLength, double scale, long nowMs) {
        int size = points.size();
        if (size < 2) {
            return points;
        }

        List<Vec3> out = new ArrayList<>(size * 2);
        out.add(points.getFirst());

        long jitterTick = (nowMs / 42L);
        double currentDist = 0.0;

        for (int i = 0; i < size - 1; i++) {
            Vec3 p0 = points.get(i);
            Vec3 p1 = points.get(i + 1);
            Vec3 mid = p0.lerp(p1, 0.5);

            Vec3 segment = p1.subtract(p0);
            double segLen = segment.length();
            currentDist += segLen * 0.5;

            if (segLen > 0.12) {
                Vec3 dir = segment.normalize();
                Vec3 toCam = mid.subtract(cam);
                Vec3 normal1 = dir.cross(toCam);
                if (normal1.lengthSqr() < 1.0e-6) {
                    normal1 = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0));
                    if (normal1.lengthSqr() < 1.0e-6) {
                        normal1 = new Vec3(1, 0, 0);
                    } else {
                        normal1 = normal1.normalize();
                    }
                } else {
                    normal1 = normal1.normalize();
                }

                Vec3 normal2 = dir.cross(normal1).normalize();

                float prog = totalLength > 0 ? (float) (currentDist / totalLength) : 0.5f;
                float env = (float) Math.sin(prog * Math.PI);
                float fadeStart = (float) Mth.clamp(currentDist / 0.8, 0.0, 1.0);
                float fadeEnd = (float) Mth.clamp((totalLength - currentDist) / 0.8, 0.0, 1.0);
                env = env * fadeStart * fadeEnd;

                double distCam = mid.distanceTo(cam);
                float distScale = (float) Mth.clamp(1.0 - (distCam - 15.0) / 65.0, 0.25, 1.0);

                long segSeed = seed + (long) i * 19349663L + jitterTick * 77193L;
                double randVal1 = pseudoRandom(segSeed);
                double randVal2 = pseudoRandom(segSeed + 31109L);

                double wave = Math.sin(currentDist * 2.5 - nowMs * 0.007 + seed * 0.05);
                double wave2 = Math.cos(currentDist * 2.0 - nowMs * 0.005 + seed * 0.03);

                double disp1 = (randVal1 * 0.72 + wave * 0.28);
                double disp2 = (randVal2 * 0.65 + wave2 * 0.25);

                double amount = maxDisplacement * (double) env * (double) distScale * scale;
                Vec3 offset = normal1.scale(disp1 * amount).add(normal2.scale(disp2 * amount * 0.75));
                mid = mid.add(offset);
            }

            currentDist += segLen * 0.5;
            out.add(mid);
            out.add(p1);
        }

        return out;
    }

    private void renderLightningTrajectories(MultiBufferSource.BufferSource immediate, PoseStack matrices, Matrix4f matrix, Vec3 cam) {
        this.lightningLineList.clear();
        this.lightningBloomSprites.clear();

        long nowMs = System.currentTimeMillis();
        float userWidth = Math.max(0.5F, lineWidth.getValue());
        float glowHalfThick = 0.022F * userWidth;
        float coreHalfThick = 0.008F * userWidth;

        for (SmoothedState state : renderStates) {
            List<Vec3> points = state.points;
            int start = 0;
            while (points.size() - start > 2 && points.get(start).distanceToSqr(cam) < 0.16) {
                start++;
            }

            if (points.size() - start < 2) {
                continue;
            }

            List<Vec3> resampled = resampleByArcLength(points, start, 1.4);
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
            List<Vec3> bolt1 = generateDynamicLightning(resampled, cam, baseSeed, 0.30, totalLen, nowMs);
            addBoltLinesAndNodes(bolt1, livingHit, baseHitColor, totalLen, glowHalfThick, coreHalfThick, userWidth, nowMs, 1.0f);

            // Secondary companion twisting bolt
            List<Vec3> bolt2 = generateDynamicLightning(resampled, cam, baseSeed + 49271L, 0.22, totalLen, nowMs);
            addBoltLinesAndNodes(bolt2, livingHit, baseHitColor, totalLen, glowHalfThick * 0.85f, coreHalfThick * 0.85f, userWidth, nowMs, 0.8f);

            // Extra third micro filament for long shots
            if (totalLen > 5.0) {
                List<Vec3> bolt3 = generateDynamicLightning(resampled, cam, baseSeed + 99182L, 0.16, totalLen, nowMs);
                addBoltLinesAndNodes(bolt3, livingHit, baseHitColor, totalLen, glowHalfThick * 0.65f, coreHalfThick * 0.65f, userWidth, nowMs, 0.6f);
            }

            // Branch forks
            long branchTick = nowMs / 80L;
            for (int i = 2; i < bolt1.size() - 2; i += 3) {
                Vec3 pt = bolt1.get(i);
                if (pt.distanceTo(cam) >= 45.0) {
                    continue;
                }

                long branchSeed = baseSeed + (long) i * 19349663L + branchTick * 31109L;
                if (pseudoRandom(branchSeed + 777L) <= 0.15) {
                    continue;
                }

                Vec3 fwd = bolt1.get(i + 1).subtract(bolt1.get(i - 1));
                if (fwd.lengthSqr() <= 1.0e-6) {
                    continue;
                }
                fwd = fwd.normalize();

                Vec3 toCam = pt.subtract(cam);
                Vec3 branchSide = fwd.cross(toCam);
                if (branchSide.lengthSqr() <= 1.0e-6) {
                    continue;
                }
                branchSide = branchSide.normalize();

                double sideSign = (i % 2 == 0) ? 1.0 : -1.0;
                double branchRand = pseudoRandom(branchSeed + 555L) * 0.3;
                Vec3 branchDir = fwd.scale(0.4).add(branchSide.scale(sideSign * (0.8 + branchRand))).normalize();

                Vec3 pMid = pt.add(branchDir.scale(0.35));
                Vec3 pEnd = pt.add(branchDir.scale(0.75)).add(fwd.scale(0.2));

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
            immediate.endBatch(LIGHTNING_LAYER);
        }

        if (!this.lightningBloomSprites.isEmpty()) {
            RenderType bloomLayer = RotationProcess.ROMB_ESP.apply(BLOOM_TEXTURE);
            VertexConsumer bloomConsumer = immediate.getBuffer(bloomLayer);
            Quaternionf cameraRotation = mc.gameRenderer.mainCamera().rotation();

            for (Sprite sprite : this.lightningBloomSprites) {
                double relX = sprite.pos.x - cam.x;
                double relY = sprite.pos.y - cam.y;
                double relZ = sprite.pos.z - cam.z;

                drawGlowBillboard(bloomConsumer, matrices, cameraRotation,
                        relX, relY, relZ, sprite.scale, sprite.color);
            }
            immediate.endBatch(bloomLayer);
        }
    }

    private void addBoltLinesAndNodes(List<Vec3> points, boolean livingHit, int baseHitColor,
                                     double totalLen, float glowThick, float coreThick, float userWidth,
                                     long nowMs, float intensity) {
        int n = points.size();
        if (n < 2) return;

        double curDist = 0.0;
        for (int i = 0; i < n - 1; i++) {
            Vec3 p1 = points.get(i);
            Vec3 p2 = points.get(i + 1);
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

    private static void drawBillboardQuad(VertexConsumer consumer, Matrix4f matrix, Vec3 cameraPos,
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

        consumer.addVertex(matrix, ax - nx, ay - ny, az - nz).setColor(color);
        consumer.addVertex(matrix, ax + nx, ay + ny, az + nz).setColor(color);
        consumer.addVertex(matrix, bx + nx, by + ny, bz + nz).setColor(color);
        consumer.addVertex(matrix, bx - nx, by - ny, bz - nz).setColor(color);
    }

    private static void drawGlowBillboard(VertexConsumer consumer, PoseStack matrices,
                                          Quaternionf cameraRotation,
                                          double x, double y, double z,
                                          float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        matrices.pushPose();
        matrices.translate(x, y, z);
        matrices.rotate(cameraRotation);
        Matrix4f matrix = matrices.last().pose();

        consumer.addVertex(matrix, -size, -size, 0.0F)
                .setColor(color)
                .setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0.0F, 0.0F, 1.0F);

        consumer.addVertex(matrix, size, -size, 0.0F)
                .setColor(color)
                .setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0.0F, 0.0F, 1.0F);

        consumer.addVertex(matrix, size, size, 0.0F)
                .setColor(color)
                .setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0.0F, 0.0F, 1.0F);

        consumer.addVertex(matrix, -size, size, 0.0F)
                .setColor(color)
                .setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0.0F, 0.0F, 1.0F);

        matrices.popPose();
    }

    private static int replaceAlpha(int color, int alpha) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private static final class Sprite {
        final Vec3 pos;
        final float scale;
        final int color;

        Sprite(Vec3 pos, float scale, int color) {
            this.pos = pos;
            this.scale = scale;
            this.color = color;
        }
    }

    private static final class LineSegment {
        final Vec3 start;
        final Vec3 end;
        final int color;
        final float halfThickness;

        LineSegment(Vec3 start, Vec3 end, int color, float halfThickness) {
            this.start = start;
            this.end = end;
            this.color = color;
            this.halfThickness = halfThickness;
        }
    }

    private void renderChainTrajectories(MultiBufferSource.BufferSource immediate, Matrix4f matrix, Vec3 cam) {
        VertexConsumer buf = immediate.getBuffer(CHAIN_LAYER);

        for (SmoothedState state : renderStates) {
            List<Vec3> points = state.points;
            int start = 0;
            while (points.size() - start > 2 && points.get(start).distanceToSqr(cam) < 0.16) {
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

            Vec3[] rel = new Vec3[n];
            Vec3[] side = new Vec3[n];
            float[] uCoord = new float[n];
            float[] alpha = new float[n];

            for (int i = 0; i < n; i++) {
                rel[i] = points.get(start + i).subtract(cam);
            }

            double totalDist = 0.0;
            Vec3 prevSide = new Vec3(0, 1, 0);

            for (int i = 0; i < n; i++) {
                if (i > 0) {
                    totalDist += points.get(start + i).distanceTo(points.get(start + i - 1));
                }
                uCoord[i] = (float) (totalDist / textureRepeatLength);
                alpha[i] = (float) Mth.clamp((totalDist - 0.10) / 0.45, 0.0, 1.0);

                Vec3 tangent = rel[Math.min(i + 1, n - 1)].subtract(rel[Math.max(i - 1, 0)]);
                Vec3 s = tangent.cross(rel[i]);
                if (s.lengthSqr() < 1.0e-8) {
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

                Vec3 c1 = rel[i];
                Vec3 c2 = rel[i + 1];
                Vec3 o1 = side[i].scale(halfWidth);
                Vec3 o2 = side[i + 1].scale(halfWidth);

                float u1 = uCoord[i];
                float u2 = uCoord[i + 1];

                vtxTex(buf, matrix, c1.subtract(o1), cr, cg, cb, a1, u1, 1.0f);
                vtxTex(buf, matrix, c2.subtract(o2), cr, cg, cb, a2, u2, 1.0f);
                vtxTex(buf, matrix, c2.add(o2), cr, cg, cb, a2, u2, 0.0f);
                vtxTex(buf, matrix, c1.add(o1), cr, cg, cb, a1, u1, 0.0f);
            }
        }
    }

    private static void vtxTex(VertexConsumer buf, Matrix4f m, Vec3 v, int r, int g, int b, int a, float u, float val) {
        buf.addVertex(m, (float) v.x, (float) v.y, (float) v.z)
                .setColor(r, g, b, a)
                .setUv(u, val)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(0, 0, 1);
    }

    private void drawLandingMarkerFill(VertexConsumer fill, Matrix4f matrix, Vec3 cam, SmoothedState state) {

    }

    private void drawLandingMarkerLines(VertexConsumer lines, Matrix4f matrix, Vec3 cam, SmoothedState state) {
        float radius = indicatorSize.getValue();
        if (radius <= 0.01f) {
            return;
        }

        Vec3 impact = state.impact;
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
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
    }

    private static int channel(int color, int shift) {
        return (color >> shift) & 0xFF;
    }

    private static int alphaOf(int color) {
        int a = (color >> 24) & 0xFF;
        return a == 0 ? 255 : a;
    }

    private static boolean isCrossbowCharged(ItemStack stack) {
        ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
        return charged != null && !charged.isEmpty();
    }

    private record Prediction(List<Vec3> points, Vec3 impact, int ticks, Entity hitEntity, ItemStack icon) {
    }

    private static final class SmoothedState {
        int id;
        List<Vec3> points = new ArrayList<>();
        Vec3 impact = Vec3.ZERO;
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

    private static final RenderPipeline LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "trajectories_line"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderPipeline FILL_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "trajectories_fill"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType LINE_LAYER = RenderType.create(
            "trajectories_line",
            RenderSetup.builder(LINE_PIPELINE).createRenderSetup()
    );

    private static final RenderType FILL_LAYER = RenderType.create(
            "trajectories_fill",
            RenderSetup.builder(FILL_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline RIBBON_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "trajectories_ribbon"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderType RIBBON_LAYER = RenderType.create(
            "trajectories_ribbon",
            RenderSetup.builder(RIBBON_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline GLOW_RIBBON_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "trajectories_glow_ribbon"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType GLOW_RIBBON_LAYER = RenderType.create(
            "trajectories_glow_ribbon",
            RenderSetup.builder(GLOW_RIBBON_PIPELINE).createRenderSetup()
    );

    private static final RenderPipeline CHAIN_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "trajectories_chain"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderType CHAIN_LAYER = RenderType.create(
            "trajectories_chain",
            RenderSetup.builder(CHAIN_PIPELINE)
                    .withTexture("Sampler0", Identifier.fromNamespaceAndPath("client", "textures/visuals/chain.png"))
                    .sortOnUpload()
                    .createRenderSetup()
    );
}
