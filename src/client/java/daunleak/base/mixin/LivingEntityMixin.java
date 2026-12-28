package daunleak.base.mixin;

import daunleak.base.manager.event_impl.EventJump;
import daunleak.base.manager.event_impl.SwingDurationEvent;
import daunleak.base.module.impl.movement.NoDelay;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin implements IMinecraft {

    @Shadow
    public abstract boolean hasEffect(Holder<MobEffect> effect);

    @Shadow @Nullable
    public abstract MobEffectInstance getEffect(Holder<MobEffect> effect);

    @ModifyConstant(method = "aiStep", constant = @Constant(intValue = 10))
    private int modifyJumpTicks(int original) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof LocalPlayer) {
            NoDelay noDelay = NoDelay.get();
            if (noDelay != null && noDelay.isEnabled() && noDelay.jump.getValue()) {
                return (int) MathUtil.randomInt(0,3);
            }
        }
        return original;
    }

    @Inject(method = "getModifiedSwingDuration", at = @At("HEAD"), cancellable = true)
    private void swingProgressHook(SwingAnimation animation, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != mc.player) {
            return;
        }

        SwingDurationEvent event = new SwingDurationEvent();
        event.hook();

        if (event.isCancelled()) {
            float animationDuration = event.getAnimation();
            if (MobEffectUtil.hasDigSpeed(mc.player)) animationDuration *= (6 - (1 + MobEffectUtil.getDigSpeedAmplification(mc.player)));
            else animationDuration *= (hasEffect(MobEffects.MINING_FATIGUE) ? 6 + (1 + getEffect(MobEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6);
            cir.setReturnValue((int) animationDuration);
        }
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("HEAD"))
    private void onSwingHand(InteractionHand hand, SwingAnimation animation, boolean updateTracking, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == mc.player) {
            LivingEntity.SwingState state = ((LivingEntityAccessor) (Object) this).daunleak$getSwingState();
            ((SwingStateAccessor) state).daunleak$setCurrentSwing(null);
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    public void jumpYo(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof LocalPlayer) {
            new EventJump().hook();
        }
    }

}
