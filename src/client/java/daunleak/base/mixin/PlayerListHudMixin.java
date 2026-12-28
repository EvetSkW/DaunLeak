package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import daunleak.base.module.impl.render.BetterMinecraft;
import daunleak.base.module.impl.utils.NameProtect;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {

    @Shadow
    public abstract List<PlayerListEntry> collectPlayerEntries();

    @Unique
    private int currentEntryIndex = 0;

    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void onGetPlayerName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        NameProtect protect = NameProtect.INSTANCE;
        if (protect == null || !protect.isEnabled()) return;
        Text original = cir.getReturnValue();
        if (original == null) return;
        Text modified = protect.formatTabPlayerName(entry, original);
        if (modified != null) {
            cir.setReturnValue(modified);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void onRenderHead(DrawContext context, int scaledWindowWidth, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
        this.currentEntryIndex = 0;
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
            )
    )
    private void wrapEntryBackground(DrawContext context, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
        BetterMinecraft betterMinecraft = BetterMinecraft.get();
        if (betterMinecraft != null && betterMinecraft.isEnabled() && betterMinecraft.customTab.getValue() && (y2 - y1 == 8)) {
            List<PlayerListEntry> entries = this.collectPlayerEntries();
            PlayerListEntry entry = (entries != null && currentEntryIndex < entries.size()) ? entries.get(currentEntryIndex) : null;
            currentEntryIndex++;

            if (entry != null && betterMinecraft.renderTabBackground(context, x1, y1, x2, y2, entry)) {
                return;
            }
        }
        original.call(context, x1, y1, x2, y2, color);
    }
}
