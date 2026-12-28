package daunleak.base.mixin;

import daunleak.base.module.impl.movement.Sprint;
import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin extends LivingEntity implements IMinecraft {

    protected PlayerEntityMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(method = "hasBlindnessEffect", at = @At("HEAD"), cancellable = true)
    private void onHasBlindnessEffect(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this != mc.player) return;
        Sprint sprint = Sprint.INSTANCE;
        if (sprint != null && sprint.isEnabled()) {
            cir.setReturnValue(false);
        }
    }
}
