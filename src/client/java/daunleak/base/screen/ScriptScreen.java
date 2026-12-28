package daunleak.base.screen;

import daunleak.base.Client;
import daunleak.base.display.ClickGui;
import daunleak.base.module.impl.utils.Script;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class ScriptScreen extends Screen implements IMinecraft {

    private final Screen parent;
    private final daunleak.base.utils.render.GuiBackgroundRenderer backgroundRenderer = new daunleak.base.utils.render.GuiBackgroundRenderer();
    private final Animation openAnim = new Animation();
    private final ScriptsPanel scriptsPanel = new ScriptsPanel();
    private boolean exit = false;
    private float scaleFix = 1F;
    private double lastMouseX;
    private double lastMouseY;
    private long openTime = 0;

    public ScriptScreen(Screen parent) {
        super(Text.literal("Script Editor"));
        this.parent = parent;
    }

    public ScriptScreen() {
        this(null);
    }

    @Override
    protected void init() {
        openTime = System.currentTimeMillis();
        exit = false;
        GuiSounds.open();
        openAnim.run(1, 0.25F, Easings.SINE_OUT);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        closeCheck();
        openAnim.update();
        updateMovementKeys();

        MinecraftClient mc = MinecraftClient.getInstance();
        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getScaleFactor();
        scaleFix = targetScale / currentScale;

        int screenWidth = (int) (mc.getWindow().getScaledWidth() / scaleFix);
        int screenHeight = (int) (mc.getWindow().getScaledHeight() / scaleFix);

        float scaledMouseX = (float) (mouseX / scaleFix);
        float scaledMouseY = (float) (mouseY / scaleFix);
        lastMouseX = scaledMouseX;
        lastMouseY = scaledMouseY;

        float globalAlpha = (float) openAnim.get();

        ClickGui clickGui = Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(ClickGui.class) : null;
        float scale = clickGui != null ? clickGui.size.getValue() : 1.0f;

        backgroundRenderer.render(scaledMouseX, scaledMouseY, screenWidth, screenHeight, globalAlpha, scale, exit);

        Render2D.beginOverlay();
        try {
            float panelW = Math.min(screenWidth - 20 * scale, 340.0f * scale);
            float panelH = Math.min(screenHeight - 30 * scale, 320.0f * scale);
            float panelX = (screenWidth - panelW) / 2.0f;
            float panelY = (screenHeight - panelH) / 2.0f;

            if (exit) {
                panelY += 40 * scale - 40 * scale * globalAlpha;
            } else {
                panelY += -40 * scale + 40 * scale * globalAlpha;
            }

            scriptsPanel.getBounds().set(panelX, panelY, panelW, panelH);
            scriptsPanel.render(context, scaledMouseX, scaledMouseY, delta, globalAlpha);
        } finally {
            Render2D.endOverlay();
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);

        if (scriptsPanel.mouseClicked(mouseX, mouseY, click.button())) {
            return true;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
        float mouseX = (float) (mouseXRaw / scaleFix);
        float mouseY = (float) (mouseYRaw / scaleFix);

        if (scriptsPanel.mouseScrolled(mouseX, mouseY, verticalAmount)) {
            GuiSounds.scroll();
            return true;
        }

        return super.mouseScrolled(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();

        Script scriptMod = Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(Script.class) : null;
        int scriptBindKey = (scriptMod != null && scriptMod.bind != null) ? scriptMod.bind.get() : -1;

        if (scriptBindKey > 0 && key == scriptBindKey) {
            if (System.currentTimeMillis() - openTime > 200) {
                shouldCloseOnEsc();
            }
            return true;
        }

        if (scriptsPanel.keyPressed(input)) {
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE) {
            shouldCloseOnEsc();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (scriptsPanel.charTyped(input)) {
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (scriptsPanel != null && scriptsPanel.isEditingCode()) {
            scriptsPanel.setEditingCode(false);
            return false;
        }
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
                MinecraftClient.getInstance().setScreen(parent);
            } else {
                close();
            }
            exit = false;
        }
    }

    private void updateMovementKeys() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getWindow() == null || mc.options == null) return;

        KeyBinding[] movementKeys = {
                mc.options.forwardKey,
                mc.options.backKey,
                mc.options.leftKey,
                mc.options.rightKey,
                mc.options.jumpKey,
                mc.options.sprintKey,
                mc.options.sneakKey
        };

        boolean canMove = scriptsPanel == null || !scriptsPanel.isEditingCode();
        for (KeyBinding keyBinding : movementKeys) {
            if (keyBinding == null) continue;
            boolean isPhysicalPressed = canMove && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
            keyBinding.setPressed(isPhysicalPressed);
        }
    }

    @Override
    public void close() {
        super.close();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.options != null) {
            KeyBinding[] movementKeys = {
                    mc.options.forwardKey,
                    mc.options.backKey,
                    mc.options.leftKey,
                    mc.options.rightKey,
                    mc.options.jumpKey,
                    mc.options.sprintKey,
                    mc.options.sneakKey
            };
            for (KeyBinding keyBinding : movementKeys) {
                if (keyBinding != null) {
                    keyBinding.setPressed(false);
                }
            }
        }
    }
}
