package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import daunleak.base.utils.player.Spectator;
import net.minecraft.client.resources.sounds.BiomeAmbientSoundsHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BiomeAmbientSoundsHandler.class)
public class BiomeEffectSoundPlayerMixin {

    @ModifyExpressionValue(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;position()Lnet/minecraft/world/phys/Vec3;"
            ),
            require = 0
    )
    private Vec3 spectator$ambientPos(Vec3 original) {
        Entity target = Spectator.getTarget();
        return target != null ? target.position() : original;
    }

    @ModifyExpressionValue(
            method = "lambda$tick$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"),
            require = 0
    )
    private double spectator$moodX(double original) {
        Entity target = Spectator.getTarget();
        return target != null ? target.getX() : original;
    }

    @ModifyExpressionValue(
            method = "lambda$tick$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEyeY()D"),
            require = 0
    )
    private double spectator$moodY(double original) {
        Entity target = Spectator.getTarget();
        return target != null ? target.getEyeY() : original;
    }

    @ModifyExpressionValue(
            method = "lambda$tick$1",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"),
            require = 0
    )
    private double spectator$moodZ(double original) {
        Entity target = Spectator.getTarget();
        return target != null ? target.getZ() : original;
    }
}
