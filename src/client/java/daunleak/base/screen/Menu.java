package daunleak.base.screen;

import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.render.*;
import daunleak.base.Client;

import daunleak.base.manager.Theme;
import daunleak.base.display.ClickGui;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import daunleak.base.screen.editor.OverlayEditor;
import daunleak.base.screen.editor.OverlayEditors;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.Keyboard;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiMusicPlayer;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class Menu extends Screen implements IMinecraft {

    public static float S = 1.0F;

    public Menu() {
        super(Component.literal("MenuNight"));
    }

    boolean exit = false;

    public daunleak.base.utils.animation.Animation glomalAnim = new daunleak.base.utils.animation.Animation();

    private final HandsEditor handsEditor = HandsEditor.getInstance();

    private float scaleFix = 1F;

    double lastMouseX;
    double lastMouseY;

    private final List<GUIPanel> panels = new ArrayList<>();

    public static Theme selectedTheme;
    public static Theme preSelectedTheme;
    public static Theme[] themes;
    public static Animation animation14 = new EaseInOutQuad(300, 1);
    public static Animation animCategoryReset = new EaseInOutQuad(300, 1);
    public static Animation animUserInfo = new EaseInOutQuad(300, 1);

    public static Animation animation1 = new EaseInOutQuad(300, 1);
    public static Animation animation2 = new EaseInOutQuad(300, 1);
    public static Animation animation3 = new EaseInOutQuad(300, 1);
    public static Animation animation4 = new EaseInOutQuad(300, 1);

    public Category active = Category.COMBAT;

    private SliderSetting draggingSlider = null;
    private BindSetting activeBind = null;

    private Module bindingModule = null;

    private StringSetting activeString = null;
    private String stringBuffer = "";

    private ColorSetting draggingColor = null;
    private int draggingColorBar = 0;

    public static boolean searchActive = false;

    private static String searchQuery = "";
    private long searchTypeTime = System.currentTimeMillis();

    private final Animation animSearchFocus = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final Animation animSearchText = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final Animation animSearchEmpty = new EaseInOutQuad(300, 1, Direction.BACKWARDS);

    private static final int SEARCH_LIMIT = 24;

    private final HashMap<String, Animation> chipAnims = new HashMap<>();

    private Animation chipAnim(String key) {
        return chipAnims.computeIfAbsent(key, k -> new EaseInOutQuad(300, 1));
    }

    private final HashMap<String, Long> marqueeStartTimes = new HashMap<>();
    private final HashMap<String, Float> marqueeOffsets = new HashMap<>();

    private float getMarqueeOffset(String key, String text, float maxWidth, Font font, float fontSize) {
        float textWidth = font.getWidth(text, fontSize);
        if (textWidth <= maxWidth) {
            marqueeStartTimes.remove(key);
            marqueeOffsets.remove(key);
            return 0F;
        }

        long now = System.currentTimeMillis();
        long startTime = marqueeStartTimes.computeIfAbsent(key, k -> now);
        long elapsed = now - startTime;

        float cycle = 8000F;
        float phase = (elapsed % (long)cycle) / cycle;

        float maxScroll = textWidth - maxWidth + 10 * S;
        float offset;

        if (phase < 0.1875F) {
            offset = 0F;
        } else if (phase < 0.5625F) {
            float t = (phase - 0.1875F) / 0.375F;
            offset = -maxScroll * smoothEase(t);
        } else if (phase < 0.75F) {
            offset = -maxScroll;
        } else {
            float t = (phase - 0.75F) / 0.25F;
            offset = -maxScroll * (1F - smoothEase(t));
        }

        marqueeOffsets.put(key, offset);
        return offset;
    }

    private float smoothEase(float t) {
        return t * t * (3F - 2F * t);
    }

    private final GrayscalePipeline grayscalePipeline = new GrayscalePipeline();
    private final MenuRaysPipeline raysPipeline = new MenuRaysPipeline();

    private boolean effect(String name) {
        ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
        return gui != null && gui.effect.getValue(name);
    }

    private final HashMap<String, Float> descHeights = new HashMap<>();

    private float descHeight(Font font, String desc) {
        return descHeights.computeIfAbsent(desc + "_" + S, d -> font.getWrappedHeight(desc, 125 * S, 6 * S));
    }

    private final HashMap<String, float[]> smoothVals = new HashMap<>();

    private float smooth(String key, float target) {
        float[] v = smoothVals.computeIfAbsent(key, k -> new float[]{target});
        v[0] += (target - v[0]) * 0.2F;
        return v[0];
    }

    private final java.util.IdentityHashMap<Setting<?>, Animation> visAnims = new java.util.IdentityHashMap<>();

    private float visAnim(Module f, Setting<?> setting) {
        Animation a = visAnims.computeIfAbsent(setting, k -> new EaseInOutQuad(300, 1));
        a.setDirection(setting.getVisible().get() ? Direction.FORWARDS : Direction.BACKWARDS);
        return a.getOutput();
    }

    private float chipsHeight(Iterable<String> values, float width) {
        Font font = Fonts.gt_regular;
        float px = 0, py = 0;
        for (String val : values) {
            float tw = font.getWidth(val, 5 * S) + 6 * S;
            if (px + tw > width && px > 0) { px = 0; py += 9 * S; }
            px += tw + 3 * S;
        }
        return py + 8 * S;
    }

    private final java.util.IdentityHashMap<Setting<?>, float[]> chipsHeights = new java.util.IdentityHashMap<>();

    private float chipsHeight(Setting<?> key, Iterable<String> values, float width) {
        float[] cached = chipsHeights.get(key);
        if (cached != null && cached[0] == width) return cached[1];
        float height = chipsHeight(values, width);
        chipsHeights.put(key, new float[]{width, height});
        return height;
    }

    private float modeChipsHeight(ModeSetting s, float width) {
        return chipsHeight(s, s.values, width);
    }

    private float multiChipsHeight(MultiBooleanSetting s, float width) {
        float[] cached = chipsHeights.get(s);
        if (cached != null && cached[0] == width) return cached[1];
        return chipsHeight(s, multiNames(s), width);
    }

    private String query() { return searchQuery.trim().toLowerCase(); }
    private boolean searching() { return !query().isEmpty(); }

    private boolean moduleVisible(Module f) {
        String q = query();
        if (q.isEmpty()) return f.getCategory() == active;
        return f.getName().toLowerCase().contains(q) || f.getBigName().toLowerCase().contains(q) || f.getDesc().toLowerCase().contains(q) || f.getCategory().getName().toLowerCase().contains(q);
    }

    private int searchResults() {
        int count = 0;
        for (Module f : Client.get().moduleManager().values()) if (moduleVisible(f)) count++;
        return count;
    }

    private void searchChanged() {
        searchTypeTime = System.currentTimeMillis();

        for (GUIPanel panel : panels) {
            panel.getScrollAnimation().run(0, 0.2F, Easings.LINEAR);
        }
    }

    private void clearSearch() {
        if (searchQuery.isEmpty()) return;
        searchQuery = "";
        searchChanged();
    }

    private java.util.List<String> multiNames(MultiBooleanSetting s) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (BooleanSetting b : s.getValues()) names.add(b.getName());
        return names;
    }

    @Override
    protected void init() {
        exit = false;
        searchActive = false;
        searchTypeTime = System.currentTimeMillis();
        bindingModule = null;
        GuiSounds.open();
        GuiMusicPlayer.start(0.15F);
        glomalAnim.run(1, 0.25F, Easings.SINE_OUT);
        selectedTheme = Client.get().guiManager().getCurrentTheme();
        preSelectedTheme = Client.get().guiManager().getCurrentTheme();
        themes = Theme.values();

        panels.clear();
        for (Category category : Category.values()) {
            panels.add(new GUIPanel(category));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    private GifTexture gif;

    private void loadGif() {
        if (gif != null) return;
        try {
            var res = mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath("client", "textures/gui.gif"));
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    gif = new GifTexture(in);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        closeCheck();
        glomalAnim.update();
        mouseX = (int) (mouseX / scaleFix);
        mouseY = (int) (mouseY / scaleFix);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    public void renderOverlay(GuiGraphicsExtractor context) {
        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        scaleFix = targetScale / currentScale;

        int screenWidth  = (int) (mc.getWindow().getGuiScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        float globalAnim = glomalAnim.get();

        final float scissorScale = currentScale;

        if (context != null) context.pose().pushMatrix();

        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) {
            float editorMouseX = (float) (mc.mouseHandler.getScaledXPos(mc.getWindow()) / scaleFix);
            float editorMouseY = (float) (mc.mouseHandler.getScaledYPos(mc.getWindow()) / scaleFix);
            editor.render(screenWidth, screenHeight, editorMouseX, editorMouseY, globalAnim);
            Render2D.endOverlay();
            if (context != null) context.pose().popMatrix();
            return;
        }

        if (effect("Серый фон")) grayscalePipeline.draw(globalAnim);
        ScreenBlur.capture(1);
        if (effect("Размывать фон")) {
            RenderUtil.Blur.blur(0, 0, screenWidth, screenHeight, globalAnim, 0, ColorUtil.getColor(0, 0));
        }
        if (effect("Затемнять фон")) {
            RenderUtil.Images.texture(Identifier.fromNamespaceAndPath("client","textures/frame/background.png"), 0, 0, screenWidth, screenHeight, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));
        }

        float shaderMouseX = (float) (mc.mouseHandler.getScaledXPos(mc.getWindow()) / scaleFix);
        float shaderMouseY = (float) (mc.mouseHandler.getScaledYPos(mc.getWindow()) / scaleFix);

        if (effect("Шейдер")) {
            int rayBase = ColorUtil.client();
            raysPipeline.draw(globalAnim, ColorUtil.replAlpha(ColorUtil.multDark(rayBase, 0.5F), 0.9F * globalAnim), ColorUtil.replAlpha(rayBase, 0.9F * globalAnim), 0.1F, 0.08F, 0.26F);
        }

        ScreenBlur.capture();

        S = Client.get().moduleManager().get(ClickGui.class).size.getValue();

        float w = 550 * S;
        float h = 300 * S;
        float x = screenWidth / 2F - w / 2;
        float y = screenHeight / 2F - h / 2 + (exit ? 60 * S - 60 * S * globalAnim : -60 * S + 60 * S * globalAnim);

        Font draw = Fonts.gt_regular;
        Font regular = Fonts.gt_regular;
        Font icons = Fonts.icon;
        Font guiicon = Fonts.gui;

        ScreenBlur.capture();

        float ht = 20 * S;
        float wt = 105 * S;
        float xt = x + 6 * S;
        float yt = y - 5 * S - ht;

        RenderUtil.Render2D.glow(xt, yt, wt, ht - 0.5F * S, ColorUtil.getColor(0, 0.15F * globalAnim), 7.5F * S, 15, 1);
        RenderUtil.Blur.blur(xt, yt, wt, ht, globalAnim, 7.5F * S, ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), globalAnim));
        RenderUtil.Images.texture(Identifier.fromNamespaceAndPath("client","textures/frame/rectthemegui.png"), xt, yt, wt, ht, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));

        float xtd = x + 12.5F * S;
        float ytd = yt + 6F * S;

        for (Theme theme : themes) {
            theme.animation.setDirection(theme == selectedTheme ? Direction.FORWARDS : Direction.BACKWARDS);
            float anPC = theme.animation.getOutput();

            RenderUtil.Render2D.rect(xtd + 0.75F * S * anPC, ytd + 0.75F * S * anPC, 8 * S - 1.5F * S * anPC, 8 * S - 1.5F * S * anPC, ColorUtil.replAlpha(theme.getClient(), (0.5F + 0.5F * anPC) * globalAnim), 8 * S);
            RenderUtil.Render2D.outline(xtd - 0.5F * S * anPC, ytd - 0.5F * S * anPC, 8 * S + 1 * S * anPC, 8 * S + 1 * S * anPC, 0.25F * S, ColorUtil.replAlpha(theme.getClient(), (1.0F * anPC) * globalAnim), 8 * S);
            RenderUtil.Render2D.glow(xtd + 0.75F * S * anPC, ytd + 0.75F * S * anPC, 8 * S - 1.5F * S * anPC, 8 * S - 1.5F * S * anPC, ColorUtil.replAlpha(theme.getClient(), (0.1F * anPC) * globalAnim), 8 * S, 7, 1);

            xtd += 14 * S;
        }

        Category[] categories = Category.values();
        int numPanels = panels.size();

        float totalPanelsWidth = 0;
        for (GUIPanel panel : panels) {
            totalPanelsWidth += panel.getBounds().z;
        }
        float spacing = 8 * S;
        totalPanelsWidth += (numPanels - 1) * spacing;

        float startX = (screenWidth - totalPanelsWidth) / 2;
        float panelY = (screenHeight - panels.get(0).getBounds().w) / 2 + (exit ? 60 * S - 60 * S * globalAnim : -60 * S + 60 * S * globalAnim);

        float currentX = startX;
        for (GUIPanel panel : panels) {
            panel.getBounds().x = currentX;
            panel.getBounds().y = panelY;

            List<Module> filteredModules = new ArrayList<>();
            for (Module module : Client.get().moduleManager().values()) {

                if (module.getCategory() != panel.getCategory()) {
                    continue;
                }

                if (searching() && !moduleVisible(module)) {
                    continue;
                }

                filteredModules.add(module);
            }

            panel.setModules(filteredModules);
            panel.render(context, (int) lastMouseX, (int) lastMouseY, 1.0f, globalAnim);

            currentX += panel.getBounds().z + spacing;
        }

        float searchBarX = startX;
        float searchBarY = panelY + panels.get(0).getBounds().w + 10 * S;
        float searchBarW = totalPanelsWidth;
        float searchBarH = 22 * S;

        boolean searchHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, searchBarX, searchBarY, searchBarW, searchBarH);
        animation3.setDirection(searchHover || searchActive ? Direction.FORWARDS : Direction.BACKWARDS);
        animSearchFocus.setDirection(searchActive ? Direction.FORWARDS : Direction.BACKWARDS);
        animSearchText.setDirection(!searchQuery.isEmpty() ? Direction.FORWARDS : Direction.BACKWARDS);

        float hvs = animation3.getOutput();
        float focus = animSearchFocus.getOutput();
        float typed = animSearchText.getOutput();

        RenderUtil.Render2D.glow(searchBarX, searchBarY, searchBarW, searchBarH, ColorUtil.getColor(0, 0.04F * globalAnim), 6 * S, 8, 1);
        RenderUtil.Render2D.rect(searchBarX, searchBarY, searchBarW, searchBarH, ColorUtil.overCol(ColorUtil.getColor(0, 0.15F * globalAnim), ColorUtil.getColor(25, 0.3F * globalAnim), Math.max(hvs, focus)), 6 * S);
        RenderUtil.Render2D.outline(searchBarX, searchBarY, searchBarW, searchBarH, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * focus), 6 * S);

        guiicon.draw("A", searchBarX + 8 * S, searchBarY + 8 * S, 6 * S, ColorUtil.overCol(ColorUtil.getColor(255, globalAnim * (0.3F + 0.5F * hvs)), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * (0.3F + 0.7F * hvs)), hvs));

        float xSearchText = searchBarX + 8 * S + 12 * S;
        float wSearchText = searchBarW - (xSearchText - searchBarX) - 12 * S;

        float hidePlaceholder = Math.max(typed, focus);
        if (hidePlaceholder < 0.99F) {
            regular.draw("Search", xSearchText, searchBarY + 7 * S + 4 * S * hidePlaceholder, 7 * S, ColorUtil.getColor(255, globalAnim * (1 - hidePlaceholder) * (0.3F + 0.5F * hvs)));
        }
        if (typed > 0.01F) {
            regular.drawFadingTextReverse(searchQuery, xSearchText, searchBarY + 7 * S - 4 * S * (1 - typed), wSearchText, ColorUtil.getColor(255, globalAnim * typed * (0.5F + 0.5F * Math.max(hvs, focus))), 7 * S);
        }

        boolean justTyped = System.currentTimeMillis() - searchTypeTime < 500;
        float caretTarget = focus * (justTyped || (System.currentTimeMillis() / 500) % 2 == 0 ? 1F : 0F);
        float caret = smooth("search:caret", caretTarget);
        float caretX = smooth("search:caretx", xSearchText + Math.min(regular.getWidth(searchQuery, 7 * S), wSearchText) + 1.5F * S);

        RenderUtil.Render2D.rect(caretX, searchBarY + 7.5F * S, 0.6F * S, 7 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * caret), 0.3F * S);

        int found = searchResults();
        if (typed > 0.01F) {
            String foundText = found + (found == 1 ? " result" : " results");
            draw.draw(foundText, searchBarX + searchBarW - 8 * S - draw.getWidth(foundText, 6.5F * S), searchBarY + 7.5F * S, 6.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * typed));
        }

        animSearchEmpty.setDirection(searching() && found == 0 ? Direction.FORWARDS : Direction.BACKWARDS);
        float emptyAnim = animSearchEmpty.getOutput();

        if (emptyAnim > 0.01F) {
            float xEmpty = screenWidth / 2F;
            float yEmpty = panelY + panels.get(0).getBounds().w / 2 - 8 * S - 6 * S * emptyAnim;
            guiicon.drawCentered("A", xEmpty, yEmpty, 8 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * emptyAnim * 0.4F));
            draw.drawCentered("Ничего не найдено", xEmpty, yEmpty + 14 * S, 7 * S, ColorUtil.getColor(255, globalAnim * emptyAnim * 0.5F));
        }
        Render2D.endOverlay();
        if (context != null) context.pose().popMatrix();
    }

    private float calculateSettingsHeight(Module f, float width) {
        float totalH = 0;
        for (Setting<?> setting : f.getSettings()) {
            float vis = visAnim(f, setting);
            if (vis < 0.01F) continue;

            if (setting instanceof SliderSetting) totalH += 18 * S * vis;
            else if (setting instanceof ModeSetting s) totalH += (10 * S + modeChipsHeight(s, width - 12 * S)) * vis;
            else if (setting instanceof MultiBooleanSetting s) totalH += (10 * S + multiChipsHeight(s, width - 12 * S)) * vis;
            else if (setting instanceof BooleanSetting) totalH += 12 * S * vis;
            else if (setting instanceof BindSetting) totalH += 12 * S * vis;
            else if (setting instanceof StringSetting) totalH += 12 * S * vis;
            else if (setting instanceof ButtonSetting) totalH += 12 * S * vis;
            else if (setting instanceof ColorSetting s) {
                float open = s.pickerAnim.getOutput();
                totalH += (12 * S + open * 30 * S) * vis;
            }
        }
        return totalH;
    }

    private float renderModuleSettings(Module f, float xST, float yST, float wST, float globalAnim, float visibilityAnim, float listTop, float listBottom) {
        Font draw = Fonts.gt_regular;
        Font regular = Fonts.gt_regular;

        for (Setting<?> setting : f.getSettings()) {
            float vis = visAnim(f, setting);
            if (vis < 0.01F) continue;

            float sa = visibilityAnim * vis;

            if (setting instanceof BooleanSetting s) {
                float settingH = 12 * S * vis;
                float actualH = settingH * visibilityAnim;
                boolean onScreen = yST + actualH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, settingH);
                s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = s.animation.getOutput();
                s.animation2.setDirection(s.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
                float toggleAnim = s.animation2.getOutput();

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, settingH, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S - 12 * S - 5 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":bool:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    float tX = xST + wST - 5 * S - 12 * S;
                    float tY = yST + 2.5F * S;
                    RenderUtil.Render2D.rect(tX, tY, 12 * S, 7 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.3F * hover)), toggleAnim), 3.5F * S);
                    RenderUtil.Render2D.rect(tX + 1.25F * S + 4 * S * toggleAnim, tY + 1.5F * S, 4 * S, 4 * S, ColorUtil.getColor(255, globalAnim * sa * (0.3F + 0.5F * toggleAnim)), 2 * S);
                }
                yST += settingH;
            }

            else if (setting instanceof ModeSetting s) {
                float hMode = (10 * S + modeChipsHeight(s, wST - 12 * S)) * vis;
                float actualH = hMode * visibilityAnim;
                boolean onScreen = yST + actualH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, hMode);
                s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = s.animation.getOutput();
                String current = s.getValue();

                for (String val : s.values) {
                    Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + val);
                    chip.setDirection(val.equals(current) ? Direction.FORWARDS : Direction.BACKWARDS);
                }

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, hMode, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);
                    String fullText = s.getName() + ": " + current;

                    float maxTextWidth = wST - 10 * S;
                    if (fullText.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":mode:" + s.getName(), fullText, maxTextWidth, draw, 5.5F * S);
                        draw.draw(fullText, xST + 5 * S + offset, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(fullText, xST + 5 * S, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    float chipMaxW = wST - 12 * S;
                    float px = 0, py = 0;
                    for (String val : s.values) {
                        float tw = draw.getWidth(val, 5 * S) + 6 * S;
                        if (px + tw > chipMaxW && px > 0) { px = 0; py += 9 * S; }
                        float cx = xST + 6 * S + px;
                        float cyy = yST + 10 * S + py;

                        Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + val);
                        float sel = chip.getOutput();

                        RenderUtil.Render2D.rect(cx, cyy, tw, 8 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.3F * hover)), sel), 3 * S);
                        regular.drawCentered(val, cx + tw / 2, cyy + 1.5F * S, 5 * S, ColorUtil.getColor(255, globalAnim * sa * (0.35F + 0.5F * sel)));
                        px += tw + 3 * S;
                    }
                }
                yST += hMode;
            }

            else if (setting instanceof SliderSetting s) {
                float settingH = 18 * S * vis;
                boolean onScreen = yST + settingH >= listTop && yST <= listBottom;

                float percent = Mth.clamp((s.getValue() - s.min) / (s.max - s.min), 0, 1);
                s.getAnimation().update();
                s.getAnimation().run(percent, 0.06F, Easings.LINEAR);

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, settingH);
                s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = s.animation.getOutput();

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, settingH, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    String val = String.valueOf((Math.round(s.getValue() * 100.0) / 100.0));
                    float valWidth = draw.getWidth(val, 5 * S);

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S - valWidth - 5 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":slider:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    draw.draw(val, xST + wST - 5 * S - valWidth, yST + 2 * S, 5 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.6F + 0.3F * hover)));

                    float track = wST - 12 * S;
                    float trackY = yST + 11 * S;
                    RenderUtil.Render2D.rect(xST + 6 * S, trackY, track, 2.5F * S, ColorUtil.getColor(0, 0.15F * globalAnim * sa), 1.25F * S);
                    RenderUtil.Render2D.rect(xST + 6 * S, trackY, track * s.getAnimation().get(), 2.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.3F * hover)), 1.25F * S);
                    RenderUtil.Render2D.rect(xST + 6 * S + track * s.getAnimation().get() - 2.5F * S, trackY - 1 * S, 5 * S, 4.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.8F + 0.2F * hover)), 2.5F * S);

                    if (draggingSlider == s) {
                        float perc = MathUtil.clamp(((float) lastMouseX - (xST + 6 * S)) / track, 0, 1);
                        float newVal = MathUtil.clamp(MathUtil.round(s.min + (s.max - s.min) * perc, s.increment), s.min, s.max);
                        if (s.getValue() != newVal) { s.set(newVal); GuiSounds.sliderTick(perc); }
                    }
                }
                yST += settingH;
            }

            else if (setting instanceof BindSetting s) {
                float settingH = 12 * S * vis;
                boolean onScreen = yST + settingH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, settingH);
                s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = s.animation.getOutput();

                boolean binding = activeBind == s;
                Animation bindAct = chipAnim(f.getName() + ":" + s.getName() + ":act");
                bindAct.setDirection(binding ? Direction.FORWARDS : Direction.BACKWARDS);
                float act = bindAct.getOutput();

                String keyName = binding ? "..." : (s.get() == -1 ? "n/a" : Keyboard.keyName(s.get()));
                float bw = smooth(f.getName() + ":" + s.getName() + ":bw", draw.getWidth(keyName, 6 * S) + 18 * S);

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, settingH, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    float bindH = 11 * S;
                    float bindY = yST + 0.5F * S;

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S - bw - 5 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":bind:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    RenderUtil.Render2D.rect(xST + wST - 5 * S - bw, bindY, bw, bindH, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.15F * globalAnim * sa), act), 3 * S);
                    regular.drawCentered(keyName, xST + wST - 5 * S - bw / 2, bindY + bindH / 2 - 2.5F * S, 6 * S, ColorUtil.getColor(255, globalAnim * sa * (0.45F + 0.4F * Math.max(act, hover))));
                }
                yST += settingH;
            }

            else if (setting instanceof MultiBooleanSetting s) {
                float hMulti = (10 * S + multiChipsHeight(s, wST - 12 * S)) * vis;
                boolean onScreen = yST + hMulti >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, hMulti);
                Animation hoverAnim = chipAnim(f.getName() + ":multihover:" + s.getName());
                hoverAnim.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = hoverAnim.getOutput();

                for (BooleanSetting b : s.getValues()) {
                    Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + b.getName());
                    chip.setDirection(b.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
                }

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, hMulti, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":multi:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2 * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    float chipMaxW = wST - 12 * S;
                    float px = 0, py = 0;
                    for (BooleanSetting b : s.getValues()) {
                        String val = b.getName();
                        float tw = draw.getWidth(val, 5 * S) + 6 * S;
                        if (px + tw > chipMaxW && px > 0) { px = 0; py += 9 * S; }
                        float cx = xST + 6 * S + px;
                        float cyy = yST + 10 * S + py;

                        Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + val);
                        float sel = chip.getOutput();

                        RenderUtil.Render2D.rect(cx, cyy, tw, 8 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.3F * hover)), sel), 3 * S);
                        regular.drawCentered(val, cx + tw / 2, cyy + 1.5F * S, 5 * S, ColorUtil.getColor(255, globalAnim * sa * (0.35F + 0.5F * sel)));
                        px += tw + 3 * S;
                    }
                }
                yST += hMulti;
            }

            else if (setting instanceof StringSetting s) {
                float settingH = 12 * S * vis;
                boolean onScreen = yST + settingH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, settingH);
                Animation hoverAnim = chipAnim(f.getName() + ":stringhover:" + s.getName());
                hoverAnim.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = hoverAnim.getOutput();

                boolean editing = activeString == s;
                Animation editAct = chipAnim(f.getName() + ":" + s.getName() + ":edit");
                editAct.setDirection(editing ? Direction.FORWARDS : Direction.BACKWARDS);
                float act = editAct.getOutput();

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, settingH, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    String displayValue = editing ? stringBuffer : s.getValue();
                    float valWidth = draw.getWidth(displayValue, 5 * S) + 10 * S;
                    valWidth = Math.min(valWidth, wST / 2);

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S - valWidth - 5 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":string:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    float fieldX = xST + wST - 5 * S - valWidth;
                    RenderUtil.Render2D.rect(fieldX, yST + 1 * S, valWidth, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.15F * globalAnim * sa), act), 3 * S);
                    draw.draw(displayValue, fieldX + 5 * S, yST + 2.5F * S, 5 * S, ColorUtil.getColor(255, globalAnim * sa * (0.45F + 0.4F * Math.max(act, hover))));
                }
                yST += settingH;
            }

            else if (setting instanceof ButtonSetting s) {
                float settingH = 12 * S * vis;
                boolean onScreen = yST + settingH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, settingH);
                Animation hoverAnim = chipAnim(f.getName() + ":buttonhover:" + s.getName());
                hoverAnim.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = hoverAnim.getOutput();

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, settingH, ColorUtil.overCol(ColorUtil.getColor(0, 0.15F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.3F * globalAnim * sa * hover), hover), 4 * S);

                    String name = s.getName();
                    regular.drawCentered(name, xST + wST / 2, yST + 2.5F * S, 6 * S, ColorUtil.getColor(255, globalAnim * sa * (0.6F + 0.4F * hover)));
                }
                yST += settingH;
            }

            else if (setting instanceof ColorSetting s) {
                s.pickerAnim.setDirection(s.pickerOpen ? Direction.FORWARDS : Direction.BACKWARDS);
                float pickerOpenAnim = s.pickerAnim.getOutput();
                float settingH = (12 * S + pickerOpenAnim * 30 * S) * vis;
                boolean onScreen = yST + settingH >= listTop && yST <= listBottom;

                boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 12 * S);
                Animation hoverAnim = chipAnim(f.getName() + ":colorhover:" + s.getName());
                hoverAnim.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                float hover = hoverAnim.getOutput();

                if (onScreen) {
                    RenderUtil.Render2D.rect(xST, yST, wST, 12 * S, ColorUtil.getColor(40, 0.1F * globalAnim * sa), 4 * S);

                    String name = s.getName();
                    float maxTextWidth = wST - 10 * S - 20 * S;
                    if (name.length() > 13) {
                        float offset = getMarqueeOffset(f.getName() + ":color:" + name, name, maxTextWidth, draw, 5.5F * S);
                        draw.draw(name, xST + 5 * S + offset, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    } else {
                        draw.draw(name, xST + 5 * S, yST + 2.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.5F + 0.3F * hover)));
                    }

                    float previewSize = 8 * S;
                    float previewX = xST + wST - 5 * S - previewSize;
                    float previewY = yST + 2 * S;
                    RenderUtil.Render2D.rect(previewX, previewY, previewSize, previewSize, s.getValue(), 2 * S);
                    RenderUtil.Render2D.outline(previewX, previewY, previewSize, previewSize, 0.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.4F + 0.4F * hover)), 2 * S);

                    if (pickerOpenAnim > 0.01F) {
                        float pickerY = yST + 12 * S;
                        float pickerH = 30 * S * pickerOpenAnim;

                        float[] hsb = java.awt.Color.RGBtoHSB(
                            (s.getValue() >> 16) & 0xFF,
                            (s.getValue() >> 8) & 0xFF,
                            s.getValue() & 0xFF,
                            null
                        );

                        float barX = xST + 8 * S;
                        float barW = wST - 16 * S;
                        float barH = 3 * S;
                        float barY = pickerY + 3 * S * pickerOpenAnim;

                        for (int i = 0; i < barW; i++) {
                            float hue = i / barW;
                            int col = java.awt.Color.HSBtoRGB(hue, 1F, 1F);
                            RenderUtil.Render2D.rect(barX + i, barY, 1, barH, ColorUtil.replAlpha(col, globalAnim * sa), 0);
                        }
                        RenderUtil.Render2D.outline(barX, barY, barW, barH, 0.5F * S, ColorUtil.getColor(255, globalAnim * sa * 0.3F), 1.5F * S);

                        float hueX = barX + barW * hsb[0];
                        RenderUtil.Render2D.rect(hueX - 1 * S, barY - 1 * S, 2 * S, barH + 2 * S, ColorUtil.getColor(255, globalAnim * sa), 1 * S);

                        float satY = barY + barH + 4 * S * pickerOpenAnim;
                        int baseCol = java.awt.Color.HSBtoRGB(hsb[0], 1F, 1F);
                        for (int i = 0; i < barW; i++) {
                            float sat = i / barW;
                            int col = java.awt.Color.HSBtoRGB(hsb[0], sat, 1F);
                            RenderUtil.Render2D.rect(barX + i, satY, 1, barH, ColorUtil.replAlpha(col, globalAnim * sa), 0);
                        }
                        RenderUtil.Render2D.outline(barX, satY, barW, barH, 0.5F * S, ColorUtil.getColor(255, globalAnim * sa * 0.3F), 1.5F * S);

                        float satX = barX + barW * hsb[1];
                        RenderUtil.Render2D.rect(satX - 1 * S, satY - 1 * S, 2 * S, barH + 2 * S, ColorUtil.getColor(255, globalAnim * sa), 1 * S);

                        float briY = satY + barH + 4 * S * pickerOpenAnim;
                        for (int i = 0; i < barW; i++) {
                            float bri = i / barW;
                            int col = java.awt.Color.HSBtoRGB(hsb[0], hsb[1], bri);
                            RenderUtil.Render2D.rect(barX + i, briY, 1, barH, ColorUtil.replAlpha(col, globalAnim * sa), 0);
                        }
                        RenderUtil.Render2D.outline(barX, briY, barW, barH, 0.5F * S, ColorUtil.getColor(255, globalAnim * sa * 0.3F), 1.5F * S);

                        float briX = barX + barW * hsb[2];
                        RenderUtil.Render2D.rect(briX - 1 * S, briY - 1 * S, 2 * S, barH + 2 * S, ColorUtil.getColor(255, globalAnim * sa), 1 * S);
                    }
                }
                yST += settingH;
            }
        }

        return yST;
    }

    public void openHandsEditor() { beforeEditorOpen(); handsEditor.open(); GuiSounds.editor(); }
    public void openPreviewEditor(Module target) { beforeEditorOpen(); PreviewEditor.getInstance().open(target); GuiSounds.editor(); }
    public void openCrosshairEditor() { }
    private void beforeEditorOpen() { exit = false; glomalAnim.run(1, 0.2F, Easings.QUAD_OUT); }
    @Override public void removed() { OverlayEditors.closeAll(); super.removed(); }
    private void closeCheck() { if (exit && glomalAnim.isFinished()) { onClose(); GuiMusicPlayer.stop(); exit = false; } }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        float mouseX = (int) (click.x() / scaleFix);
        float mouseY = (int) (click.y() / scaleFix);

        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseClicked(mouseX, mouseY, click.button()); }

        if (bindingModule != null) { bindingModule = null; GuiSounds.bindReset(); return true; }

        if (activeBind != null) {
            if (activeBind.allowMouse && click.button() != 0 && click.button() != 1) { activeBind.set(click.button()); GuiSounds.bindSet(); }
            else { GuiSounds.bindReset(); }
            activeBind = null; return true;
        }

        if (activeString != null) { activeString.set(stringBuffer); activeString = null; GuiSounds.editCommit(); }

        int screenWidth  = (int) (mc.getWindow().getGuiScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        float ht = 20 * S;
        float wt = 105 * S;

        float totalPanelsWidth = 0;
        for (GUIPanel panel : panels) {
            totalPanelsWidth += panel.getBounds().z;
        }
        float spacing = 8 * S;
        totalPanelsWidth += (panels.size() - 1) * spacing;

        float startX = (screenWidth - totalPanelsWidth) / 2;
        float panelY = (screenHeight - panels.get(0).getBounds().w) / 2;
        float xt = startX;
        float yt = panelY - 5 * S - ht;

        float xtd = startX + 12.5F * S;
        float ytd = yt + 6F * S;
        int themeIndex = 0;

        for (Theme theme : themes) {
            if (MathUtil.isHovered(mouseX, mouseY, xtd, ytd, 8 * S, 8 * S) && click.button() == 0) {
                animation14.reset(); preSelectedTheme = selectedTheme; selectedTheme = theme;
                Client.get().guiManager().setGuiTheme(theme); GuiSounds.theme(themeIndex, themes.length);
            }
            xtd += 14 * S; themeIndex++;
        }

        float searchBarX = startX;
        float searchBarY = panelY + panels.get(0).getBounds().w + 10 * S;
        float searchBarW = totalPanelsWidth;
        float searchBarH = 22 * S;

        if (MathUtil.isHovered(mouseX, mouseY, searchBarX, searchBarY, searchBarW, searchBarH)) {
            if (click.button() == 1) { clearSearch(); searchActive = false; GuiSounds.searchClear(); }
            else if (click.button() == 0) { if (!searchActive) GuiSounds.editStart(); searchActive = true; searchTypeTime = System.currentTimeMillis(); }
            return true;
        }

        searchActive = false;

        for (GUIPanel panel : panels) {
            if (panel.mouseClicked(mouseX, mouseY, click.button())) {
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseDragged((float) (deltaX / scaleFix), (float) (deltaY / scaleFix)); }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseReleased(click.button()); }
        if (draggingSlider != null || draggingColor != null) GuiSounds.sliderRelease();
        draggingSlider = null; draggingColor = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        int key = input.key();
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { if (key == 256) editor.saveAndExit(); return true; }

        if (bindingModule != null) {
            boolean reset = key == 256 || key == 261;
            bindingModule.setKey(reset ? -1 : key); bindingModule = null;
            if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet(); return true;
        }

        if (activeBind != null) {
            boolean reset = key == 256 || key == 261;
            activeBind.set(reset ? -1 : key); activeBind = null;
            if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet(); return true;
        }

        if (searchActive) {
            if (key == 256) { if (!searchQuery.isEmpty()) clearSearch(); else searchActive = false; GuiSounds.searchClear(); }
            else if (key == 257 || key == 335) { searchActive = false; GuiSounds.editCommit(); }
            else if (key == 259 && !searchQuery.isEmpty()) { searchQuery = searchQuery.substring(0, searchQuery.length() - 1); searchChanged(); GuiSounds.erase(); }
            return true;
        }

        if (activeString != null) {
            if (key == 257 || key == 335) { activeString.set(stringBuffer); activeString = null; GuiSounds.editCommit(); }
            else if (key == 256) { activeString = null; GuiSounds.editCancel(); }
            else if (key == 259 && !stringBuffer.isEmpty()) { stringBuffer = stringBuffer.substring(0, stringBuffer.length() - 1); GuiSounds.erase(); }
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        if (searchActive) {
            if (input.isAllowedChatCharacter() && searchQuery.length() < SEARCH_LIMIT) { searchQuery += input.codepointAsString(); searchChanged(); GuiSounds.type(); }
            return true;
        }
        if (activeString != null) {
            if (input.isAllowedChatCharacter()) {
                String str = input.codepointAsString();
                if (!activeString.isOnlyNumber() || str.matches("[0-9.,-]+")) { stringBuffer += str; GuiSounds.type(); }
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean mouseScrolled(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
        float mouseX = (float) (mouseXRaw / scaleFix);
        float mouseY = (float) (mouseYRaw / scaleFix);
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseScrolled(mouseX, mouseY, verticalAmount); }

        for (GUIPanel panel : panels) {
            if (panel.mouseScrolled(mouseX, mouseY, verticalAmount)) {
                GuiSounds.scroll();
                return true;
            }
        }

        return super.mouseScrolled(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { editor.saveAndExit(); return false; }
        if (!exit) { glomalAnim.run(0, 0.3F, Easings.SINE_IN); exit = true; GuiSounds.close(); } return false;
    }
}