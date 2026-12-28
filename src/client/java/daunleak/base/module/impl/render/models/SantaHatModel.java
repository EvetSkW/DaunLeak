package daunleak.base.module.impl.render.models;

import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class SantaHatModel {

    public static final Identifier TEXTURE = Identifier.of("client", "textures/hat_santa.png");

    private final ModelPart root;

    public SantaHatModel() {
        this.root = createModelData().createModel();
    }

    public static TexturedModelData createModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        ModelPartData santaHat = root.addChild(
                "santa_hat",
                ModelPartBuilder.create(),
                ModelTransform.of(0.0f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(90.0), 0.0f)
        );

        santaHat.addChild(
                "santa_hat_base",
                ModelPartBuilder.create()
                        .uv(0, 16)
                        .cuboid(-5.5f, -1.0f, -4.5f, 10.0f, 4.0f, 9.0f, new Dilation(0.1f)),
                ModelTransform.of(-0.2892f, -8.72718f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-15.0))
        );

        santaHat.addChild(
                "santa_hat_top0",
                ModelPartBuilder.create()
                        .uv(0, 0)
                        .cuboid(-5.0f, -2.0f, -4.0f, 9.0f, 3.0f, 8.0f),
                ModelTransform.of(-0.2892f, -8.72718f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-20.0))
        );

        santaHat.addChild(
                "sant_hat_top1",
                ModelPartBuilder.create()
                        .uv(0, 0)
                        .cuboid(-3.0f, -3.0f, -3.0f, 6.0f, 4.0f, 6.0f),
                ModelTransform.of(-1.03024f, -9.75039f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-50.0))
        );

        santaHat.addChild(
                "sant_hat_top2",
                ModelPartBuilder.create()
                        .uv(0, 0)
                        .cuboid(-2.5f, -5.0f, -1.5f, 3.0f, 3.0f, 3.0f),
                ModelTransform.of(-0.53024f, -10.61642f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-60.0))
        );

        santaHat.addChild(
                "sant_hat_top3",
                ModelPartBuilder.create()
                        .uv(0, 16)
                        .cuboid(-3.09808f, -2.16987f, -2.0f, 4.0f, 4.0f, 4.0f),
                ModelTransform.of(-5.78024f, -12.11642f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(15.0))
        );

        return TexturedModelData.of(data, 64, 32);
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
