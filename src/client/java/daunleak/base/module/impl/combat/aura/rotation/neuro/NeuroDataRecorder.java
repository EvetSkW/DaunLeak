package daunleak.base.module.impl.combat.aura.rotation.neuro;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.utils.aura.GCD;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.io.BufferedWriter;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

@Getter
@Environment(value = EnvType.CLIENT)
public final class NeuroDataRecorder {
    public static final int REQUIRED_TICKS = 60;
    private static final String CSV_HEADER = "t,gcd,clean,yaw,pitch,dyaw,dpitch,has,tid,rx,ry,rz,bw,bh,dist,vis,on,atk,hp,ground,sprint\n";
    private static final int COLUMN_COUNT = CSV_HEADER.split(",").length;
    private static final double TICKS_PER_MINUTE = 1200.0;
    private static final double[] VIS_X = new double[]{0.2, 0.5, 0.8};
    private static final double[] VIS_Y = new double[]{0.15, 0.4, 0.65, 0.9};
    private static final double[] VIS_Z = new double[]{0.2, 0.5, 0.8};

    private final MinecraftClient client = MinecraftClient.getInstance();
    private BufferedWriter writer;
    private Path currentFile;
    private String name = "session";
    private boolean recording = false;

    private int sessionTicks;
    private int tick;
    private int hitCount;
    private int freezeCountdown;
    private int flushCounter;
    private int hitTargetId = -1;
    private int hitTick = -1;
    private boolean attackedThisTick;
    private boolean hasPrevRotation;
    private float prevYaw;
    private float prevPitch;

    public String start(String datasetName) {
        if (this.recording) {
            return "Запись уже идёт: " + this.name;
        }
        try {
            Path dataDir = NeuroModel.getDataDir();
            Files.createDirectories(dataDir);
            Path filePath = dataDir.resolve(datasetName + ".csv");
            boolean isNew = !Files.isRegularFile(filePath) || Files.size(filePath) == 0L;
            if (!isNew) {
                trimTrailingPartialLine(filePath);
            }
            this.writer = Files.newBufferedWriter(filePath, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (isNew) {
                this.writer.write(CSV_HEADER);
            }
            this.currentFile = filePath;
        } catch (Exception e) {
            System.err.println("[Neuro] Не открыть датасет: " + e.getMessage());
            return "Не открыть файл " + datasetName + ".csv";
        }

        this.name = datasetName;
        this.flushCounter = 0;
        this.freezeCountdown = 0;
        this.hitCount = 0;
        this.sessionTicks = 0;
        this.tick = 0;
        this.hitTick = -1;
        this.hitTargetId = -1;
        this.hasPrevRotation = false;
        this.attackedThisTick = false;
        this.recording = true;
        Client.eventHandler().subscribe(this);
        return null;
    }

    public String stop() {
        if (!this.recording) {
            return "Запись не идёт.";
        }
        Client.eventHandler().unsubscribe(this);
        this.recording = false;
        this.closeWriter();

        int totalFileTicks = this.currentFile == null ? this.sessionTicks : countTicks(this.currentFile);
        int totalAllTicks = totalTicks();
        String rem = remainingUntilTrain(totalAllTicks);

        return this.name + ".csv: +" + formatMinutes(this.sessionTicks) + " за сессию, всего "
                + formatMinutes(totalFileTicks) + " (" + gradeVolume(totalFileTicks) + "), ударов "
                + this.hitCount + (rem == null ? "" : ". До обучения не хватает ещё " + rem);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!this.recording) {
            return;
        }
        Entity entity = event.getTarget();
        if (entity instanceof LivingEntity living && living != this.client.player) {
            this.hitTargetId = living.getId();
            this.hitTick = this.tick;
            this.attackedThisTick = true;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.client.player == null || this.client.world == null || this.writer == null || !this.recording) {
            return;
        }
        ++this.tick;
        boolean clean = !FreeLookUtil.active;
        float yaw = FreeLookUtil.active ? FreeLookUtil.freeYaw : this.client.player.getYaw();
        float pitch = FreeLookUtil.active ? FreeLookUtil.freePitch : this.client.player.getPitch();
        float dyaw = this.hasPrevRotation ? MathHelper.wrapDegrees(yaw - this.prevYaw) : 0.0f;
        float dpitch = this.hasPrevRotation ? pitch - this.prevPitch : 0.0f;
        this.prevYaw = yaw;
        this.prevPitch = pitch;
        this.hasPrevRotation = true;

        LivingEntity target = this.findTarget();
        if (target == null) {
            if (this.freezeCountdown-- > 0) {
                this.writeTick(clean, yaw, pitch, dyaw, dpitch, null);
            }
            this.attackedThisTick = false;
        } else {
            this.freezeCountdown = 40;
            this.writeTick(clean, yaw, pitch, dyaw, dpitch, target);
        }
    }

