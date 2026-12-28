package daunleak.base.mixin;

import daunleak.base.manager.DragComponent;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.module.impl.render.NoRender;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.ScreenBlur;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.DrawContext;

import daunleak.base.Client;
import net.minecraft.client.MinecraftClient;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin  {

    @Shadow
    private void renderPlayerList(DrawContext context, RenderTickCounter tickCounter) {}

    @Unique
    private boolean daunleak$renderingTab = false;

    @Inject(method = "renderPlayerList", at = @At("HEAD"), cancellable = true)
    private void onRenderPlayerList(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!daunleak$renderingTab) {
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    public void onRender(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;

        ScreenBlur.frame();

        Screen screen = mc.currentScreen;

        if (isLoadingScreen(screen)) return;

        context.createNewRootLayer();
        Render2D.beginOverlay();

        context.getMatrices().pushMatrix();

        EventDisplay event = new EventDisplay(context, tickCounter.getTickProgress(false));

        Client.get().componentManager().get(DragComponent.class).post(context.getMatrices());
        Client.get().render2D().flushAll();

        event.hook();

        Client.get().render2D().flushAll();

        context.getMatrices().popMatrix();
        Render2D.endOverlay();

        daunleak$renderingTab = true;
        this.renderPlayerList(context, tickCounter);
        daunleak$renderingTab = false;
    }

    @Inject(
            method = "renderStatusEffectOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onRenderStatusEffectOverlay(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {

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

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderNauseaOverlay(DrawContext context, float nauseaStrength, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderScoreboard(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreScoreboard.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderBossBarHud", at = @At("HEAD"), cancellable = true)
    private void onRenderBossBar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreBossBar.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        daunleak.base.display.InterFace interFace = daunleak.base.display.InterFace.getInstance();
        if (interFace != null && interFace.isEnabled() && interFace.element.getValue("Hotbar")) {
            ci.cancel();
        }
    }

    @Unique
    private boolean daunleak$mainHudShifted = false;

    @Inject(method = "renderMainHud", at = @At("HEAD"))
    private void onRenderMainHudHead(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        daunleak.base.display.InterFace interFace = daunleak.base.display.InterFace.getInstance();
        if (interFace != null && interFace.isEnabled() && interFace.element.getValue("Hotbar")) {
            float s = 1.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0F, -9.0F * s);
            daunleak$mainHudShifted = true;
        }
    }

    @Inject(method = "renderMainHud", at = @At("TAIL"))
    private void onRenderMainHudTail(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (daunleak$mainHudShifted) {
            daunleak$mainHudShifted = false;
            context.getMatrices().popMatrix();
        }
    }
}
