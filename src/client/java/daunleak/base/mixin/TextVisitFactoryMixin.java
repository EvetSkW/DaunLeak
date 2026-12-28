package daunleak.base.mixin;

import daunleak.base.manager.event_impl.TextFactoryEvent;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = {StringDecomposer.class})
public class TextVisitFactoryMixin {

    @ModifyArg(at = @At(value = "INVOKE", target = "Lnet/minecraft/util/StringDecomposer;iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z", ordinal = 0), method = {"iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z" }, index = 0)
    private static String adjustText(String text) {
        TextFactoryEvent event = new TextFactoryEvent(text);
        event.hook();
        return event.getText();
    }

}
