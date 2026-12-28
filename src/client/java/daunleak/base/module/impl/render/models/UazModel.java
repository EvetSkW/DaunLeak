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

public final class UazModel {

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/cosmetic_uaz.png");

    // UV Atlas coordinates (128x128 texture)
    private static final int BODY_U      = 0,   BODY_V      = 0;   // Military Khaki Green Body Panels
    private static final int ROOF_U      = 64,  ROOF_V      = 0;   // Roof with Reinforcement Ribs
    private static final int TIRES_U     = 0,   TIRES_V     = 32;  // Off-road Tires & Stamped 5-Hole Rims
    private static final int FRONT_U     = 64,  FRONT_V     = 32;  // Front Face, Grille & Round Headlights
    private static final int BUMPERS_U   = 0,   BUMPERS_V   = 64;  // Steel Bumpers, Tow Hooks & Plate
    private static final int WINDOWS_U   = 64,  WINDOWS_V   = 64;  // Tinted Reflective Glass Windows
    private static final int INTERIOR_U  = 0,   INTERIOR_V  = 96;  // Dashboard, Dials & Driver Seats
    private static final int REAR_U      = 64,  REAR_V      = 96;  // Rear Double Doors, Taillights & Spare

    public static final float GROUND = 24.0f;
    public static final float WHEEL_RADIUS = 4.5f;
    public static final float FRONT_AXLE_Z = -12.5f;
    public static final float REAR_AXLE_Z  = 12.5f;
    public static final float TRACK_X      = 9.2f;

    private final ModelPart root;
    private final ModelPart frontLeftWheel, frontRightWheel;
    private final ModelPart rearLeftWheel, rearRightWheel;

    public UazModel() {
        this.root = createModelData().bakeRoot();
        this.frontLeftWheel  = root.getChild("front_left_wheel");
        this.frontRightWheel = root.getChild("front_right_wheel");
        this.rearLeftWheel   = root.getChild("rear_left_wheel");
        this.rearRightWheel  = root.getChild("rear_right_wheel");
    }

    private static float y(float heightAboveGround) {
        return GROUND - heightAboveGround;
    }

    public static LayerDefinition createModelData() {
        MeshDefinition data = new MeshDefinition();
        PartDefinition root = data.getRoot();

        // 1. Military Green Bukhanka Body (Chassis floorpan, cab-over sides, curved nose, roof)
        buildBody(root);

        // 2. Front Nose: Classic Bukhanka Slit Grille, Round Headlights, Turn Signals & Steel Bumper
        buildFrontFace(root);

        // 3. Tinted Glass Windows: Two-piece split windshield, driver/passenger windows, side & rear windows
        buildWindows(root);

        // 4. Rear Double Doors, Taillights, Rear Bumper & Spare Wheel
        buildRearSection(root);

        // 5. Interior: Dashboard with instrument cluster, 3-spoke steering wheel, driver & passenger seats
        buildInterior(root);

        // 6. 4 Heavy Off-Road UAZ Wheels with Stamped Steel Rims & Knobby Tires
        buildUazWheel(root, "front_left_wheel",  -TRACK_X, y(WHEEL_RADIUS), FRONT_AXLE_Z, true);
        buildUazWheel(root, "front_right_wheel",  TRACK_X, y(WHEEL_RADIUS), FRONT_AXLE_Z, false);
        buildUazWheel(root, "rear_left_wheel",   -TRACK_X, y(WHEEL_RADIUS), REAR_AXLE_Z,  true);
        buildUazWheel(root, "rear_right_wheel",   TRACK_X, y(WHEEL_RADIUS), REAR_AXLE_Z,  false);

        return LayerDefinition.create(data, 128, 128);
    }

