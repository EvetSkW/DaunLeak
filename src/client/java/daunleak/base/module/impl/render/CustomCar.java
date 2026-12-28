package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.render.models.PitbikeModel;
import daunleak.base.module.impl.render.models.UazModel;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ModuleInfo(
        name = "CustomCar",
        desc = "Кастомный транспорт (Питбайк KAYO / УАЗ-452)",
        category = Category.RENDER
)
public class CustomCar extends Module {

    public final ModeSetting mode = new ModeSetting(this, "Транспорт", "Питбайк", "Питбайк", "УАЗ-452");
    public final BooleanSetting firstPerson = new BooleanSetting(this, "От первого лица", true);
    public final BooleanSetting friends = new BooleanSetting(this, "На друзей", true);

    // Pitbike specific settings
    public final BooleanSetting stuntOnSprint = new BooleanSetting(this, "Стант при беге", true)
            .setVisible(() -> mode.is("Питбайк"));
    public final SliderSetting stuntAngle = new SliderSetting(this, "Угол станта", 42.0f, 15.0f, 65.0f, 1.0f)
            .setVisible(() -> mode.is("Питбайк"));
    public final SliderSetting wheelieSpeed = new SliderSetting(this, "Скорость станта", 7.0f, 2.0f, 15.0f, 0.5f)
            .setVisible(() -> mode.is("Питбайк"));

    // UAZ specific settings
    public final SliderSetting uazScale = new SliderSetting(this, "Размер УАЗ", 0.85f, 0.5f, 1.3f, 0.05f)
            .setVisible(() -> mode.is("УАЗ-452"));

    public final BooleanSetting exhaustSmoke = new BooleanSetting(this, "Дым из выхлопа", true);

    private PitbikeModel pitbikeModel;
    private UazModel uazModel;

    // Per-player smooth animation states for stunt
    private final Map<UUID, Float> prevWheelieProgress = new HashMap<>();
    private final Map<UUID, Float> currentWheelieProgress = new HashMap<>();

    public static CustomCar getInstance() {
        return Instance.get(CustomCar.class);
    }

    public PitbikeModel getPitbikeModel() {
        if (pitbikeModel == null) {
            pitbikeModel = new PitbikeModel();
        }
        return pitbikeModel;
    }

    public UazModel getUazModel() {
        if (uazModel == null) {
            uazModel = new UazModel();
        }
        return uazModel;
    }

    public boolean isPitbike() {
        return isEnabled() && mode.is("Питбайк");
    }

    public boolean isUaz() {
        return isEnabled() && mode.is("УАЗ-452");
    }

    @Override
    public void onDisable() {
        super.onDisable();
        prevWheelieProgress.clear();
        currentWheelieProgress.clear();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.world == null || mc.player == null) return;

        updatePlayerVehicle(mc.player);

