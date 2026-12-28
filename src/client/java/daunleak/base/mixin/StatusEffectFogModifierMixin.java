package daunleak.base.mixin;

import daunleak.base.module.impl.render.NoRender;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectFogEnvironment.class)
public abstract class StatusEffectFogModifierMixin {

    @Shadow
    public abstract Holder<MobEffect> getMobEffect();

    @Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
    private void onShouldApply(@Nullable FogType submersionType, Entity cameraEntity, CallbackInfoReturnable<Boolean> cir) {
        NoRender noRender = NoRender.getInstance();
        if (!noRender.isEnabled()) return;

        Holder<MobEffect> effect = this.getMobEffect();

        if (noRender.ignoreZalupa.getValue() && effect == MobEffects.BLINDNESS) {
            cir.setReturnValue(false);
        }

        if (noRender.ignoreZalupa.getValue() && effect == MobEffects.DARKNESS) {
            cir.setReturnValue(false);
        }
    }
}