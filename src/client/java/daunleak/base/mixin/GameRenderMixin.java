package daunleak.base.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import daunleak.base.Client;
import daunleak.base.module.impl.render.NoRender;
import daunleak.base.screen.Menu;
import daunleak.base.inventorypreset.InventoryPresetOverlay;
import daunleak.base.screen.HandsEditor;
import daunleak.base.utils.player.Spectator;
import daunleak.base.utils.render.RenderUtil;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.fog.FogRenderer;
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

    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true, require = 0)
    private void onRenderBlur(CallbackInfo ci) {
        if (minecraft != null && (
                minecraft.gui.screen() instanceof daunleak.base.screen.MenuScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.CosmeticsGuiScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.ScriptScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.ThemesScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.Menu
                || minecraft.gui.screen() instanceof daunleak.base.screen.AltManagerScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.MainMenuScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.EspNameTagCustomizerScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.InventoryPresetScreen
                || minecraft.gui.screen() instanceof daunleak.base.screen.CustomSwingAnimationScreen
        )) {
            ci.cancel();
        }
    }

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private GuiRenderer guiRenderer;

    @Shadow
    @Final
    private FogRenderer fogRenderer;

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
        return ((GuiRendererAccessor) this.guiRenderer).daunleak$getRenderState();
    }

    @Override
    public void daunleak$flushGui() {
        if (this.guiRenderer != null && this.fogRenderer != null) {
            try {
                GuiRenderState state = ((GuiRendererAccessor) this.guiRenderer).daunleak$getRenderState();
                this.guiRenderer.render();
                state.reset();
            } catch (Exception ignored) {}
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V", shift = At.Shift.AFTER))
    private void afterGuiRender(CallbackInfo ci) {
        if (minecraft.level == null || minecraft.player == null) return;
        if (isLoadingScreen(minecraft.gui.screen())) return;
        if (minecraft.gui.overlay() != null) return;
        if (!shouldRenderOnTop(minecraft.gui.screen())) return;

        GuiRenderState guiRenderState = ((GuiRendererAccessor) this.guiRenderer).daunleak$getRenderState();
        guiRenderState.reset();

        int mouseX = (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        int mouseY = (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());

        GuiGraphicsExtractor context = new GuiGraphicsExtractor(minecraft, guiRenderState, mouseX, mouseY);

        if (minecraft.gui.screen() instanceof Menu menu) {
            menu.renderOverlay(context);
        }

        if (minecraft.gui.screen() instanceof InventoryScreen) {
            InventoryPresetOverlay.render(context, mouseX, mouseY);
        }

        guiRenderer.render();
    }

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
    private float onNauseaDistortion(float original) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            return 0.0F;
        }
        return original;
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void onTiltViewWhenHurt(CameraRenderState cameraRenderState, PoseStack matrices, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreScreenShake.getValue()) {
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
    @Final
    private Camera mainCamera;

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void spectator$hideHand(CameraRenderState cameraRenderState, PlayerRenderState playerRenderState, GpuTextureView textureView, CallbackInfo ci) {
        if (Spectator.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "render3dHud", at = @At("RETURN"))
    private void captureHandsForEditor(CameraRenderState cameraRenderState, PlayerRenderState playerRenderState,
                                       OptionsRenderState optionsRenderState, boolean renderHand, CallbackInfo ci) {
        HandsEditor editor = HandsEditor.getInstance();
        if (editor.isActive()) {
            editor.captureAfterHands();
        }
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", args = {"ldc=level"}))
    public void hookWorldRender(CallbackInfo ci) {
        if (minecraft.level == null || minecraft.player == null) return;

        PoseStack worldSpaceStack = new PoseStack();

        worldSpaceStack.rotate(Axis.XP.rotationDegrees(mainCamera.xRot()));
        worldSpaceStack.rotate(Axis.YP.rotationDegrees(mainCamera.yRot() + 180.0F));

        RenderUtil.Render3D.lastProjMat.set(daunleak.base.utils.render.RenderProjections.level(minecraft));
        RenderUtil.Render3D.lastModMat.set(RenderSystem.getModelViewMatrixCopy());
        RenderUtil.Render3D.lastWorldSpaceMatrix.set(worldSpaceStack.last().pose());
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void hookMotionBlur(CallbackInfo ci) {
        MotionBlur motionBlur = MotionBlur.get();
        if (motionBlur != null && motionBlur.isEnabled()) {
            motionBlur.render();
        }
    }
}
