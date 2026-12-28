package daunleak.base.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.utils.math.DarkUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import daunleak.base.utils.network.NetworkFixer;

@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public class ClientMixin {

    static {
        NetworkFixer.applyNetworkFixes();
    }

    @Inject(method = "resizeGui", at = @At("TAIL"))
    private void applyDarkMode(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        DarkUtils.enableImmersiveDarkMode(client.getWindow().handle());
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void publishClientTick(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;

        if (client.isPaused()) {
            return;
        }

        LocalPlayer player = client.player;
        ClientLevel world = client.level;
        if (player == null || world == null) {
            return;
        }

        Client.eventHandler().post(new EventTick());
    }

    @Inject(method = "createTitle", at = @At("RETURN"), cancellable = true)
    private void getWindowTitle(CallbackInfoReturnable<String> cir) {

        cir.setReturnValue("Minecraft 26.3");

    }

}
