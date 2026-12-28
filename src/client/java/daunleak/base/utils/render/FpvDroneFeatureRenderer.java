package daunleak.base.utils.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.models.FpvDroneController;
import daunleak.base.module.impl.render.models.FpvDroneModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class FpvDroneFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public FpvDroneFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    @Override
    public void submit(PoseStack matrixStack, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isEnabled()) return;
        if (!cosmetics.isCosmeticActive("fpv-drun")) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = cosmetics.fpvDroneFriends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) return;

        if (local && cosmetics.getDroneController() != null && cosmetics.getDroneController().getState() != FpvDroneController.DroneState.SHOULDER) {
            return;
        }

        matrixStack.pushPose();

        float age = state.ageInTicks;
        float bob = (float) Math.sin(age * 0.08f) * 0.035f;
        float sway = (float) Math.sin(age * 0.05f) * 2.5f;

        float sneakingOffset = state.isDiscrete ? 0.25f : 0.0f;
        float heightOffset = cosmetics.fpvDroneHeight.getValue();

        matrixStack.translate(0.55f, -1.35f - heightOffset + bob + sneakingOffset, 0.25f);
        matrixStack.rotate(Axis.YP.rotationDegrees(15f + sway));
        matrixStack.rotate(Axis.XP.rotationDegrees(8f));
        matrixStack.rotate(Axis.ZP.rotationDegrees(-4f));

        float scale = 0.45f * cosmetics.fpvDroneSize.getValue();
        matrixStack.scale(scale, scale, scale);

        FpvDroneModel model = cosmetics.getFpvDroneModel();
        model.setAngles(age);

        MultiBufferSource.BufferSource immediate = MultiBufferSource.from(queue);
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(FpvDroneModel.TEXTURE)),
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
