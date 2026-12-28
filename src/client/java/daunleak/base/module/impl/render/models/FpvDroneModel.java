package daunleak.base.module.impl.render.models;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class FpvDroneModel {

    public static final Identifier TEXTURE = Identifier.of("client", "textures/cosmetic_drone.png");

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
        this.root = createModelData().createModel();

        ModelPart armFL = root.getChild("arm_fl");
        ModelPart armFR = root.getChild("arm_fr");
        ModelPart armBL = root.getChild("arm_bl");
        ModelPart armBR = root.getChild("arm_br");

        this.propFL = armFL.getChild("prop_fl");
        this.propFR = armFR.getChild("prop_fr");
        this.propBL = armBL.getChild("prop_bl");
        this.propBR = armBR.getChild("prop_br");
    }

    public static TexturedModelData createModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body",
                ModelPartBuilder.create()

                        .uv(BODY_U, BODY_V)
                        .cuboid(-3.5f, -1.0f, -3.5f, 7.0f, 2.0f, 7.0f)

                        .uv(BATTERY_U, BATTERY_V)
                        .cuboid(-2.5f, -1.8f, -2.5f, 5.0f, 0.8f, 5.0f)

                        .uv(CAMERA_U, CAMERA_V)
                        .cuboid(-1.2f, 1.0f, -1.2f, 2.4f, 1.8f, 2.4f),
                ModelTransform.NONE);

        addCornerLeg(root, "leg_fl", -2.5f, 0.8f, -2.5f, (float) Math.toRadians(-135.0));
        addCornerLeg(root, "leg_fr", 2.5f, 0.8f, -2.5f, (float) Math.toRadians(135.0));
        addCornerLeg(root, "leg_bl", -2.5f, 0.8f, 2.5f, (float) Math.toRadians(-45.0));
        addCornerLeg(root, "leg_br", 2.5f, 0.8f, 2.5f, (float) Math.toRadians(45.0));

        ModelPartData armFL = root.addChild("arm_fl",
                createArmBuilder(),
                ModelTransform.of(-2.5f, 0.0f, -2.5f, 0.0f, (float) Math.toRadians(-135.0), 0.0f));
        addPropeller(armFL, "prop_fl", 0.0f, -1.6f, 7.5f);

        ModelPartData armFR = root.addChild("arm_fr",
                createArmBuilder(),
                ModelTransform.of(2.5f, 0.0f, -2.5f, 0.0f, (float) Math.toRadians(135.0), 0.0f));
        addPropeller(armFR, "prop_fr", 0.0f, -1.6f, 7.5f);

        ModelPartData armBL = root.addChild("arm_bl",
                createArmBuilder(),
                ModelTransform.of(-2.5f, 0.0f, 2.5f, 0.0f, (float) Math.toRadians(-45.0), 0.0f));
        addPropeller(armBL, "prop_bl", 0.0f, -1.6f, 7.5f);

        ModelPartData armBR = root.addChild("arm_br",
                createArmBuilder(),
                ModelTransform.of(2.5f, 0.0f, 2.5f, 0.0f, (float) Math.toRadians(45.0), 0.0f));
        addPropeller(armBR, "prop_br", 0.0f, -1.6f, 7.5f);

        return TexturedModelData.of(data, 128, 128);
    }

    private static ModelPartBuilder createArmBuilder() {
        return ModelPartBuilder.create()

                .uv(BODY_U, BODY_V)
                .cuboid(-1.0f, -0.6f, 0.0f, 2.0f, 1.2f, 7.5f)

                .uv(RED_STRIPE_U, RED_STRIPE_V)
                .cuboid(-0.9f, -0.7f, 1.0f, 1.8f, 0.2f, 5.5f)

                .uv(MOTOR_U, MOTOR_V)
                .cuboid(-1.2f, -1.4f, 6.3f, 2.4f, 1.8f, 2.4f);
    }

    private static void addCornerLeg(ModelPartData root, String name, float x, float y, float z, float yaw) {
        root.addChild(name,
                ModelPartBuilder.create()

                        .uv(SKID_U, SKID_V)
                        .cuboid(-0.35f, 0.0f, 0.0f, 0.7f, 1.2f, 0.7f)

                        .uv(SKID_U, SKID_V)
                        .cuboid(-0.35f, 1.1f, 0.25f, 0.7f, 1.4f, 0.7f)

                        .uv(SKID_U, SKID_V)
                        .cuboid(-0.5f, 2.4f, 0.15f, 1.0f, 0.4f, 1.0f),
                ModelTransform.of(x, y, z, 0.0f, yaw, 0.0f));
    }

    private static void addPropeller(ModelPartData parentArm, String name, float x, float y, float z) {
        parentArm.addChild(name,
                ModelPartBuilder.create()

                        .uv(MOTOR_U, MOTOR_V)
                        .cuboid(-0.7f, -0.5f, -0.7f, 1.4f, 0.6f, 1.4f)

                        .uv(PROP_U, PROP_V)
                        .cuboid(-0.8f, -0.35f, 0.7f, 1.6f, 0.25f, 3.2f)
                        .uv(PROP_U, PROP_V)
                        .cuboid(-0.5f, -0.3f, 3.9f, 1.0f, 0.2f, 3.0f)

                        .uv(PROP_U, PROP_V)
                        .cuboid(-0.8f, -0.35f, -3.9f, 1.6f, 0.25f, 3.2f)
                        .uv(PROP_U, PROP_V)
                        .cuboid(-0.5f, -0.3f, -6.9f, 1.0f, 0.2f, 3.0f),
                ModelTransform.origin(x, y, z));
    }

    public void setAngles(float age) {
        float spin = age * 1.5f;
        this.propFL.yaw = spin;
        this.propFR.yaw = -spin;
        this.propBL.yaw = -spin;
        this.propBR.yaw = spin;
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
