package daunleak.base.mixin;

import com.mojang.authlib.GameProfile;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.*;
import daunleak.base.module.impl.player.NoPush;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static daunleak.base.utils.annotation.IMinecraft.mc;

@Mixin(LocalPlayer.class)
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayer  {

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTickHead(CallbackInfo ci) {
        new EventUpdate().hook();
    }

    @Shadow
    public abstract boolean isUsingItem();

    public ClientPlayerEntityMixin(ClientLevel world, GameProfile profile) {
        super(world, profile);
    }

    @Redirect(method = "modifyInput", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec2;scale(F)Lnet/minecraft/world/phys/Vec2;", ordinal = 1))
    private Vec2 cancelItemSlowdown(Vec2 vec2f, float multiplier) {
        UsingItemEvent event = new UsingItemEvent(EventType.ON);
        event.hook();

        if (event.isCancelled() && this.isUsingItem() && !this.isPassenger()) {
            return vec2f.scale(1.0F);
        }

        return vec2f.scale(multiplier);
    }

    @ModifyVariable(
            method = "sendIsSprintingIfNeeded()V",
            at = @At(value = "STORE", ordinal = 0),
            ordinal = 0
    )
    private boolean modifySprintingFlag(boolean flag) {

        ActionEvent actionEvent = new ActionEvent(flag);
        actionEvent.hook();

        return actionEvent.isSprintState();
    }

    @Shadow public float xBob;
    @Shadow public float yBob;
    @Shadow public float xBobO;
    @Shadow public float yBobO;

    @Inject(method = "applyInput", at = @At("TAIL"))
    private void fixCameraRenderAngles(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player != (Object) this) return;
        Camera camera = mc.gameRenderer.mainCamera();
        xBob = xBobO + (camera.xRot() - xBobO) * 0.5F;
        yBob   = yBobO   + (camera.yRot()   - yBobO)   * 0.5F;
    }

    @Inject(method = "sendPosition", at = @At(value = "HEAD"), cancellable = true)
    private void preMotion(CallbackInfo ci) {
        MotionEvent event = new MotionEvent(getX(), getY(), getZ(), getViewYRot(1), getViewXRot(1), onGround());
        event.hook();
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
    public void pushOutOfBlocks(double x, double z, CallbackInfo ci) {
        NoPush noPush = Client.get().moduleManager().get(NoPush.class);
        if (noPush.block.getValue() && noPush.isEnabled()) ci.cancel();
    }

    @Shadow
    protected abstract void updateAutoJump(float dx, float dz);

    @Inject(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"), cancellable = true)
    public void onMoveHook(MoverType movementType, Vec3 movement, CallbackInfo ci) {
        MoveEvent event = new MoveEvent(movement);
        event.hook();
        double d = this.getX();
        double e = this.getZ();
        super.move(movementType, event.getMovement());
        this.updateAutoJump((float) (this.getX() - d), (float) (this.getZ() - e));
        this.addWalkedDistance((float) Math.hypot(this.getX() - d, this.getZ() - e) * 0.6F);
        new EventPostMove(Math.hypot(this.getX() - d, this.getZ() - e)).hook();
        ci.cancel();
    }

}
