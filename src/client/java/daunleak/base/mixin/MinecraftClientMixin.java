package daunleak.base.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PotionItem;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Shadow
    public ClientPlayerEntity player;

    @Shadow
    public ClientPlayerInteractionManager interactionManager;

    @Shadow
    public net.minecraft.util.hit.HitResult crosshairTarget;

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        if (backtrack != null && backtrack.isEnabled() && this.player != null && this.interactionManager != null) {
            if (this.crosshairTarget == null || this.crosshairTarget.getType() != net.minecraft.util.hit.HitResult.Type.ENTITY) {
                net.minecraft.entity.Entity hit = backtrack.getCrosshairTarget();
                if (hit != null) {
                    this.interactionManager.attackEntity(this.player, hit);
                    this.player.swingHand(Hand.MAIN_HAND);
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "getCurrentFps", at = @At("RETURN"), cancellable = true)
    private void multiplyFpsForDisplay(CallbackInfoReturnable<Integer> cir) {
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (StackTraceElement element : stackTrace) {
            if (element.getClassName().contains("DebugHud")) {
                cir.setReturnValue(cir.getReturnValue() * 13);
                return;
            }
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void onDoItemUse(CallbackInfo ci) {
        if (this.player == null) return;
        ItemStack stack = this.player.getStackInHand(Hand.MAIN_HAND);
        if ((stack.getItem() instanceof PotionItem) && this.player.getItemCooldownManager().isCoolingDown(stack)) {
            ci.cancel();
        }
        if ((stack.getItem() instanceof CrossbowItem) && CrossbowItem.isCharged(stack) && this.player.getItemCooldownManager().isCoolingDown(stack)) {
            ci.cancel();
        }
    }

    @Redirect(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;stopUsingItem(Lnet/minecraft/entity/player/PlayerEntity;)V"))
    private void onStopUsingItemRedirect(ClientPlayerInteractionManager manager, PlayerEntity player) {
        if (player.isUsingItem()) {
            ItemStack stack = player.getActiveItem();
            if ((stack.getItem() instanceof CrossbowItem) && stack.getItem().getMaxUseTime(stack, player) - player.getItemUseTimeLeft() <= CrossbowItem.getPullTime(stack, player)) {
                return;
            }
        }
        manager.stopUsingItem(player);
    }
}
