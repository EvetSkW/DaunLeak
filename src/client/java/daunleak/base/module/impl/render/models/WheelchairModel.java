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
import net.minecraft.util.Mth;

public final class WheelchairModel {

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/cosmetic_wheelchair.png");

    private static final int FRAME_U = 0,  FRAME_V = 0;
    private static final int METAL_U = 64, METAL_V = 0;
    private static final int TIRE_U  = 0,  TIRE_V  = 64;
    private static final int SEAT_U  = 64, SEAT_V  = 64;

    private static final float GROUND = 24f;

    public static final float SEAT_H = 11f;

    private static final float WHEEL_R = 6f;
    private static final float WHEEL_X = 7.5f, WHEEL_Z = 1.5f;

    private static final float RAIL_X = 4.6f;

    private final ModelPart root;
    private final ModelPart leftWheel, rightWheel;

    public WheelchairModel() {
        this.root = createModelData().bakeRoot();

        this.leftWheel  = root.getChild("left_wheel");
        this.rightWheel = root.getChild("right_wheel");
    }

    private static float y(float height) {
        return GROUND - height;
    }

    public static LayerDefinition createModelData() {
        MeshDefinition data = new MeshDefinition();
        PartDefinition root = data.getRoot();

        seat(root);

        for (int i = 0; i < 2; i++) {
            boolean left = i == 0;
            String side = left ? "left" : "right";
            float f = left ? 1f : -1f;

            sideFrame(root, side, f);
            wheel(root, side + "_wheel", f * WHEEL_X, y(WHEEL_R), WHEEL_Z);
        }

        return LayerDefinition.create(data, 128, 128);
    }

    private static void seat(PartDefinition root) {
        root.addOrReplaceChild("seat",
                CubeListBuilder.create()

                        .texOffs(SEAT_U, SEAT_V)
                        .addBox(-5.5f, y(SEAT_H), -6f, 11f, 1.5f, 10f)

                        .texOffs(SEAT_U, SEAT_V)
                        .addBox(-5.5f, y(SEAT_H + 10f), 2.5f, 11f, 10f, 1.5f)

                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(-WHEEL_X, y(WHEEL_R) - 0.6f, WHEEL_Z - 0.6f, 2f * WHEEL_X, 1.2f, 1.2f)

                        .texOffs(METAL_U, METAL_V)
                        .addBox(-5f, y(SEAT_H - 1.5f), -13.5f, 10f, 1.2f, 4.5f),
                PartPose.ZERO);
    }

    private static void sideFrame(PartDefinition root, String side, float f) {
        float outer = 6.2f;

        root.addOrReplaceChild(side + "_frame",
                CubeListBuilder.create()

                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(f * outer - 0.75f, y(SEAT_H + 5f), -5f, 1.5f, 1.5f, 9f)

                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(f * outer - 0.6f, y(SEAT_H + 5f), 2.5f, 1.2f, 5f, 1.2f)

                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(f * RAIL_X - 0.6f, y(SEAT_H - 1.5f), -5f, 1.2f, 5.5f, 7f)

                        .texOffs(FRAME_U, FRAME_V)
                        .addBox(f * RAIL_X - 0.6f, y(SEAT_H - 1.5f), -13f, 1.2f, 1.2f, 8f),
                PartPose.ZERO);
    }

    private static void wheel(PartDefinition root, String name, float x, float y, float z) {
        PartDefinition wheel = root.addOrReplaceChild(name,
                CubeListBuilder.create().texOffs(METAL_U, METAL_V)
                        .addBox(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f),
                PartPose.offset(x, y, z));

        float seg = 2f * WHEEL_R * Mth.sin(Mth.PI / 8f);
        float mid = WHEEL_R * Mth.cos(Mth.PI / 8f);

        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild("spoke" + i,
                    CubeListBuilder.create()
                            .texOffs(METAL_U, METAL_V)
                            .addBox(-0.6f, -WHEEL_R, -0.6f, 1.2f, 2f * WHEEL_R, 1.2f)
                            .texOffs(TIRE_U, TIRE_V)
                            .addBox(-1.1f, -mid - 0.65f, -seg / 2f, 2.2f, 1.3f, seg)
                            .texOffs(TIRE_U, TIRE_V)
                            .addBox(-1.1f, mid - 0.65f, -seg / 2f, 2.2f, 1.3f, seg),
                    PartPose.rotation(i * Mth.PI / 4f, 0f, 0f));
        }
    }

    public void setAngles(float travel) {
        float spin = -travel * 0.75f;

        leftWheel.xRot = spin;
        rightWheel.xRot = spin;
    }

    public void render(PoseStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