        if (friends.getValue() && Client.get() != null && Client.get().friendManager() != null) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && Client.get().friendManager().isFriend(player.getName().getString())) {
                    updatePlayerVehicle(player);
                }
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) return;
        if (!isEnabled()) return;
        if (!firstPerson.getValue()) return;
        if (!mc.options.getPerspective().isFirstPerson()) return;

        renderFirstPersonVehicle(event);
    }

    private void renderFirstPersonVehicle(EventRender3D event) {
        PlayerEntity player = mc.player;
        if (player == null) return;

        float tickDelta = event.getTickDelta();
        Camera camera = event.getCamera() != null ? event.getCamera() : mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();

        Vec3d pPos = player.getLerpedPos(tickDelta);
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.lastBodyYaw, player.getBodyYaw());

        MatrixStack ms = event.getMatrixStack();
        ms.push();

        // Translate to player feet relative to camera
        ms.translate(pPos.x - cam.x, pPos.y - cam.y, pPos.z - cam.z);

        // Rotate with body yaw
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - bodyYaw));

        // Flip Y to match standard Minecraft entity model orientation
        ms.scale(-1.0F, -1.0F, 1.0F);
        ms.translate(0.0F, -1.501F, 0.0F);

        BlockPos lightPos = BlockPos.ofFloored(pPos.x, pPos.y + 0.5, pPos.z);
        int light = LightmapTextureManager.pack(
                mc.world.getLightLevel(LightType.BLOCK, lightPos),
                mc.world.getLightLevel(LightType.SKY, lightPos)
        );

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        float limbAngle = player.limbAnimator.getAnimationProgress();

        if (isUaz()) {
            float scale = uazScale.getValue();
            ms.scale(scale, scale, scale);
            ms.translate(4.05F / 16.0F, 0.0F, 7.25F / 16.0F);

            UazModel model = getUazModel();
            model.setAngles(limbAngle);
            model.render(ms, immediate.getBuffer(Cosmetics.getLayer(UazModel.TEXTURE)), light, OverlayTexture.DEFAULT_UV);
        } else {
            // Pitbike
            float wheelieProgress = getWheelieProgress(player, tickDelta);
            if (wheelieProgress > 0.001F) {
                float pitchDeg = stuntAngle.getValue() * wheelieProgress;
                float pivotY = PitbikeModel.GROUND / 16.0F;
                float pivotZ = PitbikeModel.REAR_AXLE_Z / 16.0F;

                ms.translate(0.0F, pivotY, pivotZ);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-pitchDeg));
                ms.translate(0.0F, -pivotY, -pivotZ);
            }

            PitbikeModel model = getPitbikeModel();
            model.setAngles(limbAngle);
            model.render(ms, immediate.getBuffer(Cosmetics.getLayer(PitbikeModel.TEXTURE)), light, OverlayTexture.DEFAULT_UV);
        }

        immediate.draw();
        ms.pop();
    }

    private void updatePlayerVehicle(PlayerEntity player) {
        UUID id = player.getUuid();
        float current = currentWheelieProgress.getOrDefault(id, 0.0f);
        prevWheelieProgress.put(id, current);

        boolean wantsWheelie = isPitbike() && stuntOnSprint.getValue() && player.isSprinting();
        float target = wantsWheelie ? 1.0f : 0.0f;
        float speed = wheelieSpeed.getValue() * 0.035f;

        if (Math.abs(current - target) < 0.005f) {
            current = target;
        } else {
            current = MathHelper.lerp(speed, current, target);
        }
        currentWheelieProgress.put(id, current);

        // Spawn exhaust smoke particles
        if (exhaustSmoke.getValue() && isCarEnabled(player) && mc.world != null) {
            boolean moving = player.getVelocity().horizontalLengthSquared() > 0.0005 || player.isSprinting();
            if (moving && (player.age % (player.isSprinting() ? 2 : 4) == 0)) {
                spawnExhaustParticle(player, current);
            }
        }
    }

    private void spawnExhaustParticle(PlayerEntity player, float wheelie) {
        if (mc.world == null) return;

        float yawRad = (float) Math.toRadians(player.getBodyYaw());
        double ox, oy, oz;

        if (isUaz()) {
            // UAZ exhaust pipe at rear left
            float scale = uazScale.getValue();
            ox = -0.45 * scale;
            oy = 0.35 * scale;
            oz = 1.15 * scale;
        } else {
            // Pitbike exhaust offset under right rear tail
            ox = 0.18;
            oy = 0.58 + (wheelie * 0.28);
            oz = -0.68;
        }

        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);

        double worldX = player.getX() + (ox * cos - oz * sin);
        double worldY = player.getY() + oy;
        double worldZ = player.getZ() + (ox * sin + oz * cos);

        double speedMul = player.isSprinting() ? -0.15 : -0.05;
        double vx = -sin * speedMul;
        double vy = 0.04 + Math.random() * 0.04;
        double vz = cos * speedMul;

        if (mc.particleManager != null) {
            mc.particleManager.addParticle(
                    ParticleTypes.SMOKE,
                    worldX, worldY, worldZ,
                    vx, vy, vz
            );
        }
    }

    public float getWheelieProgress(PlayerEntity player, float tickDelta) {
        if (player == null) return 0.0f;
        UUID id = player.getUuid();
        float prev = prevWheelieProgress.getOrDefault(id, 0.0f);
        float curr = currentWheelieProgress.getOrDefault(id, 0.0f);
        return MathHelper.lerp(tickDelta, prev, curr);
    }

    public boolean isCarEnabled(PlayerEntity player) {
        if (!isEnabled()) return false;
        if (player == null || mc.player == null) return false;
        if (player == mc.player) return true;
        return friends.getValue() && Client.get() != null
                && Client.get().friendManager() != null
                && Client.get().friendManager().isFriend(player.getName().getString());
    }
}
