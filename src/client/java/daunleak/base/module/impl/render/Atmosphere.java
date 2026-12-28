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
import com.mojang.math.Axis;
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
import net.minecraft.client.player.LocalPlayer;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableFeaturePlacerBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SmallDripleafBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.SporeBlossomBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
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
    private final ByteBufferBuilder particleBufferAllocator = new ByteBufferBuilder(1 << 13);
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
        daunleak.base.utils.render.RenderTargets.invalidateChunks(mc);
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
        float span = Mth.clamp(end / 8.0F, 5.0F, 60.0F);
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
            if (mc.getModelManager() != null) {
                BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(Blocks.SNOW_BLOCK.defaultBlockState());
                if (model != null) {
                    List<BlockStateModelPart> parts = new java.util.ArrayList<>();
                    model.collectParts(RandomSource.create(42L), parts);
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
                if (mc.getModelManager() != null) {
                    BlockState snowyState = Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyBlock.SNOWY, true);
                    BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(snowyState);
                    if (model != null) {
                        List<BlockStateModelPart> parts = new java.util.ArrayList<>();
                    model.collectParts(RandomSource.create(42L), parts);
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
                originalQuad.direction(),
                sideQuad.materialInfo()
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
                originalQuad.direction(),
                snow.materialInfo()
        );
    }

    public BakedQuad getAtmosphereQuad(BlockState state, BlockAndTintGetter world, BlockPos pos, BakedQuad quad) {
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

            Direction face = quad.direction();
            if (face == Direction.UP) {
                if (world != null && pos != null) {
                    BlockState above = world.getBlockState(pos.above());
                    if (above != null && above.isSolidRender()) {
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

    public int getCustomBlockColor(BlockState state, BlockAndTintGetter world, BlockPos pos, int tintIndex) {
        if (state == null) return 0;
        int vibe = getVibeIndex();

        Block block = state.getBlock();
        if (block instanceof LeavesBlock || block instanceof VegetationBlock || block instanceof DoublePlantBlock
                || block instanceof VineBlock || block instanceof BonemealableFeaturePlacerBlock || block instanceof CarpetBlock
                || block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooStalkBlock
                || block instanceof BambooSaplingBlock || block instanceof LilyPadBlock
                || block instanceof BigDripleafBlock || block instanceof SmallDripleafBlock
                || block instanceof SporeBlossomBlock) {
            return getFoliageColor();
        }

        if (block instanceof GrassBlock) {
            return getGrassColor();
        }

        if (block instanceof LiquidBlock) {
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

        if (!this.particles.getValue() || mc.level == null || mc.player == null) {
            return;
        }

        LocalPlayer player = mc.player;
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

                Vec3 pos = new Vec3(px, py, pz);
                Vec3 vel;
                int color;
                float size;
                boolean isRain = false;

                switch (vibe) {
                    case 1 -> { // Summer: floating glowing sun motes
                        vel = new Vec3(MathUtil.randomValue(-0.015, 0.015), MathUtil.randomValue(0.01, 0.03), MathUtil.randomValue(-0.015, 0.015));
                        color = ColorUtil.getColor(255, 235, 140, 220);
                        size = 0.08F + (float) Math.random() * 0.06F;
                    }
                    case 2 -> { // Autumn: falling orange leaves
                        vel = new Vec3(MathUtil.randomValue(-0.03, 0.03) + 0.02, MathUtil.randomValue(-0.05, -0.02), MathUtil.randomValue(-0.03, 0.03));
                        int[] autumnCols = {0xFFEA580C, 0xFFF59E0B, 0xFFDC2626, 0xFFD97706};
                        color = autumnCols[MathUtil.randomInt(0, autumnCols.length - 1)];
                        size = 0.12F + (float) Math.random() * 0.08F;
                    }
                    case 3 -> { // Spring: fast falling rain droplets
                        vel = new Vec3(MathUtil.randomValue(-0.03, 0.03), MathUtil.randomValue(-0.80, -0.95), MathUtil.randomValue(-0.03, 0.03));
                        color = ColorUtil.getColor(180, 215, 255, 190);
                        size = 0.22F + (float) Math.random() * 0.10F;
                        isRain = true;
                    }
                    default -> { // Winter: falling snowflakes all around player
                        vel = new Vec3(MathUtil.randomValue(-0.02, 0.02), MathUtil.randomValue(-0.07, -0.03), MathUtil.randomValue(-0.02, 0.02));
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
            boolean tooFar = (player.distanceToSqr(p.pos) > 676.0); // > 26 blocks
            if ((tooLow || expired) && p.isRain && Math.random() < 0.35) {
                // Spawn ripple splash on ground
                double floorY = Math.floor(p.pos.y) + 0.02;
                if (Math.abs(p.pos.y - floorY) < 1.5) {
                    this.groundRipples.add(new GroundRipple(new Vec3(p.pos.x, floorY, p.pos.z), now));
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

        PoseStack matrix = event.getMatrixStack();
        long now = System.nanoTime();
        double deltaTime = (now - this.lastTimeNanos) / 1_000_000_000.0;
        this.lastTimeNanos = now;

        matrix.pushPose();
        MultiBufferSource.BufferSource immediate = MultiBufferSource.immediate(this.particleBufferAllocator);

        int vibe = getVibeIndex();
        Identifier texture = switch (vibe) {
            case 1 -> Identifier.fromNamespaceAndPath("client", "textures/particles/glow.png");
            case 2 -> Identifier.fromNamespaceAndPath("client", "textures/particles/pumpkin.png");
            case 3 -> Identifier.fromNamespaceAndPath("client", "textures/particles/sparkle.png");
            default -> Identifier.fromNamespaceAndPath("client", "textures/particles/snowflake.png");
        };

        RenderType layer = PARTICLE_LAYER.apply(texture);
        VertexConsumer buffer = immediate.getBuffer(layer);

        for (AmbientParticle p : this.ambientParticles) {
            p.update(deltaTime);

            long age = System.currentTimeMillis() - p.spawnTime;
            long maxLife = p.isRain ? 2000L : 8000L;
            float lifeProgress = (float) age / (float) maxLife;
            float alphaFactor = (float) Math.sin(Mth.clamp(lifeProgress, 0.0F, 1.0F) * Math.PI);
            int alpha = (int) (255 * alphaFactor);
            if (alpha <= 0) continue;

            int col = ColorUtil.replAlpha(p.color, alpha);

            matrix.pushPose();
            setupOrientationMatrix(matrix, p.pos.x, p.pos.y, p.pos.z);
            matrix.rotate(mc.gameRenderer.mainCamera().rotation());

            if (!p.isRain) {
                matrix.rotate(Axis.ZP.rotationDegrees(p.rotation));
                PoseStack.Pose entry = matrix.last();
                drawParticleQuad(buffer, entry.pose(), entry.normal(), -p.size, -p.size, p.size * 2, p.size * 2, col, alpha);
            } else {
                // Rain streak
                PoseStack.Pose entry = matrix.last();
                drawRainStreak(buffer, entry.pose(), entry.normal(), 0, -p.size, 0.035F, p.size * 2.2F, col, alpha);
            }

            matrix.popPose();
        }

        // Draw ground ripple splashes for rain
        if (vibe == 3 && !this.groundRipples.isEmpty()) {
            RenderType rippleLayer = PARTICLE_LAYER.apply(Identifier.fromNamespaceAndPath("client", "textures/particles/circle.png"));
            VertexConsumer ripBuffer = immediate.getBuffer(rippleLayer);
            long currentTime = System.currentTimeMillis();

            for (GroundRipple r : this.groundRipples) {
                long age = currentTime - r.spawnTime;
                float progress = Mth.clamp((float) age / 350.0F, 0.0F, 1.0F);
                float radius = 0.06F + progress * 0.32F;
                int alpha = (int) ((1.0F - progress) * 180);
                if (alpha <= 0) continue;

                int ripColor = ColorUtil.getColor(190, 225, 255, alpha);

                matrix.pushPose();
                setupOrientationMatrix(matrix, r.pos.x, r.pos.y, r.pos.z);
                PoseStack.Pose entry = matrix.last();
                drawHorizontalQuad(ripBuffer, entry.pose(), entry.normal(), -radius, -radius, radius * 2, radius * 2, ripColor, alpha);
                matrix.popPose();
            }
        }

        immediate.endBatch();
        matrix.popPose();
    }

    private static final RenderPipeline TEXTURED_PARTICLES_PIPELINE = daunleak.base.utils.render.PipelineBuilder.register(
            daunleak.base.utils.render.PipelineBuilder.builder(daunleak.base.utils.render.PipelineSnippets.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("client", "pipeline/world/atmosphere_particles"))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(CompareOp.LESS_THAN_OR_EQUAL)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final Function<Identifier, RenderType> PARTICLE_LAYER =
            Util.memoize(tex -> {
                RenderSetup setup = RenderSetup.builder(TEXTURED_PARTICLES_PIPELINE)
                        .withTexture("Sampler0", tex)
                        .sortOnUpload()
                        .createRenderSetup();
                return RenderType.create("atmosphere_part", setup);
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

        buffer.addVertex(matrix, x1, y1, 0.0f).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y1, 0.0f).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y2, 0.0f).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x1, y2, 0.0f).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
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

        buffer.addVertex(matrix, x1, y1, 0.0f).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y1, 0.0f).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x2, y2, 0.0f).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.addVertex(matrix, x1, y2, 0.0f).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
    }

    private void drawHorizontalQuad(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, float x, float z, float width, float depth, int color, int alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        float x1 = x;
        float z1 = z;
        float x2 = x + width;
        float z2 = z + depth;

        buffer.addVertex(matrix, x1, 0.0f, z1).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0.0f, 1.0f, 0.0f);
        buffer.addVertex(matrix, x1, 0.0f, z2).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0.0f, 1.0f, 0.0f);
        buffer.addVertex(matrix, x2, 0.0f, z2).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0.0f, 1.0f, 0.0f);
        buffer.addVertex(matrix, x2, 0.0f, z1).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0.0f, 1.0f, 0.0f);
    }

    public static void setupOrientationMatrix(PoseStack matrix, double x, double y, double z) {
        final Vec3 renderPos = mc.getEntityRenderDispatcher().camera.position();
        matrix.translate(x - renderPos.x, y - renderPos.y, z - renderPos.z);
    }

    private static class AmbientParticle {
        Vec3 pos;
        Vec3 vel;
        final int color;
        final float size;
        final long spawnTime;
        float rotation;
        final float rotSpeed;
        final boolean isRain;

        AmbientParticle(Vec3 pos, Vec3 vel, int color, float size, long spawnTime, boolean isRain) {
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
            pos = pos.add(vel.scale(ticks));
            if (!isRain) {
                rotation += rotSpeed * deltaTime;
            }
        }
    }

    private static class GroundRipple {
        final Vec3 pos;
        final long spawnTime;

        GroundRipple(Vec3 pos, long spawnTime) {
            this.pos = pos;
            this.spawnTime = spawnTime;
        }
    }
}
