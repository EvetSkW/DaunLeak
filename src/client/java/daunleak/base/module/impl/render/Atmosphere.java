package daunleak.base.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.FogEvent;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.render.AtmospherePipeline;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.GrassBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.block.SnowyBlock;
import net.minecraft.block.MossBlock;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.BambooBlock;
import net.minecraft.block.BambooShootBlock;
import net.minecraft.block.LilyPadBlock;
import net.minecraft.block.BigDripleafBlock;
import net.minecraft.block.SmallDripleafBlock;
import net.minecraft.block.SporeBlossomBlock;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

@ModuleInfo(
        name = "Atmosphere",
        desc = "Кастомная атмосфера мира: Зимняя, Летняя, Осенняя, Весенняя со своими шейдерами, лужами и снегом",
        category = Category.RENDER
)
public class Atmosphere extends Module {

    public static Atmosphere get() {
        return Instance.get(Atmosphere.class);
    }

    public static Atmosphere getInstance() {
        return get();
    }

    public static final String VIBE_WINTER = "Зимний";
    public static final String VIBE_SUMMER = "Летний";
    public static final String VIBE_AUTUMN = "Осенний";
    public static final String VIBE_SPRING = "Весенний";

    public final ModeSetting vibeMode = new ModeSetting(
            this,
            "Вайб",
            VIBE_WINTER,
            VIBE_WINTER,
            VIBE_SUMMER,
            VIBE_AUTUMN,
            VIBE_SPRING
    );

    public final SliderSetting shaderStrength = new SliderSetting(
            this,
            "Сила шейдера",
            1.0F,
            0.1F,
            2.0F,
            0.05F
    );

    public final BooleanSetting changeColors = new BooleanSetting(
            this,
            "Цвета блоков",
            true
    );

    public final BooleanSetting changeFog = new BooleanSetting(
            this,
            "Кастомный туман",
            true
    );

    public final SliderSetting fogDistance = new SliderSetting(
            this,
            "Дистанция тумана",
            90.0F,
            20.0F,
            250.0F,
            5.0F
    ).setVisible(() -> this.changeFog.getValue());

    public final BooleanSetting changeSky = new BooleanSetting(
            this,
            "Кастомное небо",
            true
    );

    public final BooleanSetting vignette = new BooleanSetting(
            this,
            "Виньетка",
            true
    );

    public final BooleanSetting bloom = new BooleanSetting(
            this,
            "Свечение",
            true
    );

    public final BooleanSetting particles = new BooleanSetting(
            this,
            "Частицы атмосферы",
            true
    );

    public final SliderSetting particleAmount = new SliderSetting(
            this,
            "Количество частиц",
            50.0F,
            5.0F,
            160.0F,
            5.0F
    ).setVisible(() -> this.particles.getValue());

    private final List<AmbientParticle> ambientParticles = new ArrayList<>();
    private final List<GroundRipple> groundRipples = new ArrayList<>();
    private final BufferAllocator particleBufferAllocator = new BufferAllocator(1 << 13);
    private long lastTimeNanos = System.nanoTime();
    private String lastVibe = "";
    private long startTimeMillis = System.currentTimeMillis();

    private BakedQuad snowQuadCache = null;
    private final BakedQuad[] snowySideQuadCache = new BakedQuad[6];

    public Atmosphere() {
        this.startTimeMillis = System.currentTimeMillis();
    }

    @Override
    protected void onEnable() {
        this.startTimeMillis = System.currentTimeMillis();
        clearState();
        reloadWorldRender();
    }

    @Override
    protected void onDisable() {
        clearState();
        AtmospherePipeline.close();
        reloadWorldRender();
    }

    private void clearState() {
        this.ambientParticles.clear();
        this.groundRipples.clear();
        this.snowQuadCache = null;
        Arrays.fill(this.snowySideQuadCache, null);
    }

    private void reloadWorldRender() {
        clearState();
        if (mc.worldRenderer != null) {
            try {
                mc.worldRenderer.reload();
            } catch (Exception ignored) {}
        }
    }

