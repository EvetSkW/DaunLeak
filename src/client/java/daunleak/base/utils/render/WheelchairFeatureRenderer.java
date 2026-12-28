package daunleak.base.utils.render;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.models.WheelchairModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

public class WheelchairFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    public WheelchairFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isEnabled()) return;
        if (!cosmetics.isCosmeticActive("инвалидная коляска")) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = cosmetics.wheelchairFriends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) return;

        matrixStack.push();

        WheelchairModel model = cosmetics.getWheelchairModel();
        model.setAngles(limbAngle);

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(WheelchairModel.TEXTURE)),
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
