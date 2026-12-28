package daunleak.base.module.impl.combat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ModuleInfo(
        name = "Backtrack",
        desc = "Откатывает хитбокс цели назад во времени под пинг",
        category = Category.COMBAT
)
public final class Backtrack extends Module {

    public static final String MODULE = "backtrack";
    public static final int VTABLE_RVA = 12276056;
    public static final int ENABLE_RVA = 377888;
    public static final int DISABLE_RVA = 377968;
    public static final int WINDOW_TICK_RVA = 378048;
    public static final int SCAN_TICK_RVA = 378336;
    public static final int RENDER_RVA = 380256;
    public static final int WINDOW_REFRESH_RVA = 377776;
    public static final int TRACE_RVA = 379360;
    public static final int TRACE_LIMIT_RVA = 669856;
    public static final String STATUS_WINDOW_CLOSED = "окно закрыто";
    public static final String STATUS_NO_PLAYER = "нет игрока";
    public static final String STATUS_VANILLA_AIMING = "ваниль уже целится в сущность";
    public static final String STATUS_OUTSIDE_WINDOWS = "прицел вне развёрток";
    public static final String STATUS_ON_WINDOW = "прицел наведён на развёртку";
    public static final String STATUS_BLOCKED = "развёртку загораживает блок";
    public static final int FILL_COLOR_ALPHA = 855638016; // 0x33000000
    public static final int OUTLINE_COLOR_ALPHA = 1711276032; // 0x66000000
    public static final int LABEL_COLOR = -16777216;
    public static final float LABEL_SIZE = 20.0F;
    public static final float LABEL_ALPHA = 1.0F;
    public static final double WINDOW_MIN = 25.0;
    public static final double[] WINDOW_ALPHA_STEPS = new double[]{0.2, 0.4, 0.6, 0.8, 1.0};

    public static Backtrack get() {
        return Instance.get(Backtrack.class);
    }

    public static Backtrack INSTANCE;

    public static double windowScale;
    private final List<Window> windows = new ArrayList<>();
    private final List<Window> processed = new ArrayList<>();
    private String status = "";

    public final SliderSetting reach = new SliderSetting(this, "reach", 3.0F, 1.0F, 8.0F, 0.1F);
    public final SliderSetting window = new SliderSetting(this, "window", 200.0F, 0.0F, 1000.0F, 10.0F);
    public final BooleanSetting showBox = new BooleanSetting(this, "show_box", true);
    public final ColorSetting boxColor = new ColorSetting(this, "box_color", -12877066);

    public final BooleanSetting pingCompensation = new BooleanSetting(this, "ping_compensation", true);
    public final BooleanSetting checkWalls = new BooleanSetting(this, "check_walls", true);
    public final BooleanSetting smartOnly = new BooleanSetting(this, "smart_only", true);
    public final BooleanSetting onlyPlayers = new BooleanSetting(this, "only_players", true);

    // Compatibility aliases
    public final SliderSetting maxReach = reach;
    public final SliderSetting maxTime = window;
    public final BooleanSetting renderHitbox = showBox;

    private final Map<Integer, List<Position>> positions = new ConcurrentHashMap<>();
    private final Map<Integer, Vec3d> savedPos = new ConcurrentHashMap<>();
    private final Map<Integer, Box> savedBox = new ConcurrentHashMap<>();
    private Vec3d bestPos = null;
    private Entity crosshairTargetEntity = null;

    private final BufferAllocator allocator = new BufferAllocator(1 << 16);

    public Backtrack() {
        INSTANCE = this;
    }

    public static class Window {
        public double x, y, z, d;
        public int entityId;
        public int extra1, extra2, extra3;
        public Box box;
        public Vec3d pos;
        public long timestamp;

        public Window(double x, double y, double z, double d, int entityId, int extra1, int extra2, int extra3) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.d = d;
            this.entityId = entityId;
            this.extra1 = extra1;
            this.extra2 = extra2;
            this.extra3 = extra3;
            this.timestamp = System.currentTimeMillis();
            this.pos = new Vec3d(x, y, z);
            this.box = new Box(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
        }

        public Window(Box box, Vec3d pos, int entityId, long timestamp) {
            this.box = box;
            this.pos = pos;
            this.entityId = entityId;
            this.timestamp = timestamp;
            if (pos != null) {
                this.x = pos.x;
                this.y = pos.y;
                this.z = pos.z;
            } else if (box != null) {
                this.x = (box.minX + box.maxX) / 2.0;
                this.y = box.minY;
                this.z = (box.minZ + box.maxZ) / 2.0;
                this.pos = new Vec3d(this.x, this.y, this.z);
            }
        }
    }

