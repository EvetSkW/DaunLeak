package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import daunleak.base.module.impl.render.WorldTweaks;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Environment(EnvType.CLIENT)
@Mixin(ClientWorld.Properties.class)
public abstract class ClientWorldPropertiesMixin {
    @Shadow private long time;

    @Shadow private long timeOfDay;

    @ModifyReturnValue(method = "getTimeOfDay", at = @At("RETURN"))
    private long hookGetTime(long original) {
        WorldTweaks wt = WorldTweaks.get();
        if (wt != null && wt.isEnabled() && wt.changeTime.getValue()) {
            return wt.getCustomTime();
        }
        return this.timeOfDay;
    }
}

