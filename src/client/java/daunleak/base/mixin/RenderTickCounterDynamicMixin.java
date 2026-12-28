package daunleak.base.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import daunleak.base.utils.player.ITimerSpeed;

@Mixin(targets = "net.minecraft.client.DeltaTracker$Timer")
public class RenderTickCounterDynamicMixin implements ITimerSpeed {

    @Unique
    private float speed = 1.0F;

    @Shadow private float deltaTicks;

    @Override
    public float getSpeed() {
        return this.speed;
    }

    @Override
    public void setSpeed(float speed) {
        this.speed = speed;
    }

    @Inject(
            method = "advanceGameTime(J)I",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/DeltaTracker$Timer;lastMs:J",
                    shift = At.Shift.AFTER
            )
    )
    private void applySpeedToDelta(long timeMillis, CallbackInfoReturnable<Integer> cir) {

        this.deltaTicks *= this.speed;
    }
}