package daunleak.base.mixin;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.ScreenCloseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static daunleak.base.utils.annotation.IMinecraft.mc;

import daunleak.base.utils.network.NetworkFixer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

@Mixin(Connection.class)
public class ClientConnectionMixin {

    static {
        NetworkFixer.applyNetworkFixes();
    }

    @Unique
    private static boolean stackOverflowFix;

    @Inject(method = "genericsFtw", at = @At("HEAD"), cancellable = true)
    private static <T extends PacketListener> void triggerReceivePacketEvent(Packet<T> packet, PacketListener listener, CallbackInfo ci) {
        EventPacket event = new EventPacket(packet, EventPacket.Type.RECEIVE);
        event.hook();

        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    public void triggerSendPacketEvent(Packet<?> packet, CallbackInfo ci) {

        if (stackOverflowFix) return;
        EventPacket event = new EventPacket(packet,EventPacket.Type.SEND);
        event.hook();

        if (event.isCancelled()) {
            ci.cancel();
        }

        Packet<?> newPacket = event.getPacket();
        if (newPacket != packet) {
            ci.cancel();

            stackOverflowFix = true;
            mc.getConnection().send(newPacket);
            stackOverflowFix = false;
        }
        if (packet instanceof ServerboundContainerClosePacket closePacket) {
            Minecraft mc = Minecraft.getInstance();
            ScreenCloseEvent screenCloseEvent = new ScreenCloseEvent(
                    mc.gui.screen(),
                    closePacket.getContainerId()
            );
            screenCloseEvent.hook();
            if (screenCloseEvent.isCancelled()) {
                ci.cancel();
            }
        }
    }
}
