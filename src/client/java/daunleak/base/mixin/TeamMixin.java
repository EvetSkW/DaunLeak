package daunleak.base.mixin;

import daunleak.base.manager.event_impl.ScoreboardEvent;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Team.class)
public class TeamMixin {

    @Inject(method = "decorateName(Lnet/minecraft/text/Text;)Lnet/minecraft/text/MutableText;", at = @At("RETURN"), cancellable = true)
    private void onDecorateName(Text name, CallbackInfoReturnable<MutableText> cir) {
        MutableText result = cir.getReturnValue();
        if (result != null) {
            ScoreboardEvent event = new ScoreboardEvent(result);
            event.hook();
            if (event.getText() instanceof MutableText mutable) {
                cir.setReturnValue(mutable);
            } else if (event.getText() != null) {
                cir.setReturnValue(event.getText().copy());
            }
        }
    }
}
