package daunleak.base.mixin;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventType;
import daunleak.base.manager.event_impl.UsingItemEvent;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class ClientPlayerInteractionManagerMixin {

    @Inject(method = "useItem", at = @At(value = "RETURN"))
    public void interactItemHook(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue() instanceof InteractionResult.Success success && !success.swingSource().equals(InteractionResult.SwingSource.PREDICTED)) {
            UsingItemEvent event = new UsingItemEvent(EventType.PRE);
            event.hook();
        }
    }
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void onAttackEntity(Player player, Entity target, CallbackInfo ci) {
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        daunleak.base.module.impl.combat.AttackAura aura = daunleak.base.module.impl.combat.AttackAura.get();
        boolean backtrackAllowed = backtrack != null && backtrack.isEnabled()
                && (aura == null || !aura.isEnabled() || aura.attackBacktrack.getValue());

        if (backtrackAllowed) {
            backtrack.apply(target);
        }

        AttackEvent event = new AttackEvent(target);
        event.hook();

        if (event.isCancelled()) {
            if (backtrackAllowed) {
                backtrack.restore(target);
            }
            ci.cancel();
        }
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void onAttackEntityPost(Player player, Entity target, CallbackInfo ci) {
        daunleak.base.module.impl.combat.Backtrack backtrack = daunleak.base.module.impl.combat.Backtrack.get();
        if (backtrack != null) {
            backtrack.restore(target);
        }
    }

    @Inject(method = "releaseUsingItem", at = @At("HEAD"),cancellable = true)
    public void stopUsingItemHook(CallbackInfo ci) {
        UsingItemEvent event = new UsingItemEvent(EventType.POST);
        event.hook();
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "useItem", at = @At(value = "HEAD"), cancellable = true)
    private void gameModeHook(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        UsingItemEvent event = new UsingItemEvent(EventType.START);
        event.hook();
        if (event.isCancelled()) cir.setReturnValue(InteractionResult.PASS);
    }

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void lockSelectedItemDrop(LocalPlayer player, boolean entireStack, CallbackInfo ci) {
        daunleak.base.module.impl.player.LockSlot lockSlot = daunleak.base.Client.get().moduleManager().get(daunleak.base.module.impl.player.LockSlot.class);
        if (lockSlot == null || !lockSlot.isEnabled()) return;
        int slot = player.getInventory().getSelectedSlot();
        if (lockSlot.isSlotLocked(slot) || lockSlot.isDropProtected(player.getMainHandItem(), slot)) {
            ci.cancel();
        }
    }

}
