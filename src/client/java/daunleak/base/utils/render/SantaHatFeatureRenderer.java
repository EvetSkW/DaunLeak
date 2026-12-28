package daunleak.base.utils.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.SantaHat;
import daunleak.base.module.impl.render.models.SantaHatModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

public class SantaHatFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private final SantaHatModel model;

    public SantaHatFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
        this.model = new SantaHatModel();
    }

    @Override
    public void submit(PoseStack matrixStack, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();
        SantaHat santaHat = SantaHat.getInstance();
        if (santaHat == null || !santaHat.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = santaHat.friends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) return;

        Player player = null;
        if (mc.level != null) {
            Entity e = mc.level.getEntity(state.id);
            if (e instanceof Player p) {
                player = p;
            }
        }
        if (player == null && local) {
            player = mc.player;
        }

        boolean hasHelmet = player != null && !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        float helmetOffset = hasHelmet ? 0.08f : 0.0f;

        matrixStack.pushPose();

        this.getParentModel().head.translateAndRotate(matrixStack);
        if (hasHelmet) {
            matrixStack.translate(0.0f, -helmetOffset, 0.0f);
            matrixStack.scale(1.08f, 1.08f, 1.08f);
        }

        MultiBufferSource.BufferSource immediate = MultiBufferSource.from(queue);
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(SantaHatModel.TEXTURE)),
                light, OverlayTexture.NO_OVERLAY);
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
