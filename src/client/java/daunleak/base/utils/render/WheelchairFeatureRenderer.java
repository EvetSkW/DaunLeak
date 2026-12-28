package daunleak.base.utils.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.models.WheelchairModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class WheelchairFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public WheelchairFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    @Override
    public void submit(PoseStack matrixStack, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isEnabled()) return;
        if (!cosmetics.isCosmeticActive("инвалидная коляска")) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = cosmetics.wheelchairFriends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) return;

        matrixStack.pushPose();

        WheelchairModel model = cosmetics.getWheelchairModel();
        model.setAngles(limbAngle);

        MultiBufferSource.BufferSource immediate = MultiBufferSource.from(queue);
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(WheelchairModel.TEXTURE)),
                light, OverlayTexture.NO_OVERLAY);
        immediate.endBatch();

        matrixStack.popPose();
    }

    private boolean isFriendPlayer(AvatarRenderState state) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return false;
            net.minecraft.world.entity.Entity entity = mc.level.getEntity(state.id);
            if (entity instanceof net.minecraft.world.entity.player.Player p) {
                return Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(p.getName().getString());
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
