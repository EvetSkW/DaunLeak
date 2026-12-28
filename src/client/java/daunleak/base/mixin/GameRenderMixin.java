package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import daunleak.base.Client;
import daunleak.base.module.impl.render.NoRender;
import daunleak.base.screen.Menu;
import daunleak.base.inventorypreset.InventoryPresetOverlay;
import daunleak.base.screen.HandsEditor;
import daunleak.base.utils.player.Spectator;
import daunleak.base.utils.render.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import daunleak.base.module.impl.render.MotionBlur;
import daunleak.base.utils.render.MotionBlurPipeline;
import daunleak.base.utils.render.IGameRenderer;

@Mixin(GameRenderer.class)
public abstract class GameRenderMixin implements IGameRenderer {

    @Inject(method = "close", at = @At("RETURN"))
    private void onClose(CallbackInfo ci) {
        if (Client.get() != null && Client.get().render2D() != null) {
            Client.get().render2D().close();
        }
        MotionBlurPipeline.close();
        daunleak.base.utils.render.AtmospherePipeline.close();
    }

    @Inject(method = "renderBlur", at = @At("HEAD"), cancellable = true, require = 0)
    private void onRenderBlur(CallbackInfo ci) {
        if (client != null && (
                client.currentScreen instanceof daunleak.base.screen.MenuScreen
                || client.currentScreen instanceof daunleak.base.screen.CosmeticsGuiScreen
                || client.currentScreen instanceof daunleak.base.screen.ScriptScreen
                || client.currentScreen instanceof daunleak.base.screen.ThemesScreen
                || client.currentScreen instanceof daunleak.base.screen.Menu
                || client.currentScreen instanceof daunleak.base.screen.AltManagerScreen
                || client.currentScreen instanceof daunleak.base.screen.MainMenuScreen
                || client.currentScreen instanceof daunleak.base.screen.EspNameTagCustomizerScreen
                || client.currentScreen instanceof daunleak.base.screen.InventoryPresetScreen
                || client.currentScreen instanceof daunleak.base.screen.CustomSwingAnimationScreen
        )) {
            ci.cancel();
        }
    }

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    @Final
    private GuiRenderer guiRenderer;

    @Shadow
    @Final
    private FogRenderer fogRenderer;

    @Shadow
    @Final
    GuiRenderState guiState;

    @Override
    public GuiRenderer daunleak$getGuiRenderer() {
        return this.guiRenderer;
    }

    @Override
    public FogRenderer daunleak$getFogRenderer() {
        return this.fogRenderer;
    }

    @Override
    public GuiRenderState daunleak$getGuiState() {
        return this.guiState;
    }

    @Override
    public void daunleak$flushGui() {
        if (this.guiRenderer != null && this.fogRenderer != null && this.guiState != null) {
            try {
                this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
                this.guiState.clear();
            } catch (Exception ignored) {}
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", shift = At.Shift.AFTER))
    private void afterGuiRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (client.world == null || client.player == null) return;
        if (isLoadingScreen(client.currentScreen)) return;
        if (client.getOverlay() != null) return;
        if (!shouldRenderOnTop(client.currentScreen)) return;

        guiState.clear();

        int mouseX = (int) client.mouse.getScaledX(client.getWindow());
        int mouseY = (int) client.mouse.getScaledY(client.getWindow());
        float tickDelta = tickCounter.getTickProgress(false);

        DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);

        if (client.currentScreen instanceof Menu menu) {
            menu.renderOverlay(context, tickCounter);
        }

        if (client.currentScreen instanceof InventoryScreen) {
            InventoryPresetOverlay.render(context, mouseX, mouseY);
        }

        guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
    }

    @ModifyExpressionValue(method = "renderWorld", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
    private float onNauseaDistortion(float original) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            return 0.0F;
        }
        return original;
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void onTiltViewWhenHurt(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreScreenShake.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void onShowFloatingItem(net.minecraft.item.ItemStack stack, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreTotemPop.getValue()) {
            ci.cancel();
        }
    }
    @Unique
    private boolean shouldRenderOnTop(Screen screen) {
        if (screen == null) return true;
        if (screen instanceof Menu) return true;
        if (screen instanceof daunleak.base.screen.EspNameTagCustomizerScreen) return true;

        if (screen instanceof ChatScreen) return true;

        return screen instanceof InventoryScreen;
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

    @Shadow
    public abstract float getFov(Camera camera, float tickDelta, boolean changingFov);

    @Shadow
    @Final
    private Camera camera;

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void spectator$hideHand(CallbackInfo ci) {
        if (Spectator.isActive()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V",
                    shift = At.Shift.AFTER
            )
    )
    private void captureHandsForEditor(RenderTickCounter tickCounter, CallbackInfo ci) {
        HandsEditor editor = HandsEditor.getInstance();
        if (editor.isActive()) {
            editor.captureAfterHands();
        }
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = {"ldc=hand"}))
    public void hookWorldRender(RenderTickCounter tickCounter, CallbackInfo ci, @Local(ordinal = 0) Matrix4f projection, @Local(ordinal = 1) Matrix4f view, @Local(ordinal = 0) float tickDelta, @Local MatrixStack matrixStack) {
        if (client.world == null || client.player == null) return;

        MatrixStack worldSpaceStack = new MatrixStack();

        worldSpaceStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
        worldSpaceStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(camera.getYaw() + 180.0F));

        RenderUtil.Render3D.lastProjMat.set(client.gameRenderer.getBasicProjectionMatrix(getFov(camera, tickDelta, true)));
        RenderUtil.Render3D.lastModMat.set(RenderSystem.getModelViewMatrix());
        RenderUtil.Render3D.lastWorldSpaceMatrix.set(worldSpaceStack.peek().getPositionMatrix());
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void hookMotionBlur(RenderTickCounter tickCounter, CallbackInfo ci) {
        MotionBlur motionBlur = MotionBlur.get();
        if (motionBlur != null && motionBlur.isEnabled()) {
            motionBlur.render();
        }
    }
}
