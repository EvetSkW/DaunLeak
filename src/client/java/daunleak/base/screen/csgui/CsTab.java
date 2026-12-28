package daunleak.base.screen.csgui;

import daunleak.base.module.api.Category;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import lombok.Getter;

@Getter
public enum CsTab {
    COMBAT("Combat", "Q", Fonts.clickgui, Category.COMBAT),
    MOVEMENT("Movement", "R", Fonts.clickgui, Category.MOVEMENT),
    PLAYER("Player", "S", Fonts.clickgui, Category.PLAYER),
    RENDER("Render", "U", Fonts.clickgui, Category.RENDER),
    MISC("Misc", "V", Fonts.clickgui, Category.OTHER),
    COSMETICS("Cosmetics", "C", Fonts.clickgui, null),
    THEME("Theme", "T", Fonts.clickgui, null),
    SCRIPT("Script", "D", Fonts.clickgui, null);

    private final String title;
    private final String icon;
    private final Font iconFont;
    private final Category category;

    CsTab(String title, String icon, Font iconFont, Category category) {
        this.title = title;
        this.icon = icon;
        this.iconFont = iconFont;
        this.category = category;
    }

    public boolean isCategoryTab() {
        return category != null;
    }
}
