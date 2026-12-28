package daunleak.base.display.interfaceimpl;

import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.RollingText;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

public class Information implements element {

    private static  float S = 1.0F;

    private static  float TEXT = 5.5F * S;
    private static  float ICON = 4.5F * S;

    private static  float H = 16F * S;
    private static  float RADIUS = 5F * S;

    private static  float ICON_X = 6F * S;
    private static  float ICON_Y = 5.7F * S;
    private static  float TEXT_X = 14F * S;
    private static  float TEXT_Y = 4.4F * S;

    private static  float BLOCK = 15F * S;
    private static  float AFTER_SEP = 7F * S;
    private static  float AFTER_ICON = 9F * S;

    private static final String SEPARATOR = " ; ";

    private final RollingText coordX = new RollingText(3F);
    private final RollingText coordY = new RollingText(3F);
    private final RollingText coordZ = new RollingText(3F);
    private final RollingText bpsText = new RollingText(3F);
    private final RollingText tpsText = new RollingText(3F);

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {

        S = 1.0F;
        TEXT = 5.5F * S;
        ICON = 4.5F * S;
        H = 16F * S;
        RADIUS = 5F * S;
        ICON_X = 6F * S;
        ICON_Y = 5.7F * S;
        TEXT_X = 14F * S;
        TEXT_Y = 4.4F * S;
        BLOCK = 15F * S;
        AFTER_SEP = 7F * S;
        AFTER_ICON = 9F * S;

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        double dx = mc.player.getX() - mc.player.lastX;
        double dz = mc.player.getZ() - mc.player.lastZ;

        float bps = (float) (Math.sqrt(dx * dx + dz * dz) * 20.0F);

        Font fonts = Fonts.gt_regular;

        coordX.set(String.valueOf((int) mc.player.getX()));
        coordY.set(String.valueOf((int) mc.player.getY()));
        coordZ.set(String.valueOf((int) mc.player.getZ()));

        bpsText.set(String.format(java.util.Locale.US, "%.1f", bps));
        tpsText.set(String.format(java.util.Locale.US, "%.1f", ServerUtil.TPS));

        float coordsW = coordX.width(fonts, TEXT) + coordY.width(fonts, TEXT) + coordZ.width(fonts, TEXT)
                + fonts.getWidth("xyz", TEXT) + fonts.getWidth(SEPARATOR, TEXT) * 2;

        float bpsW = bpsText.width(fonts, TEXT) + fonts.getWidth("bps", TEXT);
        float tpsW = tpsText.width(fonts, TEXT) + fonts.getWidth("tps", TEXT);

        float w = BLOCK + coordsW;

        float w2 = 57F * S + coordsW + bpsW + tpsW;

        float aHud = 0.75F;
        int bg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * aHud);
        RenderUtil.Render2D.glow(x, y, w2, H, ColorUtil.getColor(0, 0.18F * aHud), RADIUS, 12, 1);
        if (aHud > 0.01F) {
            RenderUtil.Blur.blur(x, y, w2, H, 1, RADIUS, bg);
        }
        RenderUtil.Render2D.rect(x, y, w2, H, bg, RADIUS);
        RenderUtil.Render2D.outline(x, y, w2, H, 0.5F * S, ThemeColor.getHudOutline(0.35F * aHud), RADIUS);

        Fonts.nightix_2.draw("W", x + ICON_X, y + ICON_Y, ICON, ColorUtil.getColor(210, 210, 225, 240));

        float cursor = x + TEXT_X;

        cursor += drawValue(fonts, coordX, "x", cursor, y + TEXT_Y);
        cursor += drawSeparator(fonts, cursor, y + TEXT_Y);
        cursor += drawValue(fonts, coordY, "y", cursor, y + TEXT_Y);
        cursor += drawSeparator(fonts, cursor, y + TEXT_Y);
        cursor += drawValue(fonts, coordZ, "z", cursor, y + TEXT_Y);

        float x2 = x + w + 2 * S;

        Fonts.icon.draw("C", x2, y + ICON_Y, ICON, ThemeColor.getSeparatorColor());

        x2 += AFTER_SEP;

        Fonts.nightix_2.draw("H", x2, y + ICON_Y, ICON, ColorUtil.getColor(210, 210, 225, 240));

        x2 += AFTER_ICON;

        drawValue(fonts, bpsText, "bps", x2, y + TEXT_Y);

        float x3 = x + w + 20F * S + bpsW;

        Fonts.icon.draw("C", x3, y + ICON_Y, ICON, ThemeColor.getSeparatorColor());

        x3 += AFTER_SEP;

        Fonts.nightix_2.draw("V", x3, y + ICON_Y, ICON, ColorUtil.getColor(210, 210, 225, 240));

        x3 += AFTER_ICON;

        drawValue(fonts, tpsText, "tps", x3, y + TEXT_Y);

        dragSetting.size.set(w2,H);

    }

    private float drawValue(Font font, RollingText value, String suffix, float x, float y) {
        value.draw(font, x, y, TEXT, ThemeColor.getHudText());

        float width = value.width(font, TEXT);

        font.draw(suffix, x + width, y, TEXT, ColorUtil.multAlpha(ThemeColor.getHudText(), 0.75f));

        return width + font.getWidth(suffix, TEXT);
    }

    private float drawSeparator(Font font, float x, float y) {
        font.draw(SEPARATOR, x, y, TEXT, ThemeColor.getSeparatorColor());

        return font.getWidth(SEPARATOR, TEXT);
    }
}
