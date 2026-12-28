package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import daunleak.base.Client;
import daunleak.base.module.impl.player.NoPush;
import daunleak.base.module.impl.render.ShaderEsp;
import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin implements IMinecraft {
    @ModifyExpressionValue(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;isLocalInstanceAuthoritative()Z",
                    ordinal = 1
            )
    )
    public boolean fixFalldistanceValue(boolean original) {
        if ((Object) this == mc.player) {
            return true;
        }

        return original;
    }

    @Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true)
    private void client$getTargetingMargin(CallbackInfoReturnable<Float> cir) {
        daunleak.base.module.impl.combat.HitBox hitBox = daunleak.base.module.impl.combat.HitBox.get();
        if (hitBox != null && hitBox.isEnabled()) {
            Entity self = (Entity) (Object) this;
            if (self != mc.player) {
                if (!hitBox.onlyPlayers.getValue() || self instanceof Player) {
                    cir.setReturnValue(cir.getReturnValue() + hitBox.expand.getValue());
                }
            }
        }
    }

    @Inject(method = "isCurrentlyGlowing", at = @At("RETURN"), cancellable = true)
    private void espMarkGlowing(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) return;
        ShaderEsp esp = ShaderEsp.getInstance();
        if (esp != null && esp.isEnabled() && ShaderEsp.isEspTarget((Entity)(Object)this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void espFriendTeamColor(CallbackInfoReturnable<Integer> cir) {
        ShaderEsp esp = ShaderEsp.getInstance();
        if (esp == null || !esp.isEnabled()) return;
        Entity self = (Entity)(Object)this;
        if (!(self instanceof Player p)) return;
        if (Client.get().friendManager().isFriend(p.getName().getString())) {
            cir.setReturnValue(0x55FF55);
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void onPushAwayFrom(Entity entity, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;

        if (!(self instanceof LocalPlayer)) {
            return;
        }

        NoPush noPush = NoPush.get();
        if (noPush == null || !noPush.isEnabled()) {
            return;
        }

        if (entity instanceof Player && noPush.entity.getValue()) {
            ci.cancel();
        } else if (entity instanceof LivingEntity && !(entity instanceof Player) && noPush.entity.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "isPushedByFluid", at = @At("HEAD"), cancellable = true)
    public void isPushedByFluids(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this != mc.player) return;
        NoPush noPush = NoPush.get();
        if (noPush != null && noPush.isEnabled() && noPush.block.getValue()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    public void isPushable(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this != mc.player) return;
        NoPush noPush = NoPush.get();
        if (noPush != null && noPush.isEnabled() && noPush.entity.getValue()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "shouldRenderAtSqrDistance(D)Z", at = @At("HEAD"), cancellable = true)
    private void daunleak$fixItemEntityRenderDistance(double distance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ItemEntity) {
            cir.setReturnValue(distance < 4096.0);
        }
    }
}