    private static void buildBody(PartDefinition root) {
        root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        // Lower main body & chassis
                        .texOffs(BODY_U, BODY_V)
                        .addBox(-8.5f, y(12.0f), -19.0f, 17.0f, 6.5f, 38.0f)
                        // Upper cabin sides & window frames
                        .texOffs(BODY_U, BODY_V)
                        .addBox(-8.5f, y(18.0f), -18.5f, 17.0f, 6.0f, 37.0f)
                        // Iconic curved front cab-over nose
                        .texOffs(BODY_U, BODY_V)
                        .addBox(-8.0f, y(16.5f), -21.0f, 16.0f, 10.5f, 2.5f)
                        // Rounded roof with longitudinal strengthening ribs
                        .texOffs(ROOF_U, ROOF_V)
                        .addBox(-8.5f, y(19.2f), -18.5f, 17.0f, 1.2f, 37.0f)
                        // Under-chassis frame rails & axles
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-6.5f, y(4.5f), -16.0f, 13.0f, 1.5f, 32.0f),
                PartPose.ZERO);
    }

    private static void buildFrontFace(PartDefinition root) {
        root.addOrReplaceChild("front_face",
                CubeListBuilder.create()
                        // Front grille panel with horizontal air intake slits & round headlights
                        .texOffs(FRONT_U, FRONT_V)
                        .addBox(-7.5f, y(12.5f), -21.2f, 15.0f, 6.5f, 0.6f)
                        // Heavy black steel front bumper
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-9.5f, y(7.0f), -22.4f, 19.0f, 2.5f, 2.0f)
                        // Left front tow hook
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-6.0f, y(5.5f), -23.0f, 1.5f, 1.5f, 1.5f)
                        // Right front tow hook
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(4.5f, y(5.5f), -23.0f, 1.5f, 1.5f, 1.5f),
                PartPose.ZERO);
    }

    private static void buildWindows(PartDefinition root) {
        root.addOrReplaceChild("windows",
                CubeListBuilder.create()
                        // Two-piece split front windshield
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(-7.8f, y(17.8f), -20.4f, 15.6f, 4.8f, 0.6f)
                        // Driver side front window
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(-8.6f, y(17.6f), -17.5f, 0.3f, 4.5f, 8.5f)
                        // Passenger side front window
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(8.3f, y(17.6f), -17.5f, 0.3f, 4.5f, 8.5f)
                        // Left side middle & rear cargo windows
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(-8.6f, y(17.6f), -7.0f, 0.3f, 4.5f, 23.0f)
                        // Right side middle & rear cargo windows
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(8.3f, y(17.6f), -7.0f, 0.3f, 4.5f, 23.0f)
                        // Rear double cargo door windows
                        .texOffs(WINDOWS_U, WINDOWS_V)
                        .addBox(-7.0f, y(17.6f), 18.6f, 14.0f, 4.5f, 0.4f),
                PartPose.ZERO);
    }

    private static void buildRearSection(PartDefinition root) {
        root.addOrReplaceChild("rear_section",
                CubeListBuilder.create()
                        // Rear double doors with vertical seam
                        .texOffs(REAR_U, REAR_V)
                        .addBox(-8.0f, y(17.5f), 18.6f, 16.0f, 11.5f, 0.6f)
                        // Heavy black steel rear bumper
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-9.5f, y(7.0f), 19.2f, 19.0f, 2.5f, 2.0f)
                        // Rear step
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-3.5f, y(5.8f), 19.8f, 7.0f, 1.2f, 1.8f)
                        // Spare wheel mounted on rear door
                        .texOffs(TIRES_U, TIRES_V)
                        .addBox(2.5f, y(13.0f), 19.4f, 4.5f, 4.5f, 2.5f)
                        // Rear exhaust pipe on left side
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-7.5f, y(5.0f), 17.5f, 1.5f, 1.5f, 3.5f),
                PartPose.ZERO);
    }

    private static void buildInterior(PartDefinition root) {
        root.addOrReplaceChild("interior",
                CubeListBuilder.create()
                        // Metal dashboard with gauge dials
                        .texOffs(INTERIOR_U, INTERIOR_V)
                        .addBox(-8.0f, y(12.8f), -17.0f, 16.0f, 2.5f, 4.5f)
                        // Driver seat (Left side)
                        .texOffs(INTERIOR_U, INTERIOR_V)
                        .addBox(-6.8f, y(10.5f), -10.0f, 5.5f, 4.5f, 5.5f)
                        // Driver seat backrest
                        .texOffs(INTERIOR_U, INTERIOR_V)
                        .addBox(-6.8f, y(16.0f), -4.8f, 5.5f, 6.0f, 1.8f)
                        // Passenger seat (Right side)
                        .texOffs(INTERIOR_U, INTERIOR_V)
                        .addBox(1.3f, y(10.5f), -10.0f, 5.5f, 4.5f, 5.5f)
                        // Passenger seat backrest
                        .texOffs(INTERIOR_U, INTERIOR_V)
                        .addBox(1.3f, y(16.0f), -4.8f, 5.5f, 6.0f, 1.8f)
                        // 3-Spoke UAZ steering wheel in front of driver
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-5.5f, y(14.8f), -14.2f, 3.2f, 3.2f, 0.8f)
                        // Steering column
                        .texOffs(BUMPERS_U, BUMPERS_V)
                        .addBox(-4.4f, y(13.2f), -15.5f, 1.0f, 1.0f, 2.5f),
                PartPose.ZERO);
    }

    private static void buildUazWheel(PartDefinition root, String name, float x, float y, float z, boolean isLeft) {
        PartDefinition wheel = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Stamped 5-hole steel wheel hub & rim
                        .texOffs(TIRES_U, TIRES_V)
                        .addBox(isLeft ? -1.8f : -1.2f, -2.4f, -2.4f, 3.0f, 4.8f, 4.8f),
                PartPose.offset(x, y, z));

        float seg = 2.0f * WHEEL_RADIUS * Mth.sin(Mth.PI / 8.0f); // ~3.44f
        float mid = WHEEL_RADIUS * Mth.cos(Mth.PI / 8.0f);        // ~4.16f

        // 8 knobby off-road tire segments
        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild("tread_" + i,
                    CubeListBuilder.create()
                            .texOffs(TIRES_U, TIRES_V)
                            .addBox(isLeft ? -1.8f : -1.2f, -mid - 0.7f, -seg / 2.0f, 3.0f, 1.4f, seg)
                            .texOffs(TIRES_U, TIRES_V)
                            .addBox(isLeft ? -1.8f : -1.2f, mid - 0.7f, -seg / 2.0f, 3.0f, 1.4f, seg),
                    PartPose.rotation(i * (Mth.PI / 4.0f), 0.0f, 0.0f));
        }
    }

    public void setAngles(float travel) {
        float spin = -travel * 0.75f;
        this.frontLeftWheel.xRot  = spin;
        this.frontRightWheel.xRot = spin;
        this.rearLeftWheel.xRot   = spin;
        this.rearRightWheel.xRot  = spin;
    }

    public void render(PoseStack matrices, VertexConsumer consumer, int light, int overlay) {
        this.root.render(matrices, consumer, light, overlay);
    }
}
