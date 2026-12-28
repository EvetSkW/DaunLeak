package daunleak.base.utils.render;

import daunleak.base.Client;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.module.impl.render.SantaHat;
import daunleak.base.module.impl.render.models.SantaHatModel;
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
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;

public class SantaHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private final SantaHatModel model;

    public SantaHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
        this.model = new SantaHatModel();
    }

    @Override
    public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        SantaHat santaHat = SantaHat.getInstance();
        if (santaHat == null || !santaHat.isEnabled()) return;
        if (mc.player == null) return;

        boolean local = isLocalPlayer(state, mc);
        boolean friend = santaHat.friends.getValue() && isFriendPlayer(state);

        if (!local && !friend) return;
        if (local && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null) return;

        PlayerEntity player = null;
        if (mc.world != null) {
            Entity e = mc.world.getEntityById(state.id);
            if (e instanceof PlayerEntity p) {
                player = p;
            }
        }
        if (player == null && local) {
            player = mc.player;
        }

        boolean hasHelmet = player != null && !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        float helmetOffset = hasHelmet ? 0.08f : 0.0f;

        matrixStack.push();

        this.getContextModel().head.applyTransform(matrixStack);
        if (hasHelmet) {
            matrixStack.translate(0.0f, -helmetOffset, 0.0f);
            matrixStack.scale(1.08f, 1.08f, 1.08f);
        }

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        model.render(matrixStack,
                immediate.getBuffer(Cosmetics.getLayer(SantaHatModel.TEXTURE)),
                light, OverlayTexture.DEFAULT_UV);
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
