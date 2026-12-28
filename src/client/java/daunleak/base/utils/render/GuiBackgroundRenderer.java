package daunleak.base.utils.render;

import daunleak.base.Client;
import daunleak.base.display.ClickGui;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

public class GuiBackgroundRenderer {

    private final GrayscalePipeline grayscalePipeline = new GrayscalePipeline();
    private final MenuRaysPipeline raysPipeline = new MenuRaysPipeline();

    public boolean effect(String name) {
        if (Client.get() == null || Client.get().moduleManager() == null) return false;
        ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
        return gui != null && gui.effect.getValue(name);
    }

    public void render(float mouseX, float mouseY, int screenWidth, int screenHeight, float globalAnim, float scale, boolean exit) {
        if (globalAnim <= 0.001f) return;

        if (effect("Серый фон")) grayscalePipeline.draw(globalAnim);
        if (effect("Размывать фон")) {
            if (!ScreenBlur.isReady()) {
                ScreenBlur.capture(1);
            }
            RenderUtil.Blur.blur(0, 0, screenWidth, screenHeight, globalAnim, 0, ColorUtil.getColor(0, 0));
        }

        if (effect("Затемнять фон")) {
            RenderUtil.Images.texture(Identifier.of("client", "textures/frame/background.png"), 0, 0, screenWidth, screenHeight, ColorUtil.multAlpha(ThemeColor.getHudColor(), globalAnim));
        }

        if (effect("Шейдер")) {
            int rayBase = ThemeColor.getHudColor();
            raysPipeline.draw(globalAnim, ColorUtil.replAlpha(ColorUtil.multDark(rayBase, 0.5F), 0.9F * globalAnim), ColorUtil.replAlpha(rayBase, 0.9F * globalAnim), 0.1F, 0.08F, 0.26F);
        }
    }
}
