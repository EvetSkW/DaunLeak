package daunleak.base.display.interfaceimpl;

import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.render.RollingText;

import java.util.LinkedHashMap;
import java.util.Map;

public class UseTrackerHud implements element {

    private static  float S = 1.0F;

    private static  float H = 16F * S;
    private static  float MIN_W = 60F * S;
    private static  float RADIUS = 5F * S;
    private static  float BASE_H = 4F * S;

    private static  float TITLE_TEXT = 7F * S;
    private static  float TITLE_ICON = 5F * S;
    private static  float ROW_TEXT = 6.5F * S;

    private static  float TITLE_ICON_X = 5F * S;
    private static  float TITLE_ICON_Y = 5.5F * S;
    private static  float TITLE_TEXT_X = 12.5F * S;
    private static  float TITLE_TEXT_Y = 3.4F * S;

    private static  float ROW_HEIGHT = 14F * S;
    private static  float ROW_BASE_W = 22F * S;
    private static  float ROW_PADDING_X = 5F * S;
    private static  float ROW_START_Y = 5F * S;
    private static  float ROW_ANIM_OFFSET = 15F * S;

    private static  float HEAD_TEXT_X = 15F * S;
    private static  float HEAD_ICON_Y = 0.9F * S;

    private static  float SEP_PADDING_X = 4F * S;
    private static  float SEP_OFFSET_Y = 3.2F * S;

    private final Animation animation1 = new EaseInOutQuad(300, 1);
    private final Animation animation2 = new EaseInOutQuad(300, 1);

    private float widthAnim = 0;

    private final daunleak.base.utils.animation.Animation headAnimation = new daunleak.base.utils.animation.Animation();
    private String head = "";

    private final Map<String, Row> rows = new LinkedHashMap<>();

    private static class Row {
        final RollingText time = new RollingText();
        final daunleak.base.utils.animation.Animation animation = new daunleak.base.utils.animation.Animation();
        boolean active;
        String label = "";
        int color;
    }

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {

    }

    private static String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "";
            case 2 -> " II";
            case 3 -> " III";
            case 4 -> " IV";
            case 5 -> " V";
            default -> " " + level;
        };
    }
}