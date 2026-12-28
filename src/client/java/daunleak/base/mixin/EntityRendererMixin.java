package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.module.impl.render.NameTag;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {

    @Inject(method = "submitNameDisplay", at = @At("HEAD"), cancellable = true)
    private void onRenderLabelIfPresent(S state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        NameTag esp = NameTag.get();
        if (esp == null || !esp.isEnabled()) return;
        if (state.entityType != net.minecraft.world.entity.EntityTypes.PLAYER || !esp.player.getValue()) return;
        if (state.nameTag == null) {
            ci.cancel();
        }
    }

    @Inject(method = "getNameTag", at = @At("HEAD"), cancellable = true)
    private void hookNametag(T entity, CallbackInfoReturnable<Component> cir) {
        NameTag esp = NameTag.get();
        if (esp == null || !esp.isEnabled()) return;
        if (entity instanceof Player p && esp.player.getValue()) {
            if (esp.ignoreNaked.getValue() && !NameTag.hasArmor(p)) return;
            cir.setReturnValue(null);
        }
    }
}