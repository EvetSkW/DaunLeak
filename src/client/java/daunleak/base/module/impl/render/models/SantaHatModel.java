package daunleak.base.module.impl.render.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

public final class SantaHatModel {

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/hat_santa.png");

    private final ModelPart root;

    public SantaHatModel() {
        this.root = createModelData().bakeRoot();
    }

    public static LayerDefinition createModelData() {
        MeshDefinition data = new MeshDefinition();
        PartDefinition root = data.getRoot();

        PartDefinition santaHat = root.addOrReplaceChild(
                "santa_hat",
                CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(90.0), 0.0f)
        );

        santaHat.addOrReplaceChild(
                "santa_hat_base",
                CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(-5.5f, -1.0f, -4.5f, 10.0f, 4.0f, 9.0f, new CubeDeformation(0.1f)),
                PartPose.offsetAndRotation(-0.2892f, -8.72718f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-15.0))
        );

        santaHat.addOrReplaceChild(
                "santa_hat_top0",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-5.0f, -2.0f, -4.0f, 9.0f, 3.0f, 8.0f),
                PartPose.offsetAndRotation(-0.2892f, -8.72718f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-20.0))
        );

        santaHat.addOrReplaceChild(
                "sant_hat_top1",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-3.0f, -3.0f, -3.0f, 6.0f, 4.0f, 6.0f),
                PartPose.offsetAndRotation(-1.03024f, -9.75039f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-50.0))
        );

        santaHat.addOrReplaceChild(
                "sant_hat_top2",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-2.5f, -5.0f, -1.5f, 3.0f, 3.0f, 3.0f),
                PartPose.offsetAndRotation(-0.53024f, -10.61642f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(-60.0))
        );

        santaHat.addOrReplaceChild(
                "sant_hat_top3",
                CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(-3.09808f, -2.16987f, -2.0f, 4.0f, 4.0f, 4.0f),
                PartPose.offsetAndRotation(-5.78024f, -12.11642f, 0.0f, 0.0f, 0.0f, (float) Math.toRadians(15.0))
        );

        return LayerDefinition.create(data, 64, 32);
    }

    public void render(PoseStack matrices, VertexConsumer consumer, int light, int overlay) {
        root.render(matrices, consumer, light, overlay);
    }
}
