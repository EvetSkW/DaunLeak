package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import daunleak.base.manager.event_impl.EventMoveInput;
import daunleak.base.manager.event_impl.InputEvent;
import net.minecraft.client.Options;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

    @ModifyExpressionValue(method = "tick", at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/world/entity/player/Input;"))
    private Input tickHook(Input original) {
        InputEvent event = new InputEvent(original);
        event.hook();
        return event.getInput();
    }
    @Shadow
    @Final
    private Options options;

    @Unique
    private float abobaGetMovementMultiplier(boolean positive, boolean negative) {
        if (positive == negative) {
            return 0.0F;
        } else {
            return positive ? 1.0F : -1.0F;
        }
    }

    @Inject(method = "tick",at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/KeyboardInput;keyPresses:Lnet/minecraft/world/entity/player/Input;",ordinal = 0, shift = At.Shift.AFTER), cancellable = true)
    public void injectInputEvent(CallbackInfo ci) {

        EventMoveInput event = new EventMoveInput(this.keyPresses,
                abobaGetMovementMultiplier(this.keyPresses.forward(), this.keyPresses.backward()),
                abobaGetMovementMultiplier(this.keyPresses.left(), this.keyPresses.right())
        );
        event.hook();

        if (event.isCancelled()) return;

        float forward = event.getForward();
        float strafe = event.getStrafe();
        this.moveVector = new Vec2(strafe, forward).normalized();
        this.keyPresses = new Input(
                forward > 0,
                forward < 0,
                strafe > 0,
                strafe < 0,
                event.getInput().jump(),
                event.getInput().shift(),
                event.getInput().sprint()
        );
        ci.cancel();
    }
}
