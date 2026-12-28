package daunleak.base.module.api;

import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
public enum Category {

    COMBAT("Combat", "Q"),
    MOVEMENT("Movement", "R"),
    RENDER("Render", "U"),
    PLAYER("Player", "S"),
    OTHER("Misc", "V");

    private final String name;
    private final String icon;

    Category(String name, String icon) {
        this.name = name;
        this.icon = icon;
    }

    public String getName() { return name; }
    public String getIcon() { return icon; }
    public daunleak.base.utils.render.font.Font getIconFont() { return daunleak.base.utils.render.font.Fonts.clickgui; }

    public Animation alphaS = new EaseInOutQuad(300,1);
    public Animation alphaS2 = new EaseInOutQuad(300,1);

    public daunleak.base.utils.animation.Animation animation = new daunleak.base.utils.animation.Animation();

}