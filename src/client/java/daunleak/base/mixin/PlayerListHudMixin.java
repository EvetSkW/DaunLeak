package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import daunleak.base.module.impl.render.BetterMinecraft;
import daunleak.base.module.impl.utils.NameProtect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerListHudMixin {

    @Shadow
    public abstract List<PlayerInfo> getPlayerInfos();

    @Unique
    private int currentEntryIndex = 0;

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void onGetPlayerName(PlayerInfo entry, CallbackInfoReturnable<Component> cir) {
        NameProtect protect = NameProtect.INSTANCE;
        if (protect == null || !protect.isEnabled()) return;
        Component original = cir.getReturnValue();
        if (original == null) return;
        Component modified = protect.formatTabPlayerName(entry, original);
        if (modified != null) {
            cir.setReturnValue(modified);
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void onRenderHead(GuiGraphicsExtractor context, int scaledWindowWidth, Scoreboard scoreboard, Objective objective, CallbackInfo ci) {
        this.currentEntryIndex = 0;
    }

    @WrapOperation(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"
            )
    )
    private void wrapEntryBackground(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
        BetterMinecraft betterMinecraft = BetterMinecraft.get();
        if (betterMinecraft != null && betterMinecraft.isEnabled() && betterMinecraft.customTab.getValue() && (y2 - y1 == 8)) {
            List<PlayerInfo> entries = this.getPlayerInfos();
            PlayerInfo entry = (entries != null && currentEntryIndex < entries.size()) ? entries.get(currentEntryIndex) : null;
            currentEntryIndex++;

            if (entry != null && betterMinecraft.renderTabBackground(context, x1, y1, x2, y2, entry)) {
                return;
            }
        }
        original.call(context, x1, y1, x2, y2, color);
    }
}
