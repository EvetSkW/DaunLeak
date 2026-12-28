package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import daunleak.base.module.impl.render.WorldTweaks;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Environment(EnvType.CLIENT)
@Mixin(Level.class)
public abstract class ClientWorldPropertiesMixin {
    @ModifyReturnValue(method = {"getOverworldClockTime", "getDefaultClockTime"}, at = @At("RETURN"))
    private long hookTime(long original) {
        WorldTweaks worldTweaks = WorldTweaks.get();
        if (worldTweaks != null && worldTweaks.isEnabled() && worldTweaks.changeTime.getValue()) {
            return worldTweaks.getCustomTime();
        }
        return original;
    }
}
