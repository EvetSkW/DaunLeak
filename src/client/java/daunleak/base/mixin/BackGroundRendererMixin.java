package daunleak.base.mixin;

import daunleak.base.manager.event_impl.FogEvent;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public class BackGroundRendererMixin {

    @Unique
    private static final ThreadLocal<FogEvent> FOG_EVENT = new ThreadLocal<>();

    @Inject(method = "setupFog", at = @At("HEAD"))
    private void onApplyFogHead(Camera camera, int fogType, DeltaTracker tickCounter, float viewDistance, ClientLevel world, CallbackInfoReturnable<FogData> cir) {
        FogEvent event = new FogEvent();
        event.hook();
        if (event.isCancelled()) {
            FOG_EVENT.set(event);
        } else {
            FOG_EVENT.remove();
        }
    }

    @Inject(method = "setupFog", at = @At("RETURN"), cancellable = true)
    private void onApplyFogReturn(Camera camera, int fogType, DeltaTracker tickCounter, float viewDistance, ClientLevel world, CallbackInfoReturnable<FogData> cir) {
        FogEvent event = FOG_EVENT.get();
        if (event != null && event.isCancelled()) {
            FogData data = cir.getReturnValue();
            int color = event.getColor();
            Vector4f fogColor = data.color;
            fogColor.set(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color), ColorUtil.alphaf(color));
            data.environmentalStart = 2.0F;
            data.environmentalEnd = event.getDistance();
            data.skyEnd = event.getDistance();
            data.cloudEnd = event.getDistance();
        }
        FOG_EVENT.remove();
    }
}