    public static class Position extends Window {
        public final Vec3d position;
        public final Box box;
        public final long timestamp;

        public Position(Vec3d position, Box box, long timestamp) {
            super(box, position, 0, timestamp);
            this.position = position;
            this.box = box;
            this.timestamp = timestamp;
        }

        public Position(Vec3d position, Box box, int entityId, long timestamp) {
            super(box, position, entityId, timestamp);
            this.position = position;
            this.box = box;
            this.timestamp = timestamp;
        }
    }

    @Override
    public void onEnable() {
        this.refreshWindowScale();
        this.clearWindows();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        windowScale = 0.0;
        this.clearWindows();
        this.restoreAll();
        super.onDisable();
    }

    @EventHandler
    public void onTick() {
        this.scanCrosshair();
        this.trackWindows();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        this.scanCrosshair();
        this.trackWindows();
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.isEnabled() || !this.showBox()) {
            return;
        }

        if (mc.player == null || mc.world == null) {
            return;
        }

        MatrixStack matrixStack = event.getMatrixStack();
        if (matrixStack == null) return;

        Vec3d cam = event.getCamera() != null ? event.getCamera().getCameraPos() : null;
        if (cam == null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
            cam = mc.gameRenderer.getCamera().getCameraPos();
        }
        if (cam == null) return;

