package daunleak.base.module.impl.render.models;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.SoundUtil;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import org.joml.Matrix4f;

import javax.sound.sampled.Clip;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class FpvDroneController {

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Random random = new Random();

    public enum DroneState {
        SHOULDER,
        ATTACKING,
        ON_HEAD,
        RETURNING,
        EXPLODING
    }

    private DroneState state = DroneState.SHOULDER;

    private Vec3d currentPos = null;
    private Vec3d prevPos = null;
    private float droneYaw = 0.0f;
    private float dronePitch = 0.0f;
    private float droneRoll = 0.0f;

    private LivingEntity targetEntity = null;
    private long lastTargetSeenTime = 0;
    private long explosionStartTime = 0;
    private long lastHitTime = 0;
    private long lastFlightSoundTime = 0;
    private Clip flightSoundClip = null;

    private final List<DroneDebris> debrisList = new ArrayList<>();
    private final FpvDroneModel model = new FpvDroneModel();

    private static final RenderPipeline DEBRIS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "drone_debris"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer DEBRIS_LAYER = RenderLayer.of(
            "drone_debris",
            RenderSetup.builder(DEBRIS_PIPELINE).translucent().expectedBufferSize(1 << 12).build()
    );

    private void playFlightSound() {
        stopFlightSound();
        flightSoundClip = SoundUtil.playSound_wav_handle("fpu-drun", 1.0f);
    }

    private void stopFlightSound() {
        if (flightSoundClip != null) {
            SoundUtil.stopClip(flightSoundClip);
            flightSoundClip = null;
        }
    }

    public void reset() {
        stopFlightSound();
        state = DroneState.SHOULDER;
        currentPos = null;
        prevPos = null;
        droneYaw = 0.0f;
        dronePitch = 0.0f;
        droneRoll = 0.0f;
        targetEntity = null;
        lastTargetSeenTime = 0;
        explosionStartTime = 0;
        lastHitTime = 0;
        lastFlightSoundTime = 0;
        debrisList.clear();
    }

    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof LivingEntity living && living != mc.player && living.isAlive()) {
            this.targetEntity = living;
            long now = System.currentTimeMillis();
            this.lastTargetSeenTime = now;
            this.lastHitTime = now;
        }
    }

    public void onPacket(EventPacket event) {
        if (event.getPacket() instanceof EntityStatusS2CPacket packet && packet.getStatus() == 3) {
            if (mc.world != null) {
                Entity entity = packet.getEntity(mc.world);
                if (entity != null && entity == targetEntity) {
                    if (state == DroneState.ATTACKING || state == DroneState.ON_HEAD) {
                        triggerExplosion();
                    }
                }
            }
        }
    }

    public void onUpdate(EventUpdate event, Cosmetics cosmetics) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }

        long now = System.currentTimeMillis();

        LivingEntity activeTarget = null;
        LivingEntity auraTarget = AttackAura.target;
        if (auraTarget != null && auraTarget.isAlive() && !auraTarget.isRemoved() && auraTarget != mc.player) {
            activeTarget = auraTarget;
            this.targetEntity = auraTarget;
            this.lastTargetSeenTime = now;
            this.lastHitTime = now;
        } else if (mc.options.attackKey.isPressed() && mc.targetedEntity instanceof LivingEntity living && living.isAlive() && !living.isRemoved() && living != mc.player) {
            activeTarget = living;
            this.targetEntity = living;
            this.lastTargetSeenTime = now;
            this.lastHitTime = now;
        } else if (targetEntity != null && targetEntity.isAlive() && !targetEntity.isRemoved() && (now - lastTargetSeenTime) < 4000L) {
            activeTarget = targetEntity;
            if (activeTarget.hurtTime > 0) {
                this.lastHitTime = now;
            }
        }

        boolean kamikazeEnabled = cosmetics.fpvDroneKamikaze.getValue();
        float triggerHp = cosmetics.fpvDroneKamikazeHp.getValue();

        if (state == DroneState.EXPLODING) {
            stopFlightSound();
            updateDebris();
            if (now - explosionStartTime > 1250L) {
                state = DroneState.SHOULDER;
                debrisList.clear();
                this.targetEntity = null;
                currentPos = null;
                prevPos = null;
                lastFlightSoundTime = 0;
                lastHitTime = 0;
            }
            return;
        }

        if (state == DroneState.RETURNING) {
            stopFlightSound();
            Vec3d shoulderPos = getShoulderWorldPos(mc.player, cosmetics);
            if (currentPos == null) {
                state = DroneState.SHOULDER;
                prevPos = null;
                lastHitTime = 0;
                return;
            }

            double distToShoulder = currentPos.distanceTo(shoulderPos);
            if (distToShoulder < 0.45) {
                state = DroneState.SHOULDER;
                currentPos = null;
                prevPos = null;
                this.targetEntity = null;
                lastHitTime = 0;
                return;
            }

            Vec3d diff = shoulderPos.subtract(currentPos);
            float targetYawGoal = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
            float targetPitchGoal = MathHelper.clamp((float) (-diff.y * 25.0), -25.0f, 25.0f);
            float targetRollGoal = (float) Math.sin(mc.player.age * 0.3f) * 6.0f;
            float moveSpeed = 0.32f;

            prevPos = currentPos;
            currentPos = currentPos.lerp(shoulderPos, moveSpeed);

            droneYaw = MathHelper.lerpAngleDegrees(moveSpeed, droneYaw, targetYawGoal);
            dronePitch = MathHelper.lerp(moveSpeed, dronePitch, targetPitchGoal);
            droneRoll = MathHelper.lerp(moveSpeed, droneRoll, targetRollGoal);
            return;
        }

        if (state == DroneState.ATTACKING || state == DroneState.ON_HEAD) {

            if (targetEntity != null && (targetEntity.isDead() || targetEntity.getHealth() <= 0.0f)) {
                triggerExplosion();
                return;
            }

            if (activeTarget == null || activeTarget.isRemoved() || (activeTarget.getHealth() + activeTarget.getAbsorptionAmount()) > triggerHp || mc.player.distanceTo(activeTarget) > 35.0) {
                state = DroneState.RETURNING;
                stopFlightSound();
                return;
            }

            if (lastHitTime > 0 && (now - lastHitTime) > 5000L) {
                state = DroneState.RETURNING;
                stopFlightSound();
                return;
            }
        }

        if (kamikazeEnabled && activeTarget != null && (activeTarget.getHealth() + activeTarget.getAbsorptionAmount()) <= triggerHp) {

            Vec3d targetHead = new Vec3d(activeTarget.getX(), activeTarget.getY() + activeTarget.getHeight() + 0.20, activeTarget.getZ());

            boolean justStarted = (currentPos == null || state == DroneState.SHOULDER);
            if (justStarted) {
                currentPos = getShoulderWorldPos(mc.player, cosmetics);
                prevPos = currentPos;
                lastHitTime = now;
                lastFlightSoundTime = 0;
            }

            if (now - lastFlightSoundTime >= 2800L) {
                playFlightSound();
                lastFlightSoundTime = now;
            }

            double distToHead = currentPos.distanceTo(targetHead);
            float targetYawGoal;
            float targetPitchGoal;
            float targetRollGoal;
            float moveSpeed;

            if (distToHead < 0.65) {
                state = DroneState.ON_HEAD;
                targetYawGoal = activeTarget.getBodyYaw();
                targetPitchGoal = (float) Math.sin(mc.player.age * 0.15f) * 3.0f;
                targetRollGoal = (float) Math.cos(mc.player.age * 0.15f) * 3.0f;
                moveSpeed = 0.45f;
            } else {
                state = DroneState.ATTACKING;
                Vec3d diff = targetHead.subtract(currentPos);
                targetYawGoal = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
                targetPitchGoal = MathHelper.clamp((float) (-diff.y * 30.0), -25.0f, 25.0f);
                targetRollGoal = (float) Math.sin(mc.player.age * 0.4f) * 10.0f;
                moveSpeed = 0.28f;
            }

            prevPos = currentPos;
            currentPos = currentPos.lerp(targetHead, moveSpeed);

            droneYaw = MathHelper.lerpAngleDegrees(moveSpeed, droneYaw, targetYawGoal);
            dronePitch = MathHelper.lerp(moveSpeed, dronePitch, targetPitchGoal);
            droneRoll = MathHelper.lerp(moveSpeed, droneRoll, targetRollGoal);
        } else {

            stopFlightSound();
            state = DroneState.SHOULDER;
            currentPos = null;
            prevPos = null;
            lastFlightSoundTime = 0;
            lastHitTime = 0;
        }
    }

    private Vec3d getShoulderWorldPos(LivingEntity player, Cosmetics cosmetics) {
        float bodyYawRad = (float) Math.toRadians(player.getBodyYaw());
        Vec3d right = new Vec3d(-Math.cos(bodyYawRad) * 0.55, 0.0, -Math.sin(bodyYawRad) * 0.55);
        Vec3d behind = new Vec3d(-Math.sin(bodyYawRad) * 0.25, 0.0, Math.cos(bodyYawRad) * 0.25);
        Vec3d playerPos = new Vec3d(player.getX(), player.getY(), player.getZ());
        float heightOffset = cosmetics != null ? cosmetics.fpvDroneHeight.getValue() : 0.0f;
        return playerPos.add(0, player.getHeight() * 0.85 + 0.15 + heightOffset, 0).add(right).add(behind);
    }

    private void triggerExplosion() {
        if (state == DroneState.EXPLODING) return;
        state = DroneState.EXPLODING;
        explosionStartTime = System.currentTimeMillis();
        lastHitTime = 0;
        lastFlightSoundTime = 0;

        stopFlightSound();

        Vec3d blastPos = currentPos != null ? currentPos : (targetEntity != null ? targetEntity.getEyePos() : mc.player.getEyePos());

        BlockPos basePos = BlockPos.ofFloored(blastPos);
        BlockPos groundPos = basePos;
        BlockState groundState = Blocks.DIRT.getDefaultState();
        int groundColor = 0xFF5C4033;

        if (mc.world != null) {
            for (int dy = 0; dy <= 5; dy++) {
                BlockPos check = basePos.down(dy);
                BlockState stateAt = mc.world.getBlockState(check);
                if (!stateAt.isAir()) {
                    groundPos = check;
                    groundState = stateAt;
                    break;
                }
            }

            try {
                net.minecraft.block.MapColor mapColor = groundState.getMapColor(mc.world, groundPos);
                if (mapColor != null && mapColor.color != 0) {
                    groundColor = 0xFF000000 | mapColor.color;
                }
            } catch (Exception ignored) {}
        }

        if (mc.world != null) {
            for (int i = 0; i < 15; i++) {
                double ox = (random.nextDouble() - 0.5) * 1.2;
                double oy = (random.nextDouble() - 0.5) * 1.2;
                double oz = (random.nextDouble() - 0.5) * 1.2;
                mc.particleManager.addParticle(ParticleTypes.EXPLOSION, blastPos.x + ox, blastPos.y + oy, blastPos.z + oz, 0, 0, 0);
            }
            for (int i = 0; i < 25; i++) {
                double vx = (random.nextDouble() - 0.5) * 0.45;
                double vy = random.nextDouble() * 0.35 + 0.1;
                double vz = (random.nextDouble() - 0.5) * 0.45;
                mc.particleManager.addParticle(ParticleTypes.FLAME, blastPos.x, blastPos.y, blastPos.z, vx, vy, vz);
                mc.particleManager.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, blastPos.x, blastPos.y, blastPos.z, vx * 0.5, vy * 0.5, vz * 0.5);
            }

            for (int i = 0; i < 60; i++) {
                double ox = (random.nextDouble() - 0.5) * 1.8;
                double oz = (random.nextDouble() - 0.5) * 1.8;
                double vx = ox * 0.35 + (random.nextDouble() - 0.5) * 0.25;
                double vy = random.nextDouble() * 0.45 + 0.20;
                double vz = oz * 0.35 + (random.nextDouble() - 0.5) * 0.25;
                mc.particleManager.addParticle(
                        new BlockStateParticleEffect(ParticleTypes.BLOCK, groundState),
                        groundPos.getX() + 0.5 + ox * 0.5,
                        groundPos.getY() + 1.0,
                        groundPos.getZ() + 0.5 + oz * 0.5,
                        vx, vy, vz
                );
            }
        }

        SoundUtil.playSound_wav("bax-fpu", 1.0f);
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0f, 1.0f);
        }

        debrisList.clear();

        int[] droneDebrisColors = {
                0xFFD6DADF, 0xFFD6DADF, 0xFFD32F2F, 0xFFD32F2F,
                0xFF282A2E, 0xFF33353A, 0xFF33353A, 0xFFA8ACB2
        };
        for (int i = 0; i < 20; i++) {
            double vx = (random.nextDouble() - 0.5) * 0.55;
            double vy = random.nextDouble() * 0.45 + 0.15;
            double vz = (random.nextDouble() - 0.5) * 0.55;
            float size = 0.08f + random.nextFloat() * 0.10f;
            int color = droneDebrisColors[random.nextInt(droneDebrisColors.length)];
            debrisList.add(new DroneDebris(blastPos, new Vec3d(vx, vy, vz), size, color));
        }

        Vec3d groundCenter = new Vec3d(groundPos.getX() + 0.5, groundPos.getY() + 1.05, groundPos.getZ() + 0.5);
        for (int i = 0; i < 30; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double speed = 0.20 + random.nextDouble() * 0.40;
            double vx = Math.cos(angle) * speed;
            double vy = 0.25 + random.nextDouble() * 0.40;
            double vz = Math.sin(angle) * speed;

            float shade = 0.75f + random.nextFloat() * 0.5f;
            int r = Math.min(255, Math.max(0, (int)(((groundColor >> 16) & 0xFF) * shade)));
            int g = Math.min(255, Math.max(0, (int)(((groundColor >> 8) & 0xFF) * shade)));
            int b = Math.min(255, Math.max(0, (int)((groundColor & 0xFF) * shade)));
            int varColor = 0xFF000000 | (r << 16) | (g << 8) | b;

            float blockSize = 0.10f + random.nextFloat() * 0.16f;
            debrisList.add(new DroneDebris(
                    groundCenter.add((random.nextDouble() - 0.5) * 0.6, 0, (random.nextDouble() - 0.5) * 0.6),
                    new Vec3d(vx, vy, vz),
                    blockSize,
                    varColor
            ));
        }
    }

    private void updateDebris() {
        for (DroneDebris debris : debrisList) {
            debris.pos = debris.pos.add(debris.velocity);
            debris.velocity = new Vec3d(
                    debris.velocity.x * 0.94,
                    debris.velocity.y - 0.020,
                    debris.velocity.z * 0.94
            );
            debris.pitch += debris.rotSpeedPitch;
            debris.yaw += debris.rotSpeedYaw;
            debris.roll += debris.rotSpeedRoll;
        }
    }

    public void onRender3D(EventRender3D event, Cosmetics cosmetics) {
        if (mc.player == null || mc.world == null) return;
        if (!cosmetics.isEnabled() || !cosmetics.isCosmeticActive("fpv-drun")) return;

        if (state == DroneState.SHOULDER) {
            return;
        }

        float tickDelta = event.getTickDelta();
        Camera camera = event.getCamera() != null ? event.getCamera() : mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        MatrixStack ms = event.getMatrixStack();

        if (state == DroneState.EXPLODING) {
            renderDebris(ms, camPos);
            return;
        }

        if (currentPos == null) return;

        Vec3d interpPos = prevPos != null ? prevPos.lerp(currentPos, tickDelta) : currentPos;

        ms.push();
        ms.translate(interpPos.x - camPos.x, interpPos.y - camPos.y, interpPos.z - camPos.z);

        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - droneYaw));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-dronePitch));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-droneRoll));

        float scale = 0.45f * cosmetics.fpvDroneSize.getValue();
        ms.scale(-scale, -scale, scale);

        float age = mc.player.age + tickDelta;
        float propSpin = age * 3.5f;
        model.setAngles(propSpin);

        BlockPos lightPos = BlockPos.ofFloored(interpPos);
        int light = LightmapTextureManager.pack(
                mc.world.getLightLevel(LightType.BLOCK, lightPos),
                mc.world.getLightLevel(LightType.SKY, lightPos)
        );

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        model.render(ms, immediate.getBuffer(Cosmetics.getLayer(FpvDroneModel.TEXTURE)), light, OverlayTexture.DEFAULT_UV);
        immediate.draw();

        ms.pop();
    }

    private void renderDebris(MatrixStack ms, Vec3d camPos) {
        long elapsed = System.currentTimeMillis() - explosionStartTime;
        float progress = MathHelper.clamp(elapsed / 1200.0f, 0.0f, 1.0f);
        float alpha = 1.0f - progress;
        int alphaInt = (int) (alpha * 255);
        if (alphaInt <= 0) return;

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer buffer = immediate.getBuffer(DEBRIS_LAYER);

        for (DroneDebris debris : debrisList) {
            ms.push();
            ms.translate(debris.pos.x - camPos.x, debris.pos.y - camPos.y, debris.pos.z - camPos.z);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(debris.yaw));
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(debris.pitch));
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(debris.roll));

            float s = debris.size * (1.0f - progress * 0.4f);
            int color = ColorUtil.replAlpha(debris.color, alphaInt);

            drawDebrisCube(buffer, ms, s, color);
            ms.pop();
        }

        immediate.draw();
    }

    private void drawDebrisCube(VertexConsumer buffer, MatrixStack ms, float s, int color) {
        Matrix4f matrix = ms.peek().getPositionMatrix();
        float h = s * 0.5f;

        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >> 24) & 0xFF;

        buffer.vertex(matrix, -h, -h, -h).color(r, g, b, a);
        buffer.vertex(matrix, -h, -h, h).color(r, g, b, a);
        buffer.vertex(matrix, h, -h, h).color(r, g, b, a);
        buffer.vertex(matrix, h, -h, -h).color(r, g, b, a);

        buffer.vertex(matrix, -h, h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, h).color(r, g, b, a);
        buffer.vertex(matrix, -h, h, h).color(r, g, b, a);

        buffer.vertex(matrix, -h, -h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, -h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, -h).color(r, g, b, a);
        buffer.vertex(matrix, -h, h, -h).color(r, g, b, a);

        buffer.vertex(matrix, -h, -h, h).color(r, g, b, a);
        buffer.vertex(matrix, -h, h, h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, h).color(r, g, b, a);
        buffer.vertex(matrix, h, -h, h).color(r, g, b, a);

        buffer.vertex(matrix, -h, -h, -h).color(r, g, b, a);
        buffer.vertex(matrix, -h, -h, h).color(r, g, b, a);
        buffer.vertex(matrix, -h, h, h).color(r, g, b, a);
        buffer.vertex(matrix, -h, h, -h).color(r, g, b, a);

        buffer.vertex(matrix, h, -h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, -h).color(r, g, b, a);
        buffer.vertex(matrix, h, h, h).color(r, g, b, a);
        buffer.vertex(matrix, h, -h, h).color(r, g, b, a);
    }

    public DroneState getState() {
        return state;
    }

    private static class DroneDebris {
        public Vec3d pos;
        public Vec3d velocity;
        public float size;
        public int color;
        public float yaw, pitch, roll;
        public float rotSpeedYaw, rotSpeedPitch, rotSpeedRoll;

        public DroneDebris(Vec3d pos, Vec3d velocity, float size, int color) {
            this.pos = pos;
            this.velocity = velocity;
            this.size = size;
            this.color = color;
            this.yaw = random.nextFloat() * 360.0f;
            this.pitch = random.nextFloat() * 360.0f;
            this.roll = random.nextFloat() * 360.0f;
            this.rotSpeedYaw = (random.nextFloat() - 0.5f) * 35.0f;
            this.rotSpeedPitch = (random.nextFloat() - 0.5f) * 35.0f;
            this.rotSpeedRoll = (random.nextFloat() - 0.5f) * 35.0f;
        }
    }
}
