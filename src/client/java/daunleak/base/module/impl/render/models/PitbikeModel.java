package daunleak.base.module.impl.render.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class PitbikeModel {

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/cosmetic_pitbike.png");

    // UV Atlas coordinates (128x128 texture)
    private static final int PLASTICS_U = 0,   PLASTICS_V = 0;   // KAYO Lime Green Plastics & Decals
    private static final int SEAT_U     = 64,  SEAT_V     = 0;   // Black Gripper Seat with Green Accents
    private static final int TIRE_U     = 0,   TIRE_V     = 32;  // Black Rims & Knobby Dirt Tires
    private static final int ENGINE_U   = 64,  ENGINE_V   = 32;  // YX140 Horizontal Engine, Fins & Red Pod Filter
    private static final int FRAME_U    = 0,   FRAME_V    = 64;  // Black Steel Cradle Frame & Stunt 12-Bar
    private static final int FORKS_U    = 64,  FORKS_V    = 64;  // USD Inverted Forks & Sport Muffler
    private static final int SWINGARM_U = 0,   SWINGARM_V = 96;  // Aluminum Swingarm, Steel Chain & Spokes
    private static final int DETAILS_U  = 64,  DETAILS_V  = 96;  // Red Racing Shock, Brake Discs & White #7

    // Compact KAYO Pitbike Dimensions (14"/12" wheels, low compact wheelbase)
    public static final float GROUND = 24.0f;
    public static final float WHEEL_RADIUS = 4.2f;
    public static final float FRONT_AXLE_Z = -12.0f;
    public static final float REAR_AXLE_Z  = 10.5f;

    private final ModelPart root;
    private final ModelPart frontWheel;
    private final ModelPart rearWheel;

    public PitbikeModel() {
        this.root = createModelData().bakeRoot();
        this.frontWheel = root.getChild("front_wheel");
        this.rearWheel  = root.getChild("rear_wheel");
    }

    private static float y(float heightAboveGround) {
        return GROUND - heightAboveGround;
    }

    public static LayerDefinition createModelData() {
        MeshDefinition data = new MeshDefinition();
        PartDefinition root = data.getRoot();

        // 1. Black Steel Perimeter Cradle Frame, Skidplate, Stunt 12-O'Clock Bar & Footpegs
        buildChassis(root);

        // 2. YX140 Horizontal Pitbike Engine (Forward cylinder with silver cooling fins, red foam pod filter, kickstarter)
        buildHorizontalEngine(root);

        // 3. High-Mounted Pitbike Stunt Exhaust (Header pipe hugging cylinder, aluminum sport muffler under tail)
        buildExhaust(root);

        // 4. Vibrant Lime Green KAYO Plastics (Mini-MX Beak Mudguard, Tank Shrouds, Side Number Panels, Upswept Tail)
        buildPlastics(root);

        // 5. Narrow Stunt Ribbed Gripper Seat with Green Side Panels
        buildSeat(root);

        // 6. Boxed Aluminum Swingarm, Red Progressive Monoshock Coilover, Steel Drive Chain & Sprocket
        buildRearSuspension(root);

        // 7. Steering: CNC Triple Clamps, USD Titanium/Chrome Forks, Front #7 Shield, High Stunt Handlebars & Foam Pad
        buildSteering(root);

        // 8. 14" Front & 12" Rear Spoked Dirt Wheels with Black Rims, Silver Spokes, Knobby Tires & Wave Brake Discs
        buildPitbikeWheel(root, "front_wheel", 0.0f, y(WHEEL_RADIUS), FRONT_AXLE_Z, false);
        buildPitbikeWheel(root, "rear_wheel",  0.0f, y(WHEEL_RADIUS), REAR_AXLE_Z,  true);

        return LayerDefinition.create(data, 128, 128);
    }

    private static void buildChassis(PartDefinition root) {
        root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        // Upper twin-spar steel frame
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-2.2f, y(12.5f), -7.0f, 4.4f, 1.6f, 8.5f)
                        // Lower engine cradle tubes
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-2.0f, y(3.2f), -5.0f, 4.0f, 1.0f, 8.5f)
                        // Down tube to front cradle
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-1.8f, y(11.0f), -7.8f, 3.6f, 8.0f, 1.2f)
                        // Rear subframe supporting seat & tail
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-2.0f, y(11.5f), 1.5f, 4.0f, 1.0f, 8.5f)
                        // Iconic Pitbike STUNT 12-O'CLOCK BAR (Бугель на хвосте для станта)
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-2.5f, y(11.8f), 9.8f, 5.0f, 1.2f, 4.2f)
                        // Stunt Bar rear scraper plate / step
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-2.2f, y(12.2f), 13.8f, 4.4f, 1.8f, 0.8f)
                        // Left serrated wide stunt footpeg
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-5.2f, y(5.2f), -0.5f, 3.2f, 0.9f, 1.6f)
                        // Right serrated wide stunt footpeg
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(2.0f, y(5.2f), -0.5f, 3.2f, 0.9f, 1.6f)
                        // Stamped aluminum engine skidplate underneath
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-2.4f, y(2.2f), -5.8f, 4.8f, 0.7f, 9.5f),
                PartPose.ZERO);
    }

    private static void buildHorizontalEngine(PartDefinition root) {
        root.addOrReplaceChild("engine",
                CubeListBuilder.create()
                        // Lower crankcase block with circular clutch cover
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-2.6f, y(6.5f), -2.2f, 5.2f, 4.2f, 5.5f)
                        // Iconic KAYO HORIZONTAL CYLINDER (lying flat pointing forward)
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-2.2f, y(7.0f), -6.8f, 4.4f, 3.6f, 4.8f)
                        // Cylinder head with silver cooling fins
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-2.4f, y(7.2f), -7.8f, 4.8f, 3.4f, 1.2f)
                        // Carburetor intake unit
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-1.4f, y(9.8f), -1.8f, 2.8f, 2.6f, 2.8f)
                        // Red foam cone air filter (поролоновый фильтр-нулевик)
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-1.2f, y(10.2f), 0.8f, 2.4f, 2.4f, 2.8f)
                        // Stator / clutch round side casing
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(-2.9f, y(6.0f), -1.2f, 0.6f, 3.2f, 3.2f)
                        // Kickstarter lever on right side
                        .texOffs(ENGINE_U, ENGINE_V)
                        .addBox(2.6f, y(8.5f), 0.5f, 0.6f, 4.8f, 0.8f),
                PartPose.ZERO);
    }

    private static void buildExhaust(PartDefinition root) {
        root.addOrReplaceChild("exhaust",
                CubeListBuilder.create()
                        // Header pipe sweeping under cylinder head
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(1.5f, y(6.0f), -7.2f, 1.2f, 1.2f, 5.5f)
                        // Mid-pipe curving up the right side of the frame
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(2.0f, y(8.8f), -2.0f, 1.4f, 1.4f, 6.2f)
                        // Fat compact sports pitbike muffler tucked under rear fender
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(1.8f, y(11.2f), 4.2f, 2.2f, 2.2f, 6.8f)
                        // Angled stainless exhaust tip
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(2.1f, y(11.0f), 10.8f, 1.4f, 1.4f, 1.0f),
                PartPose.ZERO);
    }

    private static void buildPlastics(PartDefinition root) {
        root.addOrReplaceChild("plastics",
                CubeListBuilder.create()
                        // Green Kayo Fuel Tank (compact mini-tank)
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(-2.6f, y(12.8f), -7.5f, 5.2f, 3.5f, 6.2f)
                        // Pitbike gas cap on top
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-0.9f, y(13.5f), -6.2f, 1.8f, 0.8f, 1.8f)
                        // Gas cap breather vent hose (шланг сапуна)
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-0.3f, y(14.2f), -6.2f, 0.6f, 1.0f, 0.6f)
                        // Left KAYO aerodynamic radiator shroud (лопух)
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(-3.8f, y(12.5f), -9.2f, 1.3f, 4.6f, 6.5f)
                        // Right KAYO aerodynamic radiator shroud (лопух)
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(2.5f, y(12.5f), -9.2f, 1.3f, 4.6f, 6.5f)
                        // Left side number panel
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(-3.2f, y(10.8f), 0.8f, 0.8f, 3.2f, 6.5f)
                        // Right side number panel
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(2.4f, y(10.8f), 0.8f, 0.8f, 3.2f, 6.5f)
                        // High-kicked upswept rear KAYO tail fender
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(-2.6f, y(11.8f), 6.5f, 5.2f, 1.2f, 7.5f),
                PartPose.ZERO);
    }

    private static void buildSeat(PartDefinition root) {
        root.addOrReplaceChild("seat",
                CubeListBuilder.create()
                        // Narrow ribbed gripper pitbike seat (flat stunt saddle)
                        .texOffs(SEAT_U, SEAT_V)
                        .addBox(-2.4f, y(12.0f), -2.5f, 4.8f, 1.8f, 9.5f)
                        // Tapered seat front climbing onto the tank
                        .texOffs(SEAT_U, SEAT_V)
                        .addBox(-2.1f, y(12.8f), -5.2f, 4.2f, 1.5f, 2.8f),
                PartPose.ZERO);
    }

    private static void buildRearSuspension(PartDefinition root) {
        root.addOrReplaceChild("rear_suspension",
                CubeListBuilder.create()
                        // Left aluminum swingarm beam
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-2.4f, y(5.8f), 0.8f, 1.0f, 1.5f, 10.2f)
                        // Right aluminum swingarm beam
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(1.4f, y(5.8f), 0.8f, 1.0f, 1.5f, 10.2f)
                        // Swingarm pivot bridge
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-2.4f, y(5.6f), 0.8f, 4.8f, 1.2f, 1.2f)
                        // Central rear monoshock with red progressive racing coil spring
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(-1.0f, y(9.5f), 1.6f, 2.0f, 4.8f, 2.0f)
                        // Drive chain running along left swingarm
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-2.1f, y(5.4f), 0.8f, 0.5f, 0.8f, 10.0f),
                PartPose.ZERO);
    }

    private static void buildSteering(PartDefinition root) {
        root.addOrReplaceChild("steering",
                CubeListBuilder.create()
                        // Upper CNC triple clamp
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-3.2f, y(15.5f), -9.5f, 6.4f, 1.0f, 2.0f)
                        // Lower CNC triple clamp
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-3.2f, y(13.2f), -10.0f, 6.4f, 1.0f, 2.0f)
                        // Left USD inverted fork tube
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(-3.0f, y(15.2f), -10.4f, 1.5f, 11.2f, 1.5f)
                        // Right USD inverted fork tube
                        .texOffs(FORKS_U, FORKS_V)
                        .addBox(1.5f, y(15.2f), -10.4f, 1.5f, 11.2f, 1.5f)
                        // Sharp Mini-MX Front Mudguard / Beak (переднее крыло)
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(-2.2f, y(13.0f), -16.5f, 4.4f, 0.9f, 7.5f)
                        // Front Pitbike Number Shield with #7 Decal (передний щиток)
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(-2.6f, y(18.2f), -10.6f, 5.2f, 4.5f, 0.7f)
                        // High-rise Pitbike Stunt Handlebars (высокий стант-руль)
                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-8.5f, y(16.8f), -9.5f, 17.0f, 1.0f, 1.0f)
                        // Round crossbar foam pad in lime green & black
                        .texOffs(PLASTICS_U, PLASTICS_V)
                        .addBox(-2.6f, y(17.8f), -9.6f, 5.2f, 1.4f, 1.4f)
                        // Left rubber grip
                        .texOffs(TIRE_U, TIRE_V)
                        .addBox(-8.6f, y(17.0f), -9.7f, 2.4f, 1.4f, 1.4f)
                        // Right rubber grip
                        .texOffs(TIRE_U, TIRE_V)
                        .addBox(6.2f, y(17.0f), -9.7f, 2.4f, 1.4f, 1.4f)
                        // Shorty stunt clutch lever
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(-7.5f, y(16.2f), -11.0f, 2.8f, 0.4f, 1.4f)
                        // Shorty stunt brake lever
                        .texOffs(SWINGARM_U, SWINGARM_V)
                        .addBox(4.5f, y(16.2f), -11.0f, 2.8f, 0.4f, 1.4f),
                PartPose.ZERO);
    }

    private static void buildPitbikeWheel(PartDefinition root, String name, float x, float y, float z, boolean isRear) {
        PartDefinition wheel = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Aluminum alloy wheel hub
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(-1.2f, -1.2f, -1.2f, 2.4f, 2.4f, 2.4f)
                        // Perforated wave brake rotor disc on left side
                        .texOffs(DETAILS_U, DETAILS_V)
                        .addBox(-1.5f, -2.4f, -2.4f, 0.3f, 4.8f, 4.8f),
                PartPose.offset(x, y, z));

        if (isRear) {
            // Rear aluminum drive sprocket on right side
            wheel.addOrReplaceChild("sprocket",
                    CubeListBuilder.create()
                            .texOffs(SWINGARM_U, SWINGARM_V)
                            .addBox(1.2f, -2.8f, -2.8f, 0.3f, 5.6f, 5.6f),
                    PartPose.ZERO);
        }

        float seg = 2.0f * WHEEL_RADIUS * Mth.sin(Mth.PI / 8.0f); // ~3.21f
        float mid = WHEEL_RADIUS * Mth.cos(Mth.PI / 8.0f);        // ~3.88f

        // 4 pairs of crossed metallic silver spokes + 8 knobby dirt tire tread blocks on black rims
        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild("spoke_" + i,
                    CubeListBuilder.create()
                            // Spokes cross
                            .texOffs(SWINGARM_U, SWINGARM_V)
                            .addBox(-0.4f, -WHEEL_RADIUS + 0.3f, -0.4f, 0.8f, 2.0f * WHEEL_RADIUS - 0.6f, 0.8f)
                            // Top/Bottom knobby off-road tire rubber segment
                            .texOffs(TIRE_U, TIRE_V)
                            .addBox(-1.0f, -mid - 0.6f, -seg / 2.0f, 2.0f, 1.2f, seg)
                            .texOffs(TIRE_U, TIRE_V)
                            .addBox(-1.0f, mid - 0.6f, -seg / 2.0f, 2.0f, 1.2f, seg),
                    PartPose.rotation(i * (Mth.PI / 4.0f), 0.0f, 0.0f));
        }
    }

    public void setAngles(float travel) {
        float spin = -travel * 0.95f;
        this.frontWheel.xRot = spin;
        this.rearWheel.xRot  = spin;
    }

    public void render(PoseStack matrices, VertexConsumer consumer, int light, int overlay) {
        this.root.render(matrices, consumer, light, overlay);
    }
}
