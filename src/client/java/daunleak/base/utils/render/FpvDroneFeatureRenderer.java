package daunleak.base.utils.render;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.models.FpvDroneController;
import daunleak.base.module.impl.render.models.FpvDroneModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

public class FpvDroneFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    public FpvDroneFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isEnabled()) return;
        if (!cosmetics.isCosmeticActive("fpv-drun")) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = cosmetics.fpvDroneFriends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) return;

        if (local && cosmetics.getDroneController() != null && cosmetics.getDroneController().getState() != FpvDroneController.DroneState.SHOULDER) {
            return;
        }

        matrixStack.push();

        float age = state.age;
        float bob = (float) Math.sin(age * 0.08f) * 0.035f;
        float sway = (float) Math.sin(age * 0.05f) * 2.5f;

        float sneakingOffset = state.sneaking ? 0.25f : 0.0f;
        float heightOffset = cosmetics.fpvDroneHeight.getValue();

        matrixStack.translate(0.55f, -1.35f - heightOffset + bob + sneakingOffset, 0.25f);
        matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15f + sway));
        matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(8f));
        matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-4f));

        float scale = 0.45f * cosmetics.fpvDroneSize.getValue();
        matrixStack.scale(scale, scale, scale);

        FpvDroneModel model = cosmetics.getFpvDroneModel();
        model.setAngles(age);

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(FpvDroneModel.TEXTURE)),
                light, OverlayTexture.DEFAULT_UV);
        immediate.draw();

        matrixStack.pop();
    }

    private boolean isFriendPlayer(PlayerEntityRenderState state) {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null) return false;
            net.minecraft.entity.Entity entity = mc.world.getEntityById(state.id);
            if (entity instanceof net.minecraft.entity.player.PlayerEntity p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean isLocalPlayer(PlayerEntityRenderState state, MinecraftClient mc) {
        try {
            if (mc.player != null && state.id == mc.player.getId()) {
                return true;
            }
        } catch (Exception ignored) {}

        try {
            if (state.playerName != null && mc.player != null && mc.player.getName() != null) {
                return state.playerName.getString().equals(mc.player.getName().getString());
            }
        } catch (Exception ignored) {}

        return false;
    }
}
