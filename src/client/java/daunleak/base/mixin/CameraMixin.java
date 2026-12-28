package daunleak.base.mixin;

import daunleak.base.manager.event_impl.CameraPositionEvent;
import daunleak.base.manager.event_impl.EventRotation;
import daunleak.base.module.impl.render.InterpolateF5;
import daunleak.base.module.impl.render.NoRender;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract float getMaxZoom(float desiredCameraDistance);

    @Shadow
    protected abstract void move(float x, float y, float z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract boolean isDetached();

    @Shadow
    private Entity entity;

    @Shadow
    private Vec3 position;

    @Shadow @Final
    private BlockPos.MutableBlockPos blockPosition;

    @Unique
    private EventRotation night$rotationEvent;

    @Unique
    private float night$originalYaw;

    @Unique
    private float night$originalPitch;

    @Unique
    private boolean night$inverseView;

    @Inject(method = "update", at = @At("HEAD"))
    private void onUpdateHead(DeltaTracker tickCounter, CallbackInfo ci) {
        float tickProgress = tickCounter.getGameTimeDeltaPartialTick(false);
        Entity focusedEntity = this.entity;
        this.night$inverseView = !Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && Minecraft.getInstance().options.getCameraType().isMirrored();
        if (focusedEntity != null) {
            this.night$originalYaw = focusedEntity.getViewYRot(tickProgress);
            this.night$originalPitch = focusedEntity.getViewXRot(tickProgress);
            this.night$rotationEvent = new EventRotation(this.night$originalYaw, this.night$originalPitch, tickProgress);
            this.night$rotationEvent.hook();
        } else {
            this.night$rotationEvent = null;
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void allowSkyWithoutStatusEffects(CameraRenderState state, DeltaTracker tickCounter, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()
                && state.entityRenderState != null) {
            state.entityRenderState.doesMobEffectBlockSky = false;
        }
    }

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void onClipToSpace(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.noCameraClip.getValue()) {
            cir.setReturnValue(desiredCameraDistance);
        }
    }

    @Redirect(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private void redirectSetRotation(Camera instance, float yaw, float pitch) {
        if (this.night$rotationEvent != null && (this.night$rotationEvent.getYaw() != this.night$originalYaw
                || this.night$rotationEvent.getPitch() != this.night$originalPitch)) {
            this.setRotation(this.night$rotationEvent.getYaw(), this.night$rotationEvent.getPitch());
        } else {
            this.setRotation(yaw, pitch);
        }
    }

    @Redirect(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 2))
    private void redirectMirroredSetRotation(Camera instance, float yaw, float pitch) {
        if (this.night$inverseView && this.night$rotationEvent != null
                && (this.night$rotationEvent.getYaw() != this.night$originalYaw
                || this.night$rotationEvent.getPitch() != this.night$originalPitch)) {
            this.setRotation(this.night$rotationEvent.getYaw() + 180.0F, -this.night$rotationEvent.getPitch());
        } else {
            this.setRotation(yaw, pitch);
        }
    }

    @Redirect(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float redirectClipToSpace(Camera instance, float distance, float tickDelta) {
        if (!this.isDetached()) {
            return this.getMaxZoom(distance);
        }

        InterpolateF5 module = InterpolateF5.getInstance();
        if (module != null && module.isEnabled()) {
            return this.getMaxZoom(module.getInterpolatedDistance(tickDelta));
        }
        return this.getMaxZoom(distance);
    }

    @Redirect(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;move(FFF)V", ordinal = 0))
    private void redirectMoveBy(Camera instance, float x, float y, float z, float tickDelta) {
        float newY = y;
        if (this.isDetached()) {
            InterpolateF5 module = InterpolateF5.getInstance();
            if (module != null && module.isEnabled()) {
                newY += module.getInterpolatedHeightOffset(tickDelta);
            }
        }
        this.move(x, newY, z);
    }

    @Inject(method = "setPosition(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void posHook(Vec3 pos, CallbackInfo ci) {
        CameraPositionEvent event = new CameraPositionEvent(pos);
        event.hook();
        this.position = event.getPos();
        this.blockPosition.set(this.position.x, this.position.y, this.position.z);
        ci.cancel();
    }
}
