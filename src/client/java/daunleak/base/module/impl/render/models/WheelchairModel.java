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
import net.minecraft.util.math.MathHelper;

public final class WheelchairModel {

    public static final Identifier TEXTURE = Identifier.of("client", "textures/cosmetic_wheelchair.png");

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
        this.root = createModelData().createModel();

        this.leftWheel  = root.getChild("left_wheel");
        this.rightWheel = root.getChild("right_wheel");
    }

    private static float y(float height) {
        return GROUND - height;
    }

    public static TexturedModelData createModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        seat(root);

        for (int i = 0; i < 2; i++) {
            boolean left = i == 0;
            String side = left ? "left" : "right";
            float f = left ? 1f : -1f;

            sideFrame(root, side, f);
            wheel(root, side + "_wheel", f * WHEEL_X, y(WHEEL_R), WHEEL_Z);
        }

        return TexturedModelData.of(data, 128, 128);
    }

    private static void seat(ModelPartData root) {
        root.addChild("seat",
                ModelPartBuilder.create()

                        .uv(SEAT_U, SEAT_V)
                        .cuboid(-5.5f, y(SEAT_H), -6f, 11f, 1.5f, 10f)

                        .uv(SEAT_U, SEAT_V)
                        .cuboid(-5.5f, y(SEAT_H + 10f), 2.5f, 11f, 10f, 1.5f)

                        .uv(FRAME_U, FRAME_V)
                        .cuboid(-WHEEL_X, y(WHEEL_R) - 0.6f, WHEEL_Z - 0.6f, 2f * WHEEL_X, 1.2f, 1.2f)

                        .uv(METAL_U, METAL_V)
                        .cuboid(-5f, y(SEAT_H - 1.5f), -13.5f, 10f, 1.2f, 4.5f),
                ModelTransform.NONE);
    }

    private static void sideFrame(ModelPartData root, String side, float f) {
        float outer = 6.2f;

        root.addChild(side + "_frame",
                ModelPartBuilder.create()

                        .uv(FRAME_U, FRAME_V)
                        .cuboid(f * outer - 0.75f, y(SEAT_H + 5f), -5f, 1.5f, 1.5f, 9f)

                        .uv(FRAME_U, FRAME_V)
                        .cuboid(f * outer - 0.6f, y(SEAT_H + 5f), 2.5f, 1.2f, 5f, 1.2f)

                        .uv(FRAME_U, FRAME_V)
                        .cuboid(f * RAIL_X - 0.6f, y(SEAT_H - 1.5f), -5f, 1.2f, 5.5f, 7f)

                        .uv(FRAME_U, FRAME_V)
                        .cuboid(f * RAIL_X - 0.6f, y(SEAT_H - 1.5f), -13f, 1.2f, 1.2f, 8f),
                ModelTransform.NONE);
    }

    private static void wheel(ModelPartData root, String name, float x, float y, float z) {
        ModelPartData wheel = root.addChild(name,
                ModelPartBuilder.create().uv(METAL_U, METAL_V)
                        .cuboid(-1.6f, -1.6f, -1.6f, 3.2f, 3.2f, 3.2f),
                ModelTransform.origin(x, y, z));

        float seg = 2f * WHEEL_R * MathHelper.sin(MathHelper.PI / 8f);
        float mid = WHEEL_R * MathHelper.cos(MathHelper.PI / 8f);

        for (int i = 0; i < 4; i++) {
            wheel.addChild("spoke" + i,
                    ModelPartBuilder.create()
                            .uv(METAL_U, METAL_V)
                            .cuboid(-0.6f, -WHEEL_R, -0.6f, 1.2f, 2f * WHEEL_R, 1.2f)
                            .uv(TIRE_U, TIRE_V)
                            .cuboid(-1.1f, -mid - 0.65f, -seg / 2f, 2.2f, 1.3f, seg)
                            .uv(TIRE_U, TIRE_V)
                            .cuboid(-1.1f, mid - 0.65f, -seg / 2f, 2.2f, 1.3f, seg),
                    ModelTransform.rotation(i * MathHelper.PI / 4f, 0f, 0f));
        }
    }

    public void setAngles(float travel) {
        float spin = -travel * 0.75f;

        leftWheel.pitch = spin;
        rightWheel.pitch = spin;
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
