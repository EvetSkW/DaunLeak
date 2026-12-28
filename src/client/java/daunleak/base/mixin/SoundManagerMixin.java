package daunleak.base.mixin;

import daunleak.base.module.impl.utils.HitSound;
import daunleak.base.module.impl.render.MaceSounds;
import daunleak.base.module.impl.utils.WorldSounds;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class SoundManagerMixin {

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;", at = @At("HEAD"), cancellable = true)
    private void onPlaySound(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        if (sound != null && sound.getId() != null) {
            String path = sound.getId().getPath();

            WorldSounds worldSounds = WorldSounds.getInstance();
            if (worldSounds != null && worldSounds.isEnabled()) {
                if (worldSounds.shouldCancelSound(path)) {
                    cir.setReturnValue(null);
                    return;
                }
            }

            if (MaceSounds.isMaceSound(path)) {
                MaceSounds maceSounds = MaceSounds.getInstance();
                if (maceSounds != null && maceSounds.isEnabled()) {
                    cir.setReturnValue(null);
                    maceSounds.playMaceSound();
                }
            }

            if (isAttackSound(path)) {
                HitSound hitSound = HitSound.getInstance();
                if (hitSound != null && hitSound.isEnabled()) {
                    cir.setReturnValue(null);
                }
            }
        }
    }

    private static boolean isAttackSound(String soundPath) {
        if (soundPath == null) return false;

        return soundPath.equals("entity.player.attack.strong")
            || soundPath.equals("entity.player.attack.weak")
            || soundPath.equals("entity.player.attack.crit")
            || soundPath.equals("entity.player.attack.knockback")
            || soundPath.equals("entity.player.attack.nodamage")
            || soundPath.equals("entity.player.attack.sweep");
    }
}
