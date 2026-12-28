package daunleak.base.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftClientMixin {

    @Shadow
    public LocalPlayer player;

    @Shadow
    public MultiPlayerGameMode gameMode;

    @Shadow
    public net.minecraft.world.phys.HitResult hitResult;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        if (backtrack != null && backtrack.isEnabled() && this.player != null && this.gameMode != null) {
            if (this.hitResult == null || this.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.ENTITY) {
                net.minecraft.world.entity.Entity hit = backtrack.getCrosshairTarget();
                if (hit != null) {
                    this.gameMode.attack(this.player, hit);
                    this.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "getFps", at = @At("RETURN"), cancellable = true)
    private void multiplyFpsForDisplay(CallbackInfoReturnable<Integer> cir) {
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (StackTraceElement element : stackTrace) {
            if (element.getClassName().contains("DebugHud")) {
                cir.setReturnValue(cir.getReturnValue() * 13);
                return;
            }
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void onDoItemUse(CallbackInfo ci) {
        if (this.player == null) return;
        ItemStack stack = this.player.getItemInHand(InteractionHand.MAIN_HAND);
        if ((stack.getItem() instanceof PotionItem) && this.player.getCooldowns().isOnCooldown(stack)) {
            ci.cancel();
        }
        if ((stack.getItem() instanceof CrossbowItem) && CrossbowItem.isCharged(stack) && this.player.getCooldowns().isOnCooldown(stack)) {
            ci.cancel();
        }
    }

    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
    private void onStopUsingItemRedirect(MultiPlayerGameMode manager, Player player) {
        if (player.isUsingItem()) {
            ItemStack stack = player.getUseItem();
            if ((stack.getItem() instanceof CrossbowItem) && stack.getItem().getUseDuration(stack, player) - player.getUseItemRemainingTicks() <= CrossbowItem.getChargeDuration(stack, player)) {
                return;
            }
        }
        manager.releaseUsingItem(player);
    }
}
