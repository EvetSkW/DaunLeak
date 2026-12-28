package daunleak.base.utils.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.CustomCar;
import daunleak.base.module.impl.render.models.PitbikeModel;
import daunleak.base.module.impl.render.models.UazModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class CustomCarFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public CustomCarFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    @Override
    public void submit(PoseStack matrixStack, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();
        CustomCar customCar = CustomCar.getInstance();
        if (customCar == null || !customCar.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = customCar.friends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) return;

        matrixStack.pushPose();

        MultiBufferSource.BufferSource immediate = MultiBufferSource.from(queue);

        if (customCar.isUaz()) {
            float scale = customCar.uazScale.getValue();
            matrixStack.scale(scale, scale, scale);
            matrixStack.translate(4.05F / 16.0F, 0.0F, 7.25F / 16.0F);

            UazModel uazModel = customCar.getUazModel();
            uazModel.setAngles(limbAngle);
            uazModel.render(matrixStack,
                    immediate.getBuffer(Cosmetics.getLayer(UazModel.TEXTURE)),
                    light, OverlayTexture.NO_OVERLAY);
        } else {
            PitbikeModel pitbikeModel = customCar.getPitbikeModel();
            pitbikeModel.setAngles(limbAngle);
            pitbikeModel.render(matrixStack,
                    immediate.getBuffer(Cosmetics.getLayer(PitbikeModel.TEXTURE)),
                    light, OverlayTexture.NO_OVERLAY);
        }

        immediate.endBatch();
        matrixStack.popPose();
    }

    private boolean isFriendPlayer(AvatarRenderState state) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return false;
            Entity entity = mc.level.getEntity(state.id);
            if (entity instanceof Player p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
            }
            if (state.scoreText != null) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(state.scoreText.getString());
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean isLocalPlayer(AvatarRenderState state, Minecraft mc) {
        try {
            if (mc.player != null && state.id == mc.player.getId()) {
                return true;
            }
        } catch (Exception ignored) {}

        try {
            if (state.scoreText != null && mc.player != null && mc.player.getName() != null) {
                return state.scoreText.getString().equals(mc.player.getName().getString());
            }
        } catch (Exception ignored) {}

        return false;
    }
}
