package daunleak.base.mixin;

import daunleak.base.manager.event_impl.ScoreboardEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTeam.class)
public class TeamMixin {

    @Inject(method = "getFormattedName(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;", at = @At("RETURN"), cancellable = true)
    private void onDecorateName(Component name, CallbackInfoReturnable<MutableComponent> cir) {
        MutableComponent result = cir.getReturnValue();
        if (result != null) {
            ScoreboardEvent event = new ScoreboardEvent(result);
            event.hook();
            if (event.getText() instanceof MutableComponent mutable) {
                cir.setReturnValue(mutable);
            } else if (event.getText() != null) {
                cir.setReturnValue(event.getText().copy());
            }
        }
    }
}