    private void writeTick(boolean clean, float yaw, float pitch, float dyaw, float dpitch, LivingEntity target) {
        boolean attacked = this.attackedThisTick;
        this.attackedThisTick = false;
        if (attacked) {
            ++this.hitCount;
        }
        Vec3d eyePos = this.client.player.getEyePos();
        Box box = target == null ? null : target.getBoundingBox();
        Vec3d diff = box == null ? Vec3d.ZERO : box.getCenter().subtract(eyePos);
        try {
            this.writer.write(String.format(
                    Locale.ROOT,
                    "%d,%.6f,%d,%.4f,%.4f,%.4f,%.4f,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%d,%d,%d,%.1f,%d,%d\n",
                    this.tick,
                    GCD.getGCDValue(),
                    clean ? 1 : 0,
                    yaw,
                    pitch,
                    dyaw,
                    dpitch,
                    target == null ? 0 : 1,
                    target == null ? -1 : target.getId(),
                    diff.x,
                    diff.y,
                    diff.z,
                    box == null ? 0.0 : box.getLengthX(),
                    box == null ? 0.0 : box.getLengthY(),
                    box == null ? -1.0 : NeuroRotation.distanceToBox(eyePos, box),
                    target != null && this.isTargetVisible(target) ? 1 : 0,
                    box != null && this.isTargetOnScreen(yaw, pitch, box) ? 1 : 0,
                    attacked ? 1 : 0,
                    target == null ? -1.0f : target.getHealth(),
                    this.client.player.isOnGround() ? 1 : 0,
                    this.client.player.isSprinting() ? 1 : 0
            ));
            ++this.sessionTicks;
            if (++this.flushCounter >= 256) {
                this.flushCounter = 0;
                this.writer.flush();
            }
        } catch (Exception e) {
            System.err.println("[Neuro] Не записать тик боя: " + e.getMessage());
            this.closeWriter();
        }
    }

    private LivingEntity findTarget() {
        if (this.client.player == null || this.client.world == null) {
            return null;
        }
        Vec3d eyePos = this.client.player.getEyePos();
        if (this.hitTargetId >= 0 && this.tick - this.hitTick <= 60) {
            Entity ent = this.client.world.getEntityById(this.hitTargetId);
            if (ent instanceof LivingEntity living && living.isAlive() && NeuroRotation.distanceToBox(eyePos, living.getBoundingBox()) <= 5.0) {
                return living;
            }
        }
        LivingEntity closest = null;
        double minDst = 5.0;
        for (Entity ent : this.client.world.getEntities()) {
            if (ent instanceof LivingEntity living && living != this.client.player && living.isAlive()) {
                double dst = NeuroRotation.distanceToBox(eyePos, living.getBoundingBox());
                if (dst <= minDst && this.isTargetVisible(living)) {
                    minDst = dst;
                    closest = living;
                }
            }
        }
        return closest;
    }