        if (!this.windows.isEmpty()) {
            int color = this.boxColor();
            drawWindowPass(this.windows, (color & 16777215) | FILL_COLOR_ALPHA, LABEL_SIZE, LABEL_ALPHA, null, true, false, LABEL_COLOR, matrixStack, cam);
            drawWindowPass(this.processed, (color & 16777215) | OUTLINE_COLOR_ALPHA, LABEL_SIZE, LABEL_ALPHA, WINDOW_ALPHA_STEPS, false, true, LABEL_COLOR, matrixStack, cam);
        }
    }

    public void drawWindowPass(List<Window> list, int color, float labelSize, float labelAlpha, double[] alphaSteps, boolean fill, boolean outline, int labelColor, MatrixStack matrixStack, Vec3d cam) {
        if (list.isEmpty() || matrixStack == null || cam == null) return;

        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        matrixStack.push();
        matrixStack.translate(-cam.x, -cam.y, -cam.z);
        try {
            Matrix4f matrix = matrixStack.peek().getPositionMatrix();
            VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

            if (fill) {
                VertexConsumer fillBuffer = immediate.getBuffer(BACKTRACK_FILL_LAYER);
                for (Window w : list) {
                    if (w.box != null) {
                        drawBoxFill(fillBuffer, matrix, w.box, r, g, b, a);
                    }
                }
            }

            if (outline) {
                VertexConsumer lineBuffer = immediate.getBuffer(BACKTRACK_LINES_LAYER);
                for (Window w : list) {
                    if (w.box != null) {
                        drawBoxLines(lineBuffer, matrix, w.box, r, g, b, a);
                    }
                }
            }

            immediate.draw();
        } finally {
            matrixStack.pop();
        }
    }

    private static void drawBoxFill(VertexConsumer buffer, Matrix4f matrix, Box box, float r, float g, float b, float a) {
        float minX = (float) box.minX;
        float minY = (float) box.minY;
        float minZ = (float) box.minZ;
        float maxX = (float) box.maxX;
        float maxY = (float) box.maxY;
        float maxZ = (float) box.maxZ;

        // Down
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);

        // Up
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);

        // North
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);

        // South
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);

        // West
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);

        // East
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
    }

    private static void drawBoxLines(VertexConsumer buffer, Matrix4f matrix, Box box, float r, float g, float b, float a) {
        float minX = (float) box.minX;
        float minY = (float) box.minY;
        float minZ = (float) box.minZ;
        float maxX = (float) box.maxX;
        float maxY = (float) box.maxY;
        float maxZ = (float) box.maxZ;

        // Bottom
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);

        // Top
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);

        // Verticals
        buffer.vertex(matrix, minX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, minZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, maxX, maxY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, minY, maxZ).color(r, g, b, a);
        buffer.vertex(matrix, minX, maxY, maxZ).color(r, g, b, a);
    }

    private void trackWindows() {
        this.refreshWindowScale();
        this.clearWindows();

        if (mc.world == null || mc.player == null) {
            return;
        }

        long currentTime = System.currentTimeMillis();
        long windowTime = (long) this.window();
        long maxHistory = Math.max(windowTime + 200L, 650L);

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity living && entity != mc.player && living.isAlive()) {
                if (this.onlyPlayers.getValue() && !(entity instanceof PlayerEntity)) continue;
                if (mc.player.squaredDistanceTo(living) > 144.0) continue;

                List<Position> list = this.positions.computeIfAbsent(living.getId(), k -> new ArrayList<>());
                synchronized (list) {
                    list.add(new Position(new Vec3d(living.getX(), living.getY(), living.getZ()), living.getBoundingBox(), living.getId(), currentTime));
                    list.removeIf(p -> currentTime - p.timestamp > maxHistory);
                }
            }
        }

        this.positions.keySet().removeIf(id -> {
            Entity entity = mc.world.getEntityById(id);
            return entity == null || !entity.isAlive();
        });

        if (this.showBox()) {
            for (Entity entity : mc.world.getEntities()) {
                if (!(entity instanceof LivingEntity living) || entity == mc.player || !living.isAlive()) continue;
                if (this.onlyPlayers.getValue() && !(entity instanceof PlayerEntity)) continue;
                if (mc.player.squaredDistanceTo(living) > 144.0) continue;

                int id = entity.getId();
                double[] raw = windowSnapshot(entity);
                this.windows.add(new Window(raw[0], raw[1], raw[2], raw[3], id, 0, 0, 0));

                double[] converted = this.convertWindowSnapshot(entity);
                this.processed.add(new Window(converted[0], converted[1], converted[2], converted[3], id, 0, 0, 0));

                List<Position> list = this.positions.get(id);
                if (list != null) {
                    synchronized (list) {
                        for (Position p : list) {
                            long age = currentTime - p.timestamp;
                            if (age >= 15L && age <= windowTime && p.box != null) {
                                this.windows.add(new Window(p.box, p.position, id, p.timestamp));
                            }
                        }
                    }
                }
            }
        }
    }

    private void scanCrosshair() {
        if (windowScale <= 0.0) {
            this.setStatus(STATUS_WINDOW_CLOSED);
            this.crosshairTargetEntity = null;
        } else if (mc.targetedEntity != null) {
            this.setStatus(STATUS_VANILLA_AIMING);
            this.crosshairTargetEntity = mc.targetedEntity;
        } else {
            Entity self = mc.player;
            if (self == null || mc.world == null) {
                this.setStatus(STATUS_NO_PLAYER);
                this.crosshairTargetEntity = null;
            } else {
                double reachVal = this.reach();
                Vec3d selfPosition = self.getCameraPosVec(1.0F);
                Vec3d look = self.getRotationVec(1.0F);
                Vec3d rayEnd = new Vec3d(reachVal * look.x + selfPosition.x, reachVal * look.y + selfPosition.y, reachVal * look.z + selfPosition.z);
                double[] hitDistance = new double[]{0.0};
                Entity hit = this.traceWindowTarget(selfPosition, rayEnd, hitDistance);
                if (hit == null) {
                    this.setStatus(STATUS_OUTSIDE_WINDOWS);
                    this.crosshairTargetEntity = null;
                } else {
                    double limit = this.traceDistance(self, selfPosition, rayEnd, reachVal);
                    if (hitDistance[0] <= limit) {
                        this.setStatus(STATUS_ON_WINDOW);
                        this.crosshairTargetEntity = hit;
                    } else {
                        this.setStatus(STATUS_BLOCKED);
                        this.crosshairTargetEntity = null;
                    }
                }
            }
        }
    }

    public Entity traceWindowTarget(Vec3d start, Vec3d end, double[] hitDistance) {
        if (mc.world == null) return null;
        Entity bestEntity = null;
        double closestDist = Double.MAX_VALUE;

        long currentTime = System.currentTimeMillis();
        long windowTime = (long) this.window();

        for (Map.Entry<Integer, List<Position>> entry : this.positions.entrySet()) {
            Entity entity = mc.world.getEntityById(entry.getKey());
            if (entity == null || !entity.isAlive()) continue;

            List<Position> list = entry.getValue();
            if (list == null) continue;

            synchronized (list) {
                for (Position p : list) {
                    long age = currentTime - p.timestamp;
                    if (age >= 15L && age <= windowTime && p.box != null) {
                        Optional<Vec3d> hit = p.box.raycast(start, end);
                        if (hit.isPresent()) {
                            double dist = start.distanceTo(hit.get());
                            if (dist < closestDist) {
                                closestDist = dist;
                                bestEntity = entity;
                            }
                        }
                    }
                }
            }
        }

        if (bestEntity != null) {
            hitDistance[0] = closestDist;
            return bestEntity;
        }
        return null;
    }

    public double traceDistance(Entity self, Vec3d start, Vec3d end, double reachVal) {
        if (mc.world == null || self == null) return reachVal;
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                start,
                end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                self
        ));
        if (result != null && result.getType() == HitResult.Type.BLOCK) {
            return start.distanceTo(result.getPos());
        }
        return reachVal;
    }

    public static double[] windowSnapshot(Entity entity) {
        if (entity == null) return new double[]{0.0, 0.0, 0.0, 0.0};
        return new double[]{entity.getX(), entity.getY(), entity.getZ(), 0.0};
    }

    public double[] convertWindowSnapshot(Entity entity) {
        if (entity instanceof LivingEntity living) {
            Position best = this.getBestPosition(living);
            if (best != null && best.position != null) {
                return new double[]{best.position.x, best.position.y, best.position.z, 0.0};
            }
        }
        return windowSnapshot(entity);
    }

    private void clearWindows() {
        this.windows.clear();
        this.processed.clear();
    }

    private void setStatus(String value) {
        if (!this.status.equals(value)) {
            this.status = value;
        }
    }

    private void refreshWindowScale() {
        windowScale = this.window();
        if (!this.isEnabled() || !clientReady() || windowScale < WINDOW_MIN) {
            windowScale = 0.0;
        }

        if (windowScale <= 0.0) {
            windowScale = 0.0;
        }
    }

    public static boolean clientReady() {
        return mc.player != null && mc.world != null;
    }

    public double reach() {
        Setting<?> s = this.setting("reach");
        return s instanceof SliderSetting ss ? (double) ss.getValue() : (double) reach.getValue();
    }

    public double window() {
        Setting<?> s = this.setting("window");
        return s instanceof SliderSetting ss ? (double) ss.getValue() : (double) window.getValue();
    }

    public boolean showBox() {
        Setting<?> s = this.setting("show_box");
        return s instanceof BooleanSetting bs ? bs.getValue() : showBox.getValue();
    }

    public int boxColor() {
        Setting<?> s = this.setting("box_color");
        return s instanceof ColorSetting cs ? cs.getColor() : boxColor.getColor();
    }

    public Setting<?> setting(String name) {
        for (Setting<?> s : this.getSettings()) {
            if (s.getName().equalsIgnoreCase(name)) {
                return s;
            }
        }
        return null;
    }

    public String getStatus() {
        return status;
    }

    public List<Window> getWindows() {
        return windows;
    }

    public List<Window> getProcessed() {
        return processed;
    }

    public Entity getCrosshairTarget() {
        return crosshairTargetEntity;
    }

    public Position getBestPosition(LivingEntity target) {
        if (!this.isEnabled() || target == null || mc.player == null || mc.world == null) {
            return null;
        }

        List<Position> list = this.positions.get(target.getId());
        if (list == null || list.isEmpty()) {
            return null;
        }

        Vec3d eyePos = mc.player.getEyePos();
        Vec3d rotVec = mc.player.getRotationVec(1.0F);
        double maxReachVal = this.reach();
        double currentDist = getDistanceToBox(eyePos, target.getBoundingBox());

        if (currentDist > maxReachVal + 1.5) {
            return null;
        }

        boolean lookingAtCurrent = target.getBoundingBox().raycast(eyePos, eyePos.add(rotVec.multiply(maxReachVal))).isPresent();
        if (this.smartOnly.getValue() && currentDist <= 2.85 && lookingAtCurrent) {
            return null;
        }

        long currentTime = System.currentTimeMillis();
        long allowedTime = this.calculateAllowedTime();
        Position bestPosCandidate = null;
        double bestScore = Double.MAX_VALUE;

        synchronized (list) {
            for (Position p : list) {
                long age = currentTime - p.timestamp;
                if (age >= 15L && age <= allowedTime && p.box != null) {
                    double dist = getDistanceToBox(eyePos, p.box);
                    if (dist > maxReachVal) continue;
                    if (this.checkWalls.getValue() && this.checkWall(eyePos, p.box.getCenter())) continue;

                    Optional<Vec3d> rayHit = p.box.raycast(eyePos, eyePos.add(rotVec.multiply(maxReachVal + 0.5)));
                    boolean lookingAtOld = rayHit.isPresent();

                    double score = dist + (lookingAtOld ? 0.0 : 1.2) + (double) age * 0.003;
                    if (score < bestScore) {
                        bestScore = score;
                        bestPosCandidate = p;
                    }
                }
            }
        }

        return bestPosCandidate;
    }

    public boolean shouldTargetBacktrack(LivingEntity target) {
        if (!this.isEnabled() || target == null || mc.player == null) return false;
        Vec3d eyePos = mc.player.getEyePos();
        double currentDist = getDistanceToBox(eyePos, target.getBoundingBox());
        float reachVal = this.reach.getValue();
        if (currentDist > reachVal) return true;
        if (!smartOnly.getValue()) return true;

        Vec3d rotVec = mc.player.getRotationVec(1.0F);
        boolean lookingAtCurrent = target.getBoundingBox().raycast(eyePos, eyePos.add(rotVec.multiply((double) reachVal))).isPresent();
        return !(currentDist <= 2.85 && lookingAtCurrent);
    }

    public void apply(Entity entity) {
        try {
            if (!this.isEnabled() || !(entity instanceof LivingEntity living) || mc.player == null) {
                return;
            }

            Position best = this.getBestPosition(living);
            if (best == null || best.position == null || best.box == null) {
                return;
            }

            this.savedPos.put(living.getId(), new Vec3d(living.getX(), living.getY(), living.getZ()));
            this.savedBox.put(living.getId(), living.getBoundingBox());
            this.bestPos = best.position;
            living.setPosition(best.position.x, best.position.y, best.position.z);
            living.setBoundingBox(best.box);
        } catch (Throwable ignored) {
        }
    }

    public void restore(Entity entity) {
        try {
            if (entity instanceof LivingEntity living) {
                Vec3d pos = this.savedPos.remove(living.getId());
                Box box = this.savedBox.remove(living.getId());
                if (pos != null) {
                    living.setPosition(pos.x, pos.y, pos.z);
                }
                if (box != null) {
                    living.setBoundingBox(box);
                }
            }
            this.bestPos = null;
        } catch (Throwable ignored) {
        }
    }

    public void restoreAll() {
        try {
            for (Map.Entry<Integer, Vec3d> entry : this.savedPos.entrySet()) {
                Entity entity = mc.world != null ? mc.world.getEntityById(entry.getKey()) : null;
                if (entity instanceof LivingEntity living) {
                    Vec3d pos = entry.getValue();
                    Box box = this.savedBox.get(entry.getKey());
                    if (pos != null) {
                        living.setPosition(pos.x, pos.y, pos.z);
                    }
                    if (box != null) {
                        living.setBoundingBox(box);
                    }
                }
            }
            this.clearPositions();
        } catch (Throwable ignored) {
        }
    }

    public void clearPositions() {
        this.positions.clear();
        this.savedPos.clear();
        this.savedBox.clear();
        this.bestPos = null;
    }

    public static double getDistanceToBox(Vec3d point, Box box) {
        double x = MathHelper.clamp(point.x, box.minX, box.maxX);
        double y = MathHelper.clamp(point.y, box.minY, box.maxY);
        double z = MathHelper.clamp(point.z, box.minZ, box.maxZ);
        return point.distanceTo(new Vec3d(x, y, z));
    }

    public static int getPlayerPing() {
        try {
            if (mc.player != null && mc.getNetworkHandler() != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                return entry != null ? Math.max(0, entry.getLatency()) : 50;
            } else {
                return 50;
            }
        } catch (Throwable ignored) {
            return 50;
        }
    }

    public long calculateAllowedTime() {
        try {
            int ping = getPlayerPing();
            long maxTimeVal = (long) this.window();
            long pingVal = this.pingCompensation.getValue() ? Math.max(30L, (long) ping + 30L) : maxTimeVal;
            return Math.max(30L, Math.min(maxTimeVal, pingVal));
        } catch (Throwable ignored) {
            return 100L;
        }
    }

    private boolean checkWall(Vec3d start, Vec3d end) {
        if (mc.world == null || mc.player == null) {
            return false;
        } else {
            BlockHitResult result = mc.world.raycast(new RaycastContext(
                    start,
                    end,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    mc.player
            ));
            return result != null && result.getType() == HitResult.Type.BLOCK;
        }
    }

    private static final RenderPipeline BACKTRACK_LINES_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "backtrack_box_lines"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer BACKTRACK_LINES_LAYER = RenderLayer.of(
            "backtrack_box_lines",
            RenderSetup.builder(BACKTRACK_LINES_PIPELINE).expectedBufferSize(1 << 14).build()
    );

    private static final RenderPipeline BACKTRACK_FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "backtrack_box_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer BACKTRACK_FILL_LAYER = RenderLayer.of(
            "backtrack_box_fill",
            RenderSetup.builder(BACKTRACK_FILL_PIPELINE).expectedBufferSize(1 << 14).build()
    );
}
