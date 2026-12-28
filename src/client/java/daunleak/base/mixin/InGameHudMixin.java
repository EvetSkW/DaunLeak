package daunleak.base.mixin;

import daunleak.base.manager.DragComponent;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.module.impl.render.NoRender;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.ScreenBlur;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import daunleak.base.Client;

@Mixin(Hud.class)
public abstract class InGameHudMixin  {

    @Shadow
    private void extractTabList(GuiGraphicsExtractor context, DeltaTracker tickCounter) {}

    @Unique
    private boolean daunleak$renderingTab = false;

    @Inject(method = "extractTabList", at = @At("HEAD"), cancellable = true)
    private void onRenderPlayerList(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        if (!daunleak$renderingTab) {
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    public void onRender(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        ScreenBlur.frame();

        Screen screen = mc.gui.screen();

        if (isLoadingScreen(screen)) return;

        context.nextStratum();
        Render2D.beginOverlay();

        context.pose().pushMatrix();

        EventDisplay event = new EventDisplay(context, tickCounter.getGameTimeDeltaPartialTick(false));

        Client.get().componentManager().get(DragComponent.class).post(context.pose());
        Client.get().render2D().flushAll();

        event.hook();

        Client.get().render2D().flushAll();

        context.pose().popMatrix();
        Render2D.endOverlay();

        daunleak$renderingTab = true;
        this.extractTabList(context, tickCounter);
        daunleak$renderingTab = false;
    }

    @Inject(
            method = "extractEffects(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onRenderStatusEffectOverlay(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {

        ci.cancel();
    }

    @Unique
    private boolean isLoadingScreen(Screen screen) {
        if (screen == null) return false;
        String className = screen.getClass().getSimpleName().toLowerCase();
        String fullName = screen.getClass().getName().toLowerCase();
        if (className.contains("loading")) return true;
        if (className.contains("progress")) return true;
        if (className.contains("connecting")) return true;
        if (className.contains("downloading")) return true;
        if (className.contains("terrain")) return true;
        if (className.contains("generating")) return true;
        if (className.contains("saving")) return true;
        if (className.contains("reload")) return true;
        if (className.contains("resource")) return true;
        if (className.contains("pack")) return true;
        if (fullName.contains("mojang")) return true;
        return false;
    }

    @Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderNauseaOverlay(GuiGraphicsExtractor context, float nauseaStrength, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderScoreboard(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreScoreboard.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractBossOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderBossBar(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreBossBar.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderHotbar(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        daunleak.base.display.InterFace interFace = daunleak.base.display.InterFace.getInstance();
        if (interFace != null && interFace.isEnabled() && interFace.element.getValue("Hotbar")) {
            ci.cancel();
        }
    }

    @Unique
    private boolean daunleak$mainHudShifted = false;

    @Inject(method = "extractHotbarAndDecorations", at = @At("HEAD"))
    private void onRenderMainHudHead(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        daunleak.base.display.InterFace interFace = daunleak.base.display.InterFace.getInstance();
        if (interFace != null && interFace.isEnabled() && interFace.element.getValue("Hotbar")) {
            float s = 1.0F;
            context.pose().pushMatrix();
            context.pose().translate(0.0F, -9.0F * s);
            daunleak$mainHudShifted = true;
        }
    }

    @Inject(method = "extractHotbarAndDecorations", at = @At("TAIL"))
    private void onRenderMainHudTail(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        if (daunleak$mainHudShifted) {
            daunleak$mainHudShifted = false;
            context.pose().popMatrix();
        }
    }
}
