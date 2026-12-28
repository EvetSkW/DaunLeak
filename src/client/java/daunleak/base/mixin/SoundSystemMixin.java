package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import daunleak.base.module.impl.utils.WorldSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
public class SoundSystemMixin {

    @ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
    private float modifyAdjustedVolume(float original, SoundInstance sound) {
        WorldSounds worldSounds = WorldSounds.getInstance();
        if (worldSounds != null && worldSounds.isEnabled()) {
            return original * worldSounds.getVolumeMultiplier();
        }
        return original;
    }
}
