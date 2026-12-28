package daunleak.base.manager.rotation;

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
import net.minecraft.client.renderer.*;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.events.orbit.EventPriority;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.aura.GCD;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.player.MoveUtil;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

import static daunleak.base.utils.render.PipelineSnippets.MATRICES_PROJECTION_SNIPPET;
import static net.minecraft.util.Mth.wrapDegrees;

public class RotationProcess extends Component {

    public static RotationTask currentTask = RotationTask.IDLE;
    public static float currentYawSpeed;
    public static float currentPitchSpeed;
    public static float currentYawReturnSpeed;
    public static float currentPitchReturnSpeed;
    public static int currentPriority;
    public static int currentTimeout;
    public static int idleTicks;
    public static Rotation targetRotation;

    private static float lastServerYaw = 0;
    private static float lastServerPitch = 0;
    private static boolean hadRotations = false;

    public static boolean isRotating() {
        return !currentTask.equals(currentTask.IDLE);
    }

    private void resetRotation() {
        Rotation targetRotation = new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch);

        if (ServerUtil.isHolyWorld()) {
            stopRotation();
        } else {
            if (updateRotation(targetRotation, currentYawReturnSpeed, currentPitchReturnSpeed)) {
                stopRotation();
            }
        }
    }

    public static void resetParentTimeout() {
        currentTimeout = 0;
        currentTask = RotationTask.IDLE;
        currentPriority = 0;

        FreeLookUtil.setActive(false);
    }

    @EventHandler
    public void onEventMovement(EventMoveInput eventMoveInput) {

        if (currentTask.equals(RotationTask.RESET)) {
            MoveUtil.fixMovement(eventMoveInput, mc.player.getYRot(), mc.gameRenderer.mainCamera().yRot());
        }

    }

    @EventHandler
    public void onEvent(EventTick event) {

        if (currentTask.equals(RotationTask.AIM) && idleTicks > currentTimeout) {
            currentTask = (RotationTask.RESET);
        }

        if (currentTask.equals(RotationTask.RESET)) {
            if (ServerUtil.isHolyWorld() || ServerUtil.isCopyTime()) {
                stopRotation();
            } else {
                resetRotation();
            }
        }
        idleTicks++;
    }

    public static void applyRotationSnapback() {
        if (mc.player == null) return;

        if (!hadRotations) {
            return;
        }

        mc.player.setYRot(lastServerYaw);
        mc.player.setXRot(Mth.clamp(lastServerPitch, -90F, 90F));

        FreeLookUtil.freeYaw = lastServerYaw;
        FreeLookUtil.freePitch = lastServerPitch;

        hadRotations = false;
    }

    public static void update(Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed,
                              float pitchReturnSpeed, int timeout, int priority, boolean clientRotation) {
        if (currentPriority > priority) {
            return;
        }

        if (currentTask.equals(RotationTask.IDLE) && !clientRotation) {
            if (mc.player != null) {
                FreeLookUtil.freeYaw = mc.player.getYRot();
                FreeLookUtil.freePitch = mc.player.getXRot();
            }
            FreeLookUtil.active = true;
        }

        currentYawSpeed = yawSpeed;
        currentPitchSpeed = pitchSpeed;
        currentYawReturnSpeed = yawReturnSpeed;
        currentPitchReturnSpeed = pitchReturnSpeed;
        currentTimeout = timeout;
        currentPriority = priority;
        currentTask = RotationTask.AIM;
        targetRotation = target;

        lastServerYaw = target.yaw;
        lastServerPitch = target.pitch;
        hadRotations = true;

        updateRotation(target, yawSpeed, pitchSpeed);
    }

    public static void update(Rotation targetRotation, float turnSpeed, float returnSpeed, int timeout, int priority) {
        update(targetRotation, turnSpeed, turnSpeed, returnSpeed, returnSpeed, timeout, priority, false);
    }

    static boolean updateRotation(Rotation targetRotation, float yawSpeed, float pitchSpeed) {
        if (mc.player == null)
            return false;

        float currentYaw = mc.player.getYRot();
        float currentPitch = mc.player.getXRot();

        float pitchDelta = targetRotation.pitch - currentPitch;
        float yawDelta = wrapDegrees(targetRotation.yaw - currentYaw);

        float clampedYaw = Math.min(Math.abs(yawDelta), yawSpeed);
        float clampedPitch = Math.min(Math.abs(pitchDelta), pitchSpeed);

        float deltaYaw = GCD.getSensitivity(Mth.clamp(yawDelta, -clampedYaw, clampedYaw));
        float deltaPitch = GCD.getSensitivity(Mth.clamp(pitchDelta, -clampedPitch, clampedPitch));

        float newYaw = currentYaw + deltaYaw;
        float newPitch = Mth.clamp(currentPitch + deltaPitch, -90.0F, 90.0F);

        mc.player.setYRot(newYaw);
        mc.player.yHeadRot = newYaw;
        mc.player.yBodyRot = newYaw;
        mc.player.setXRot(newPitch);

        idleTicks = 0;
        return new Rotation(mc.player).getDelta(targetRotation) < 1F;
    }

    public void stopRotation() {
        currentTask = (RotationTask.IDLE);
        currentPriority = (0);
        FreeLookUtil.setActive(false);

    }

    public enum RotationTask {
        AIM,
        RESET,
        IDLE
    }

    private final ByteBufferBuilder boxAllocator = new ByteBufferBuilder(1 << 18);
    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxAllocator.clear();
    }
    private float animationNurik = 0.0F;
    private long currentTimeSpirits = 0;
    public LivingEntity target = null;
    public Animation alpha = new Animation();
    public Animation alpha_2 = new Animation();

    public static final RenderPipeline ROMB_ESP_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(MATRICES_PROJECTION_SNIPPET)
                    .withLocation("pipeline/wtex")
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .build()
    );
    public static final Function<Identifier, RenderType> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(ROMB_ESP_PIPELINE)
                        .withTexture("Sampler0", texture)
                        .sortOnUpload()
                        .createRenderSetup();
                return RenderType.create("wtex", setup);
            });
    private static final RenderPipeline RING_FILL_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "ring_esp_fill"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    private static final RenderPipeline RING_LINE_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "ring_esp_line"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.ALWAYS_PASS)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    private static final RenderType RING_FILL_LAYER = RenderType.create("ring_esp_fill",
            RenderSetup.builder(RING_FILL_PIPELINE).createRenderSetup());
    private static final RenderType RING_LINE_LAYER = RenderType.create("ring_esp_line",
            RenderSetup.builder(RING_LINE_PIPELINE).createRenderSetup());

    private interface JitterPreset {
        float getYaw(long time);
        float getPitch(long time);
    }
    private final JitterPreset[] jitterPresets = new JitterPreset[] {

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.sin(t / 80D) + Math.cos(t / 35D) * 0.35) * 13);
                }
                public float getPitch(long t) {
                    return (float) ((Math.cos(t / 95D) + Math.sin(t / 42D) * 0.4) * 11);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) (Math.sin(t / 55D + Math.sin(t / 350D)) * 15);
                }
                public float getPitch(long t) {
                    return (float) (Math.cos(t / 65D + Math.cos(t / 280D)) * 14);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.cos(t / 42D) * 0.7 + Math.sin(t / 120D)) * 17);
                }
                public float getPitch(long t) {
                    return (float) ((Math.sin(t / 58D) * 0.5 + Math.cos(t / 140D)) * 12);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) (Math.sin(t / 25D) * (9 + Math.sin(t / 300D) * 4));
                }
                public float getPitch(long t) {
                    return (float) (Math.cos(t / 48D) * (13 + Math.cos(t / 250D) * 3));
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.sin(t / 70D) + Math.sin(t / 17D) * 0.25) * 16);
                }
                public float getPitch(long t) {
                    return (float) ((Math.cos(t / 90D) + Math.cos(t / 23D) * 0.2) * 13);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.cos(t / 110D) * 0.8 + Math.sin(t / 38D) * 0.6) * 12);
                }
                public float getPitch(long t) {
                    return (float) ((Math.sin(t / 100D) * 0.7 + Math.cos(t / 29D) * 0.4) * 15);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) (Math.sin(t / 170D + 1.2) * 21);
                }
                public float getPitch(long t) {
                    return (float) ((Math.cos(t / 52D) + Math.sin(t / 240D)) * 10);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.cos(t / 36D) * 0.45 + Math.sin(t / 145D)) * 18);
                }
                public float getPitch(long t) {
                    return (float) ((Math.sin(t / 44D) * 0.35 + Math.cos(t / 180D)) * 14);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) (Math.sin(t / 60D + Math.cos(t / 180D)) * 14);
                }
                public float getPitch(long t) {
                    return (float) (Math.cos(t / 73D + Math.sin(t / 210D)) * 17);
                }
            },

            new JitterPreset() {
                public float getYaw(long t) {
                    return (float) ((Math.sin(t / 48D) * 0.9 + Math.cos(t / 140D) * 0.5) * 15);
                }
                public float getPitch(long t) {
                    return (float) ((Math.cos(t / 84D) * 0.8 + Math.sin(t / 32D) * 0.3) * 12);
                }
            },
    };

    private interface SpeedPreset {
        float getYawSpeed();
        float getPitchSpeed();
    }

    private final SpeedPreset[] speedPresets = new SpeedPreset[]{

            new SpeedPreset() {
                public float getYawSpeed() { return 40F; }
                public float getPitchSpeed() { return 12F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 55F; }
                public float getPitchSpeed() { return 15F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 30F; }
                public float getPitchSpeed() { return 10F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 48F; }
                public float getPitchSpeed() { return 18F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 60F; }
                public float getPitchSpeed() { return 14F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 35F; }
                public float getPitchSpeed() { return 16F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 50F; }
                public float getPitchSpeed() { return 13F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 44F; }
                public float getPitchSpeed() { return 17F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 58F; }
                public float getPitchSpeed() { return 11F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 32F; }
                public float getPitchSpeed() { return 19F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 46F; }
                public float getPitchSpeed() { return 12F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 53F; }
                public float getPitchSpeed() { return 15F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 37F; }
                public float getPitchSpeed() { return 18F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 42F; }
                public float getPitchSpeed() { return 13F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 57F; }
                public float getPitchSpeed() { return 16F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 34F; }
                public float getPitchSpeed() { return 11F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 49F; }
                public float getPitchSpeed() { return 20F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 62F; }
                public float getPitchSpeed() { return 14F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 39F; }
                public float getPitchSpeed() { return 17F; }
            },

            new SpeedPreset() {
                public float getYawSpeed() { return 52F; }
                public float getPitchSpeed() { return 12F; }
            }
    };

    private float currentSpeedYaw = 0;
    private float currentSpeedPitch = 0;

    float jitterIntensity = 0;

    private long jitterSwitchTime = ThreadLocalRandom.current().nextLong(1000L, 2001L);
    private long nextJitterSwitch = System.currentTimeMillis() + jitterSwitchTime;
    private int currentJitterPreset = 0;
    private int nextJitterPreset = 1;

    private long speedSwitchTime = ThreadLocalRandom.current().nextLong(2000L, 4001L);
    private long nextSpeedSwitch = System.currentTimeMillis() + speedSwitchTime;
    private int currentSpeedPreset = 0;
    private int nextSpeedPreset = 1;

    private static final long JITTER_SWITCH_TIME = 1000L;

    private float lastYawJitter;
    private float lastPitchJitter;

    private static final long SPEED_SWITCH_TIME = 2500L;

    private float lastYawSpeed;
    private float lastPitchSpeed;

    int tick;

    private void renderCorner(PoseStack matrices,
                              VertexConsumer consumer,
                              float x,
                              float y,
                              float rotation,
                              float scale,
                              int c1,
                              int c2,
                              int c3,
                              int c4,
                              float alpha) {

        matrices.pushPose();

        matrices.translate(x, y, 0);

        matrices.rotate(Axis.ZP.rotationDegrees(rotation));

        matrices.scale(scale * 0.6F , scale * 0.6F , 1F);

        Matrix4f mat = matrices.last().pose();

        drawGradientQuad(
                consumer,
                mat,
                c1,
                c2,
                c3,
                c4,
                (int)(255 * alpha)
        );

        matrices.popPose();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onEventMovement(EventRender3D e) {
        AttackAura aura = AttackAura.get();

        alpha.update();

        LivingEntity currentTarget = AttackAura.target;

        if (currentTarget != null) {
            target = currentTarget;
        }

        if (mc.level == null || mc.player == null) return;

        alpha.run(currentTarget != null ? 1 : 0, 0.2F, Easings.SINE_OUT);
        float alphaPC = alpha.get();

        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(boxAllocator);

    }

    private static void drawCubeFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.addVertex(m, -s,  s, -s).setColor(color); buf.addVertex(m,  s,  s, -s).setColor(color);
        buf.addVertex(m,  s,  s,  s).setColor(color); buf.addVertex(m, -s,  s,  s).setColor(color);

        buf.addVertex(m, -s, -s,  s).setColor(color); buf.addVertex(m,  s, -s,  s).setColor(color);
        buf.addVertex(m,  s, -s, -s).setColor(color); buf.addVertex(m, -s, -s, -s).setColor(color);

        buf.addVertex(m,  s, -s, -s).setColor(color); buf.addVertex(m,  s, -s,  s).setColor(color);
        buf.addVertex(m,  s,  s,  s).setColor(color); buf.addVertex(m,  s,  s, -s).setColor(color);

        buf.addVertex(m, -s, -s,  s).setColor(color); buf.addVertex(m, -s, -s, -s).setColor(color);
        buf.addVertex(m, -s,  s, -s).setColor(color); buf.addVertex(m, -s,  s,  s).setColor(color);

        buf.addVertex(m, -s, -s,  s).setColor(color); buf.addVertex(m,  s, -s,  s).setColor(color);
        buf.addVertex(m,  s,  s,  s).setColor(color); buf.addVertex(m, -s,  s,  s).setColor(color);

        buf.addVertex(m,  s, -s, -s).setColor(color); buf.addVertex(m, -s, -s, -s).setColor(color);
        buf.addVertex(m, -s,  s, -s).setColor(color); buf.addVertex(m,  s,  s, -s).setColor(color);
    }

    private static void drawCubeOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.addVertex(m, -s, -s, -s).setColor(color); buf.addVertex(m,  s, -s, -s).setColor(color);
        buf.addVertex(m,  s, -s, -s).setColor(color); buf.addVertex(m,  s, -s,  s).setColor(color);
        buf.addVertex(m,  s, -s,  s).setColor(color); buf.addVertex(m, -s, -s,  s).setColor(color);
        buf.addVertex(m, -s, -s,  s).setColor(color); buf.addVertex(m, -s, -s, -s).setColor(color);

        buf.addVertex(m, -s,  s, -s).setColor(color); buf.addVertex(m,  s,  s, -s).setColor(color);
        buf.addVertex(m,  s,  s, -s).setColor(color); buf.addVertex(m,  s,  s,  s).setColor(color);
        buf.addVertex(m,  s,  s,  s).setColor(color); buf.addVertex(m, -s,  s,  s).setColor(color);
        buf.addVertex(m, -s,  s,  s).setColor(color); buf.addVertex(m, -s,  s, -s).setColor(color);

        buf.addVertex(m, -s, -s, -s).setColor(color); buf.addVertex(m, -s,  s, -s).setColor(color);
        buf.addVertex(m,  s, -s, -s).setColor(color); buf.addVertex(m,  s,  s, -s).setColor(color);
        buf.addVertex(m,  s, -s,  s).setColor(color); buf.addVertex(m,  s,  s,  s).setColor(color);
        buf.addVertex(m, -s, -s,  s).setColor(color); buf.addVertex(m, -s,  s,  s).setColor(color);
    }

    private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix,int color,int color2,int color3,int color4, int alpha) {

        buffer.addVertex(matrix, -0.5f, -0.5f, 0.0f).setColor(ColorUtil.replAlpha(color, alpha)).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buffer.addVertex(matrix, 0.5f, -0.5f, 0.0f).setColor(ColorUtil.replAlpha(color2, alpha)).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buffer.addVertex(matrix, 0.5f, 0.5f, 0.0f).setColor(ColorUtil.replAlpha(color3, alpha)).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        buffer.addVertex(matrix, -0.5f, 0.5f, 0.0f).setColor(ColorUtil.replAlpha(color4, alpha)).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
    }

}