    private boolean isTargetVisible(LivingEntity target) {
        if (this.client.player == null || this.client.world == null) {
            return false;
        }
        Box box = target.getBoundingBox();
        Vec3d eyePos = this.client.player.getEyePos();
        for (double fx : VIS_X) {
            for (double fy : VIS_Y) {
                for (double fz : VIS_Z) {
                    Vec3d point = new Vec3d(
                            MathHelper.lerp(fx, box.minX, box.maxX),
                            MathHelper.lerp(fy, box.minY, box.maxY),
                            MathHelper.lerp(fz, box.minZ, box.maxZ)
                    );
                    HitResult hit = this.client.world.raycast(new RaycastContext(
                            eyePos,
                            point,
                            RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE,
                            this.client.player
                    ));
                    if (hit.getType() == HitResult.Type.MISS) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isTargetOnScreen(float yaw, float pitch, Box box) {
        if (this.client.player == null) {
            return false;
        }
        Vec3d eyePos = this.client.player.getEyePos();
        if (box.contains(eyePos)) {
            return true;
        }
        double radYaw = Math.toRadians(yaw);
        double radPitch = Math.toRadians(pitch);
        double cosPitch = Math.cos(radPitch);
        Vec3d lookVec = new Vec3d(-Math.sin(radYaw) * cosPitch, -Math.sin(radPitch), Math.cos(radYaw) * cosPitch);
        return box.raycast(eyePos, eyePos.add(lookVec.multiply(5.0))).isPresent();
    }

    private void closeWriter() {
        try {
            if (this.writer != null) {
                this.writer.flush();
                this.writer.close();
            }
        } catch (Exception ignored) {
        }
        this.writer = null;
    }

    private static void trimTrailingPartialLine(Path path) {
        try (FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            long size = fileChannel.size();
            if (size == 0) return;
            ByteBuffer byteBuffer = ByteBuffer.allocate((int) Math.min(size, 8192L));
            fileChannel.read(byteBuffer, size - (long) byteBuffer.capacity());
            byte[] arr = byteBuffer.array();
            for (int i = arr.length - 1; i >= 0; --i) {
                if (arr[i] != 10) continue;
                long pos = size - (long) arr.length + (long) i + 1L;
                if (pos < size) {
                    fileChannel.truncate(pos);
                }
                return;
            }
        } catch (Exception e) {
            System.err.println("[Neuro] Не подрезать хвост датасета: " + e.getMessage());
        }
    }

    public static String formatMinutes(int ticks) {
        return String.format(Locale.ROOT, "%.1f мин", (double) ticks / TICKS_PER_MINUTE);
    }

    public static String remainingUntilTrain(int ticks) {
        return ticks >= REQUIRED_TICKS ? null : formatMinutes(REQUIRED_TICKS - ticks);
    }

    public static String gradeVolume(int ticks) {
        if (ticks < 6000) {
            return "мало";
        }
        if (ticks < 18000) {
            return "маловато";
        }
        if (ticks < 36000) {
            return "нормально";
        }
        return "хорошо";
    }

    public static List<String> listDatasets() {
        List<String> list = new ArrayList<>();
        try (Stream<Path> stream = Files.list(NeuroModel.getDataDir())) {
            stream.filter(p -> p.getFileName().toString().endsWith(".csv")).sorted().forEach(p -> {
                int[] stats = countRowsAndBroken(p);
                list.add(p.getFileName().toString().replaceFirst("\\.csv$", "") + " · "
                        + formatMinutes(stats[0]) + " · " + gradeVolume(stats[0])
                        + (stats[1] > 0 ? " · §cбитых строк " + stats[1] + "§r" : ""));
            });
        } catch (Exception ignored) {
        }
        return list;
    }

    public static int totalBrokenRows() {
        int count = 0;
        try (Stream<Path> stream = Files.list(NeuroModel.getDataDir())) {
            for (Path p : stream.filter(p -> p.getFileName().toString().endsWith(".csv")).toList()) {
                count += countRowsAndBroken(p)[1];
            }
        } catch (Exception ignored) {
        }
        return count;
    }

    public static int countTicksOf(String datasetName) {
        Path path = NeuroModel.getDataDir().resolve(datasetName + ".csv");
        return Files.isRegularFile(path) ? countTicks(path) : 0;
    }

    public static int totalTicks() {
        int total = 0;
        try (Stream<Path> stream = Files.list(NeuroModel.getDataDir())) {
            for (Path p : stream.filter(p -> p.getFileName().toString().endsWith(".csv")).toList()) {
                total += countTicks(p);
            }
        } catch (Exception ignored) {
        }
        return total;
    }

    public static int countTicks(Path path) {
        return countRowsAndBroken(path)[0];
    }

    private static int[] countRowsAndBroken(Path path) {
        int rows = 0;
        int broken = 0;
        try (Stream<String> stream = Files.lines(path)) {
            Iterator<String> iterator = stream.iterator();
            while (iterator.hasNext()) {
                String line = iterator.next();
                if (line.isBlank() || line.startsWith("t,")) continue;
                ++rows;
                int cols = 1;
                for (int i = 0; i < line.length(); ++i) {
                    if (line.charAt(i) == ',') {
                        ++cols;
                    }
                }
                if (cols != COLUMN_COUNT) {
                    ++broken;
                }
            }
        } catch (Exception ignored) {
        }
        return new int[]{rows, broken};
    }
}
