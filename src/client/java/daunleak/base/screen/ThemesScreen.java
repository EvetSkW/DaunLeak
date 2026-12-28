package daunleak.base.screen;

import com.mojang.blaze3d.platform.InputConstants;
import daunleak.base.Client;
import daunleak.base.display.ClickGui;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.GuiBackgroundRenderer;
import daunleak.base.utils.render.Render2D;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import daunleak.base.utils.math.InputCodes;

public class ThemesScreen extends Screen implements IMinecraft {

    private final Screen parent;
    private final GuiBackgroundRenderer backgroundRenderer = new GuiBackgroundRenderer();
    private final Animation openAnim = new Animation();
    private final ThemesPanel themesPanel = new ThemesPanel();
    private boolean exit = false;
    private float scaleFix = 1F;
    private double lastMouseX;
    private double lastMouseY;
    private long openTime = 0;

    public ThemesScreen(Screen parent) {
        super(Component.literal("Themes"));
        this.parent = parent;
    }

    public ThemesScreen() {
        this(null);
    }

    @Override
    protected void init() {
        openTime = System.currentTimeMillis();
        exit = false;
        GuiSounds.open();
        openAnim.run(1, 0.25F, Easings.SINE_OUT);
    }

    private void updateScaleFix() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() != null) {
            float targetScale = 2F;
            float currentScale = (float) mc.getWindow().getGuiScale();
            scaleFix = targetScale / currentScale;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        closeCheck();
        openAnim.update();
        updateMovementKeys();
        updateScaleFix();

        Minecraft mc = Minecraft.getInstance();
        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        float scaledMouseX = (float) (mouseX / scaleFix);
        float scaledMouseY = (float) (mouseY / scaleFix);
        lastMouseX = scaledMouseX;
        lastMouseY = scaledMouseY;

        float globalAlpha = (float) openAnim.get();

        ClickGui clickGui = Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(ClickGui.class) : null;
        float scale = clickGui != null ? clickGui.size.getValue() : 1.0f;
        MenuScreen.S = scale;

        backgroundRenderer.render(scaledMouseX, scaledMouseY, screenWidth, screenHeight, globalAlpha, scale, exit);

        Render2D.beginOverlay();
        try {
            float panelW = 105.0f * scale;
            float panelH = 295.0f * scale;
            float maxHeight = screenHeight - 40 * scale;
            if (panelH > maxHeight) {
                panelH = maxHeight;
            }
            float panelX = (screenWidth - panelW) / 2.0f;
            float panelY = (screenHeight - panelH) / 2.0f;

            if (exit) {
                panelY += 40 * scale - 40 * scale * globalAlpha;
            } else {
                panelY += -40 * scale + 40 * scale * globalAlpha;
            }

            themesPanel.getBounds().set(panelX, panelY, panelW, panelH);
            themesPanel.render(context, scaledMouseX, scaledMouseY, delta, globalAlpha);
        } finally {
            Render2D.endOverlay();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        updateScaleFix();
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);

        if (themesPanel.mouseClicked(mouseX, mouseY, click.button())) {
            return true;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        updateScaleFix();
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);
        themesPanel.mouseReleased(mouseX, mouseY, click.button());
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        updateScaleFix();
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);
        themesPanel.mouseDragged(mouseX, mouseY, click.button());
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
        updateScaleFix();
        float mouseX = (float) (mouseXRaw / scaleFix);
        float mouseY = (float) (mouseYRaw / scaleFix);

        if (themesPanel.mouseScrolled(mouseX, mouseY, verticalAmount)) {
            GuiSounds.scroll();
            return true;
        }

        return super.mouseScrolled(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        int key = input.key();

        if (key == InputCodes.KEY_ESCAPE) {
            shouldCloseOnEsc();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (!exit) {
            openAnim.run(0, 0.25F, Easings.SINE_IN);
            exit = true;
            GuiSounds.close();
        }
        return false;
    }

    private void closeCheck() {
        if (exit && openAnim.isFinished()) {
            if (parent != null) {
                Minecraft.getInstance().gui.setScreen(parent);
            } else {
                onClose();
            }
            exit = false;
        }
    }

    private void updateMovementKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getWindow() == null || mc.options == null) return;

        KeyMapping[] movementKeys = {
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight,
                mc.options.keyJump,
                mc.options.keySprint,
                mc.options.keyShift
        };

        for (KeyMapping keyBinding : movementKeys) {
            if (keyBinding == null) continue;
            boolean isPhysicalPressed = InputConstants.isKeyDown(keyBinding.getDefaultKey().getValue());
            keyBinding.setDown(isPhysicalPressed);
        }
    }
}
