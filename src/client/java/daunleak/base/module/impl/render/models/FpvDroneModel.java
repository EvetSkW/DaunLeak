package daunleak.base.module.impl.render.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

public final class FpvDroneModel {

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/cosmetic_drone.png");

    private static final int BODY_U = 0, BODY_V = 0;
    private static final int BATTERY_U = 0, BATTERY_V = 32;
    private static final int RED_STRIPE_U = 32, RED_STRIPE_V = 32;
    private static final int PROP_U = 0, PROP_V = 64;
    private static final int MOTOR_U = 64, MOTOR_V = 0;
    private static final int SKID_U = 64, SKID_V = 32;
    private static final int CAMERA_U = 64, CAMERA_V = 64;

    private final ModelPart root;
    private final ModelPart propFL, propFR, propBL, propBR;

    public FpvDroneModel() {
        this.root = createModelData().bakeRoot();

        ModelPart armFL = root.getChild("arm_fl");
        ModelPart armFR = root.getChild("arm_fr");
        ModelPart armBL = root.getChild("arm_bl");
        ModelPart armBR = root.getChild("arm_br");

        this.propFL = armFL.getChild("prop_fl");
        this.propFR = armFR.getChild("prop_fr");
        this.propBL = armBL.getChild("prop_bl");
        this.propBR = armBR.getChild("prop_br");
    }

    public static LayerDefinition createModelData() {
        MeshDefinition data = new MeshDefinition();
        PartDefinition root = data.getRoot();

        root.addOrReplaceChild("body",
                CubeListBuilder.create()

                        .texOffs(BODY_U, BODY_V)
                        .addBox(-3.5f, -1.0f, -3.5f, 7.0f, 2.0f, 7.0f)

                        .texOffs(BATTERY_U, BATTERY_V)
                        .addBox(-2.5f, -1.8f, -2.5f, 5.0f, 0.8f, 5.0f)

                        .texOffs(CAMERA_U, CAMERA_V)
                        .addBox(-1.2f, 1.0f, -1.2f, 2.4f, 1.8f, 2.4f),
                PartPose.ZERO);

        addCornerLeg(root, "leg_fl", -2.5f, 0.8f, -2.5f, (float) Math.toRadians(-135.0));
        addCornerLeg(root, "leg_fr", 2.5f, 0.8f, -2.5f, (float) Math.toRadians(135.0));
        addCornerLeg(root, "leg_bl", -2.5f, 0.8f, 2.5f, (float) Math.toRadians(-45.0));
        addCornerLeg(root, "leg_br", 2.5f, 0.8f, 2.5f, (float) Math.toRadians(45.0));

        PartDefinition armFL = root.addOrReplaceChild("arm_fl",
                createArmBuilder(),
                PartPose.offsetAndRotation(-2.5f, 0.0f, -2.5f, 0.0f, (float) Math.toRadians(-135.0), 0.0f));
        addPropeller(armFL, "prop_fl", 0.0f, -1.6f, 7.5f);

        PartDefinition armFR = root.addOrReplaceChild("arm_fr",
                createArmBuilder(),
                PartPose.offsetAndRotation(2.5f, 0.0f, -2.5f, 0.0f, (float) Math.toRadians(135.0), 0.0f));
        addPropeller(armFR, "prop_fr", 0.0f, -1.6f, 7.5f);

        PartDefinition armBL = root.addOrReplaceChild("arm_bl",
                createArmBuilder(),
                PartPose.offsetAndRotation(-2.5f, 0.0f, 2.5f, 0.0f, (float) Math.toRadians(-45.0), 0.0f));
        addPropeller(armBL, "prop_bl", 0.0f, -1.6f, 7.5f);

        PartDefinition armBR = root.addOrReplaceChild("arm_br",
                createArmBuilder(),
                PartPose.offsetAndRotation(2.5f, 0.0f, 2.5f, 0.0f, (float) Math.toRadians(45.0), 0.0f));
        addPropeller(armBR, "prop_br", 0.0f, -1.6f, 7.5f);

        return LayerDefinition.create(data, 128, 128);
    }

    private static CubeListBuilder createArmBuilder() {
        return CubeListBuilder.create()

                .texOffs(BODY_U, BODY_V)
                .addBox(-1.0f, -0.6f, 0.0f, 2.0f, 1.2f, 7.5f)

                .texOffs(RED_STRIPE_U, RED_STRIPE_V)
                .addBox(-0.9f, -0.7f, 1.0f, 1.8f, 0.2f, 5.5f)

                .texOffs(MOTOR_U, MOTOR_V)
                .addBox(-1.2f, -1.4f, 6.3f, 2.4f, 1.8f, 2.4f);
    }

    private static void addCornerLeg(PartDefinition root, String name, float x, float y, float z, float yaw) {
        root.addOrReplaceChild(name,
                CubeListBuilder.create()

                        .texOffs(SKID_U, SKID_V)
                        .addBox(-0.35f, 0.0f, 0.0f, 0.7f, 1.2f, 0.7f)

                        .texOffs(SKID_U, SKID_V)
                        .addBox(-0.35f, 1.1f, 0.25f, 0.7f, 1.4f, 0.7f)

                        .texOffs(SKID_U, SKID_V)
                        .addBox(-0.5f, 2.4f, 0.15f, 1.0f, 0.4f, 1.0f),
                PartPose.offsetAndRotation(x, y, z, 0.0f, yaw, 0.0f));
    }

    private static void addPropeller(PartDefinition parentArm, String name, float x, float y, float z) {
        parentArm.addOrReplaceChild(name,
                CubeListBuilder.create()

                        .texOffs(MOTOR_U, MOTOR_V)
                        .addBox(-0.7f, -0.5f, -0.7f, 1.4f, 0.6f, 1.4f)

                        .texOffs(PROP_U, PROP_V)
                        .addBox(-0.8f, -0.35f, 0.7f, 1.6f, 0.25f, 3.2f)
                        .texOffs(PROP_U, PROP_V)
                        .addBox(-0.5f, -0.3f, 3.9f, 1.0f, 0.2f, 3.0f)

                        .texOffs(PROP_U, PROP_V)
                        .addBox(-0.8f, -0.35f, -3.9f, 1.6f, 0.25f, 3.2f)
                        .texOffs(PROP_U, PROP_V)
                        .addBox(-0.5f, -0.3f, -6.9f, 1.0f, 0.2f, 3.0f),
                PartPose.offset(x, y, z));
    }

    public void setAngles(float age) {
        float spin = age * 1.5f;
        this.propFL.yRot = spin;
        this.propFR.yRot = -spin;
        this.propBL.yRot = -spin;
        this.propBR.yRot = spin;
    }

    public void render(PoseStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