    public int getVibeIndex() {
        String current = this.vibeMode.getValue();
        return switch (current) {
            case VIBE_SUMMER -> 1;
            case VIBE_AUTUMN -> 2;
            case VIBE_SPRING -> 3;
            default -> 0; // Winter
        };
    }

    public int getGrassColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF35E035; // Summer: vibrant lush green
            case 2 -> 0xFFE08226; // Autumn: golden amber grass
            case 3 -> 0xFF4ADE80; // Spring: fresh wet spring green
            default -> 0xFFFFFFFF; // Winter: pure snow white
        };
    }

    public int getFoliageColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF22C55E; // Summer: rich vibrant emerald foliage
            case 2 -> 0xFFEA580C; // Autumn: radiant orange leaves
            case 3 -> 0xFF22C55E; // Spring: rain-washed vibrant emerald leaves
            default -> 0xFFF8FCFF; // Winter: frosty snow-covered white leaves
        };
    }

    public int getBirchColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF4ADE80; // Summer: bright birch green
            case 2 -> 0xFFF59E0B; // Autumn: golden yellow birch
            case 3 -> 0xFF86EFAC; // Spring: fresh birch green
            default -> 0xFFFFFFFF; // Winter: snow white birch
        };
    }

    public int getSpruceColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF15803D; // Summer: deep spruce green
            case 2 -> 0xFFC2410C; // Autumn: auburn / burnt orange spruce
            case 3 -> 0xFF166534; // Spring: deep fresh spruce
            default -> 0xFFE5F0FA; // Winter: frosty ice spruce
        };
    }

    public int getWaterColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF06B6D4; // Summer: tropical cyan water
            case 2 -> 0xFF0F766E; // Autumn: deep amber-cyan autumn water
            case 3 -> 0xFF38BDF8; // Spring: crystal clear rain aqua
            default -> 0xFF93C5FD; // Winter: pale frozen arctic blue
        };
    }

    public int getSkyColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF38BDF8; // Summer: bright sunny blue sky
            case 2 -> 0xFFF59E0B; // Autumn: warm sunset amber sky
            case 3 -> 0xFF94A3B8; // Spring: soft overcast rain sky
            default -> 0xFFBFDBFE; // Winter: cold blizzard mist sky
        };
    }

    public int getFogColor() {
        return switch (getVibeIndex()) {
            case 1 -> 0xFF60A5FA; // Summer: sunny azure fog
            case 2 -> 0xFFD97706; // Autumn: golden sunset fog
            case 3 -> 0xFF94A3B8; // Spring: misty wet rain fog
            default -> 0xFFDCE8F5; // Winter: crisp snowy white fog
        };
    }

    public void applyFog(FogData fog) {
        float end = this.fogDistance.getValue();
        float span = MathHelper.clamp(end / 8.0F, 5.0F, 60.0F);
        float start = Math.max(0.0F, end - span);
        fog.environmentalStart = start;
        fog.environmentalEnd = end;
        fog.skyEnd = end;
        fog.cloudEnd = end;
    }

    @EventHandler
    public void onFog(FogEvent e) {
        if (!this.isEnabled() || !this.changeFog.getValue()) return;
        e.setDistance(this.fogDistance.getValue());
        e.setColor(getFogColor());
        e.cancel();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        clearState();
        this.particleBufferAllocator.clear();
    }

    public BakedQuad getSnowQuad() {
        if (snowQuadCache != null) return snowQuadCache;
        try {
            if (mc.getBlockRenderManager() != null) {
                BlockStateModel model = mc.getBlockRenderManager().getModel(Blocks.SNOW_BLOCK.getDefaultState());
                if (model != null) {
                    List<BlockModelPart> parts = model.getParts(Random.create(42L));
                    if (parts != null && !parts.isEmpty()) {
                        List<BakedQuad> quads = parts.getFirst().getQuads(Direction.UP);
                        if (quads != null && !quads.isEmpty()) {
                            snowQuadCache = quads.getFirst();
                            return snowQuadCache;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public BakedQuad getSnowySideQuad(BakedQuad originalQuad, Direction face) {
        if (face == null) return originalQuad;
        int idx = face.ordinal();
        BakedQuad sideQuad = (idx >= 0 && idx < snowySideQuadCache.length) ? snowySideQuadCache[idx] : null;
        if (sideQuad == null) {
            try {
                if (mc.getBlockRenderManager() != null) {
                    BlockState snowyState = Blocks.GRASS_BLOCK.getDefaultState().with(SnowyBlock.SNOWY, true);
                    BlockStateModel model = mc.getBlockRenderManager().getModel(snowyState);
                    if (model != null) {
                        List<BlockModelPart> parts = model.getParts(Random.create(42L));
                        if (parts != null && !parts.isEmpty()) {
                            List<BakedQuad> quads = parts.getFirst().getQuads(face);
                            if (quads != null && !quads.isEmpty()) {
                                sideQuad = quads.getFirst();
                                if (idx >= 0 && idx < snowySideQuadCache.length) {
                                    snowySideQuadCache[idx] = sideQuad;
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        if (sideQuad == null) return originalQuad;

        return new BakedQuad(
                originalQuad.position0(),
                originalQuad.position1(),
                originalQuad.position2(),
                originalQuad.position3(),
                sideQuad.packedUV0(),
                sideQuad.packedUV1(),
                sideQuad.packedUV2(),
                sideQuad.packedUV3(),
                -1,
                originalQuad.face(),
                sideQuad.sprite(),
                originalQuad.shade(),
                originalQuad.lightEmission()
        );
    }

    public BakedQuad getSnowCoveredQuad(BakedQuad originalQuad) {
        BakedQuad snow = getSnowQuad();
        if (snow == null) return originalQuad;
        return new BakedQuad(
                originalQuad.position0(),
                originalQuad.position1(),
                originalQuad.position2(),
                originalQuad.position3(),
                snow.packedUV0(),
                snow.packedUV1(),
                snow.packedUV2(),
                snow.packedUV3(),
                -1,
                originalQuad.face(),
                snow.sprite(),
                originalQuad.shade(),
                originalQuad.lightEmission()
        );
    }

    public BakedQuad getAtmosphereQuad(BlockState state, BlockRenderView world, BlockPos pos, BakedQuad quad) {
        if (!this.isEnabled() || !this.changeColors.getValue() || quad == null || state == null) {
            return quad;
        }

        int vibe = getVibeIndex();
        if (vibe == 0) { // Winter: all blocks covered in snow
            Block block = state.getBlock();
            if (block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR
                    || block == Blocks.SNOW || block == Blocks.SNOW_BLOCK || block == Blocks.POWDER_SNOW) {
                return quad;
            }

            Direction face = quad.face();
            if (face == Direction.UP) {
                if (world != null && pos != null) {
                    BlockState above = world.getBlockState(pos.up());
                    if (above != null && above.isOpaqueFullCube()) {
                        return quad;
                    }
                }
                return getSnowCoveredQuad(quad);
            } else if (face != Direction.DOWN && face != null) {
                if (block instanceof GrassBlock || block instanceof SnowyBlock) {
                    return getSnowySideQuad(quad, face);
                }
            }
        }
        return quad;
    }

    public int getCustomBlockColor(BlockState state, BlockRenderView world, BlockPos pos, int tintIndex) {
        if (state == null) return 0;
        int vibe = getVibeIndex();

        Block block = state.getBlock();
        if (block instanceof LeavesBlock || block instanceof PlantBlock || block instanceof TallPlantBlock
                || block instanceof VineBlock || block instanceof MossBlock || block instanceof CarpetBlock
                || block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooBlock
                || block instanceof BambooShootBlock || block instanceof LilyPadBlock
                || block instanceof BigDripleafBlock || block instanceof SmallDripleafBlock
                || block instanceof SporeBlossomBlock) {
            return getFoliageColor();
        }

        if (block instanceof GrassBlock) {
            return getGrassColor();
        }

        if (block instanceof FluidBlock) {
            return getWaterColor();
        }

        if (vibe == 0) { // Winter: all other blocks return full bright tint
            return 0xFFFFFFFF;
        } else if (vibe == 2) {
            return 0xFFF5E6D3;
        }

        return 0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!this.isEnabled()) return;

        String currentVibe = this.vibeMode.getValue();
        if (!currentVibe.equals(this.lastVibe)) {
            this.lastVibe = currentVibe;
            clearState();
            reloadWorldRender();
        }

        if (!this.particles.getValue() || mc.world == null || mc.player == null) {
            return;
        }

        ClientPlayerEntity player = mc.player;
        int maxParticles = this.particleAmount.getValue().intValue();

        if (this.ambientParticles.size() < maxParticles) {
            int toSpawn = Math.min(10, maxParticles - this.ambientParticles.size());
            int vibe = getVibeIndex();

            for (int i = 0; i < toSpawn; i++) {
                double angle = Math.random() * Math.PI * 2.0;
                double dist = 1.0 + Math.random() * 20.0;
                double px = player.getX() + Math.cos(angle) * dist;
                double pz = player.getZ() + Math.sin(angle) * dist;
                double py = player.getY() + MathUtil.randomValue(-1.0, 16.0);

                Vec3d pos = new Vec3d(px, py, pz);
                Vec3d vel;
                int color;
                float size;
                boolean isRain = false;

                switch (vibe) {
                    case 1 -> { // Summer: floating glowing sun motes
                        vel = new Vec3d(MathUtil.randomValue(-0.015, 0.015), MathUtil.randomValue(0.01, 0.03), MathUtil.randomValue(-0.015, 0.015));
                        color = ColorUtil.getColor(255, 235, 140, 220);
                        size = 0.08F + (float) Math.random() * 0.06F;
                    }
                    case 2 -> { // Autumn: falling orange leaves
                        vel = new Vec3d(MathUtil.randomValue(-0.03, 0.03) + 0.02, MathUtil.randomValue(-0.05, -0.02), MathUtil.randomValue(-0.03, 0.03));
                        int[] autumnCols = {0xFFEA580C, 0xFFF59E0B, 0xFFDC2626, 0xFFD97706};
                        color = autumnCols[MathUtil.randomInt(0, autumnCols.length - 1)];
                        size = 0.12F + (float) Math.random() * 0.08F;
                    }
                    case 3 -> { // Spring: fast falling rain droplets
                        vel = new Vec3d(MathUtil.randomValue(-0.03, 0.03), MathUtil.randomValue(-0.80, -0.95), MathUtil.randomValue(-0.03, 0.03));
                        color = ColorUtil.getColor(180, 215, 255, 190);
                        size = 0.22F + (float) Math.random() * 0.10F;
                        isRain = true;
                    }
                    default -> { // Winter: falling snowflakes all around player
                        vel = new Vec3d(MathUtil.randomValue(-0.02, 0.02), MathUtil.randomValue(-0.07, -0.03), MathUtil.randomValue(-0.02, 0.02));
                        color = ColorUtil.getColor(245, 250, 255, 245);
                        size = 0.08F + (float) Math.random() * 0.07F;
                    }
                }

                this.ambientParticles.add(new AmbientParticle(pos, vel, color, size, System.currentTimeMillis(), isRain));
            }
        }

        long now = System.currentTimeMillis();
        this.ambientParticles.removeIf(p -> {
            boolean expired = (now - p.spawnTime > (p.isRain ? 2500 : 9000));
            boolean tooLow = (p.pos.y < player.getY() - 3.0);
            boolean tooFar = (player.squaredDistanceTo(p.pos) > 676.0); // > 26 blocks
            if ((tooLow || expired) && p.isRain && Math.random() < 0.35) {
                // Spawn ripple splash on ground
                double floorY = Math.floor(p.pos.y) + 0.02;
                if (Math.abs(p.pos.y - floorY) < 1.5) {
                    this.groundRipples.add(new GroundRipple(new Vec3d(p.pos.x, floorY, p.pos.z), now));
                }
            }
            return expired || tooLow || tooFar;
        });

        this.groundRipples.removeIf(r -> (now - r.spawnTime > 400));
    }

    public void renderShader() {
        if (!this.isEnabled()) return;

        float time = (float) ((System.currentTimeMillis() - this.startTimeMillis) / 1000.0);
        float mode = (float) getVibeIndex();
        float strength = this.shaderStrength.getValue();
        boolean vig = this.vignette.getValue();
        boolean blm = this.bloom.getValue();
        boolean part = this.particles.getValue();

        AtmospherePipeline.draw(time, mode, strength, vig, blm, part);
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!this.isEnabled() || !this.particles.getValue() || (this.ambientParticles.isEmpty() && this.groundRipples.isEmpty())) {
            return;
        }

        MatrixStack matrix = event.getMatrixStack();
        long now = System.nanoTime();
        double deltaTime = (now - this.lastTimeNanos) / 1_000_000_000.0;
        this.lastTimeNanos = now;

        matrix.push();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(this.particleBufferAllocator);

        int vibe = getVibeIndex();
        Identifier texture = switch (vibe) {
            case 1 -> Identifier.of("client", "textures/particles/glow.png");
            case 2 -> Identifier.of("client", "textures/particles/pumpkin.png");
            case 3 -> Identifier.of("client", "textures/particles/sparkle.png");
            default -> Identifier.of("client", "textures/particles/snowflake.png");
        };

        RenderLayer layer = PARTICLE_LAYER.apply(texture);
        VertexConsumer buffer = immediate.getBuffer(layer);

        for (AmbientParticle p : this.ambientParticles) {
            p.update(deltaTime);

            long age = System.currentTimeMillis() - p.spawnTime;
            long maxLife = p.isRain ? 2000L : 8000L;
            float lifeProgress = (float) age / (float) maxLife;
            float alphaFactor = (float) Math.sin(MathHelper.clamp(lifeProgress, 0.0F, 1.0F) * Math.PI);
            int alpha = (int) (255 * alphaFactor);
            if (alpha <= 0) continue;

            int col = ColorUtil.replAlpha(p.color, alpha);

            matrix.push();
            setupOrientationMatrix(matrix, p.pos.x, p.pos.y, p.pos.z);
            matrix.multiply(mc.gameRenderer.getCamera().getRotation());

            if (!p.isRain) {
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(p.rotation));
                MatrixStack.Entry entry = matrix.peek();
                drawParticleQuad(buffer, entry.getPositionMatrix(), entry.getNormalMatrix(), -p.size, -p.size, p.size * 2, p.size * 2, col, alpha);
            } else {
                // Rain streak
                MatrixStack.Entry entry = matrix.peek();
                drawRainStreak(buffer, entry.getPositionMatrix(), entry.getNormalMatrix(), 0, -p.size, 0.035F, p.size * 2.2F, col, alpha);
            }

            matrix.pop();
        }

        // Draw ground ripple splashes for rain
        if (vibe == 3 && !this.groundRipples.isEmpty()) {
            RenderLayer rippleLayer = PARTICLE_LAYER.apply(Identifier.of("client", "textures/particles/circle.png"));
            VertexConsumer ripBuffer = immediate.getBuffer(rippleLayer);
            long currentTime = System.currentTimeMillis();

            for (GroundRipple r : this.groundRipples) {
                long age = currentTime - r.spawnTime;
                float progress = MathHelper.clamp((float) age / 350.0F, 0.0F, 1.0F);
                float radius = 0.06F + progress * 0.32F;
                int alpha = (int) ((1.0F - progress) * 180);
                if (alpha <= 0) continue;

                int ripColor = ColorUtil.getColor(190, 225, 255, alpha);

                matrix.push();
                setupOrientationMatrix(matrix, r.pos.x, r.pos.y, r.pos.z);
                MatrixStack.Entry entry = matrix.peek();
                drawHorizontalQuad(ripBuffer, entry.getPositionMatrix(), entry.getNormalMatrix(), -radius, -radius, radius * 2, radius * 2, ripColor, alpha);
                matrix.pop();
            }
        }

        immediate.draw();
        matrix.pop();
    }

    private static final RenderPipeline TEXTURED_PARTICLES_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/world/atmosphere_particles"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final Function<Identifier, RenderLayer> PARTICLE_LAYER =
            Util.memoize(tex -> {
                RenderSetup setup = RenderSetup.builder(TEXTURED_PARTICLES_PIPELINE)
                        .texture("Sampler0", tex)
                        .translucent()
                        .expectedBufferSize(2048)
                        .build();
                return RenderLayer.of("atmosphere_part", setup);
            });

    private static final Vector3f REUSABLE_NORMAL = new Vector3f(0, 0, 1);

    private void drawParticleQuad(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float y, float width, float height, int color, int alpha) {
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

        buffer.vertex(matrix, x1, y1, 0.0f).color(r, g, b, alpha).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x2, y1, 0.0f).color(r, g, b, alpha).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x2, y2, 0.0f).color(r, g, b, alpha).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x1, y2, 0.0f).color(r, g, b, alpha).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
    }

    private void drawRainStreak(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float y, float width, float height, int color, int alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        REUSABLE_NORMAL.set(0, 0, 1);
        normalMatrix.transform(REUSABLE_NORMAL);
        REUSABLE_NORMAL.normalize();

        float x1 = x - width / 2.0f;
        float x2 = x + width / 2.0f;
        float y1 = y;
        float y2 = y + height;

        buffer.vertex(matrix, x1, y1, 0.0f).color(r, g, b, alpha).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x2, y1, 0.0f).color(r, g, b, alpha).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x2, y2, 0.0f).color(r, g, b, alpha).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(matrix, x1, y2, 0.0f).color(r, g, b, alpha).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
    }

    private void drawHorizontalQuad(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float z, float width, float depth, int color, int alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        float x1 = x;
        float z1 = z;
        float x2 = x + width;
        float z2 = z + depth;

        buffer.vertex(matrix, x1, 0.0f, z1).color(r, g, b, alpha).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0.0f, 1.0f, 0.0f);
        buffer.vertex(matrix, x1, 0.0f, z2).color(r, g, b, alpha).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0.0f, 1.0f, 0.0f);
        buffer.vertex(matrix, x2, 0.0f, z2).color(r, g, b, alpha).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0.0f, 1.0f, 0.0f);
        buffer.vertex(matrix, x2, 0.0f, z1).color(r, g, b, alpha).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0.0f, 1.0f, 0.0f);
    }

    public static void setupOrientationMatrix(MatrixStack matrix, double x, double y, double z) {
        final Vec3d renderPos = mc.getEntityRenderDispatcher().camera.getCameraPos();
        matrix.translate(x - renderPos.x, y - renderPos.y, z - renderPos.z);
    }

    private static class AmbientParticle {
        Vec3d pos;
        Vec3d vel;
        final int color;
        final float size;
        final long spawnTime;
        float rotation;
        final float rotSpeed;
        final boolean isRain;

        AmbientParticle(Vec3d pos, Vec3d vel, int color, float size, long spawnTime, boolean isRain) {
            this.pos = pos;
            this.vel = vel;
            this.color = color;
            this.size = size;
            this.spawnTime = spawnTime;
            this.isRain = isRain;
            this.rotation = (float) (Math.random() * 360.0);
            this.rotSpeed = (float) ((Math.random() - 0.5) * 60.0);
        }

        void update(double deltaTime) {
            double ticks = deltaTime * 60.0;
            pos = pos.add(vel.multiply(ticks));
            if (!isRain) {
                rotation += rotSpeed * deltaTime;
            }
        }
    }

    private static class GroundRipple {
        final Vec3d pos;
        final long spawnTime;

        GroundRipple(Vec3d pos, long spawnTime) {
            this.pos = pos;
            this.spawnTime = spawnTime;
        }
    }
}
