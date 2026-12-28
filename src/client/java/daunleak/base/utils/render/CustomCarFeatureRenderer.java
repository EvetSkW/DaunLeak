package daunleak.base.utils.render;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.CustomCar;
import daunleak.base.module.impl.render.models.PitbikeModel;
import daunleak.base.module.impl.render.models.UazModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

public class CustomCarFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    public CustomCarFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        CustomCar customCar = CustomCar.getInstance();
        if (customCar == null || !customCar.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = customCar.friends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) return;

        matrixStack.push();

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();

        if (customCar.isUaz()) {
            float scale = customCar.uazScale.getValue();
            matrixStack.scale(scale, scale, scale);
            matrixStack.translate(4.05F / 16.0F, 0.0F, 7.25F / 16.0F);

            UazModel uazModel = customCar.getUazModel();
            uazModel.setAngles(limbAngle);
            uazModel.render(matrixStack,
                    immediate.getBuffer(Cosmetics.getLayer(UazModel.TEXTURE)),
                    light, OverlayTexture.DEFAULT_UV);
        } else {
            PitbikeModel pitbikeModel = customCar.getPitbikeModel();
            pitbikeModel.setAngles(limbAngle);
            pitbikeModel.render(matrixStack,
                    immediate.getBuffer(Cosmetics.getLayer(PitbikeModel.TEXTURE)),
                    light, OverlayTexture.DEFAULT_UV);
        }

        immediate.draw();
        matrixStack.pop();
    }

    private boolean isFriendPlayer(PlayerEntityRenderState state) {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null) return false;
            Entity entity = mc.world.getEntityById(state.id);
            if (entity instanceof PlayerEntity p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
            }
            if (state.playerName != null) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(state.playerName.getString());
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
