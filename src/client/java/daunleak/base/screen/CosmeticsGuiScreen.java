package daunleak.base.screen;

import daunleak.base.Client;
import daunleak.base.display.ClickGui;
import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.theme.Theme;
import daunleak.base.theme.ThemeColor;
import daunleak.base.theme.ThemeManager;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.GuiBackgroundRenderer;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import dev.pulse.cosmetics.CosmeticCatalog;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticSelection;
import org.joml.Vector4f;
import daunleak.base.utils.math.InputCodes;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class CosmeticsGuiScreen extends Screen implements IMinecraft {

    public static float S = 1.0F;

    private final Screen parent;
    private final GuiBackgroundRenderer backgroundRenderer = new GuiBackgroundRenderer();
    private final Animation globalAnim = new Animation();
    private final List<CosmeticPanel> panels = new ArrayList<>();
    private boolean exit = false;
    private float scaleFix = 1F;
    private double lastMouseX;
    private double lastMouseY;
    private long openTime = 0;

    // Search state (matching ClickGui Ctrl+F)
    private static String searchQuery = "";
    private final daunleak.base.utils.animation.satoshi.Animation searchFocusAnim = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final daunleak.base.utils.animation.satoshi.Animation searchTextAnim = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final daunleak.base.utils.animation.satoshi.Animation searchEmptyAnim = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    public static boolean searchActive = false;
    private long searchTypeTime = System.currentTimeMillis();
    private static final int SEARCH_LIMIT = 24;

    public static class CosmeticPreviewInfo {
        public final int id;
        public final int previewIndex;
        public final String cleanName;
        public final CosmeticCategory category;

        public CosmeticPreviewInfo(int id, int previewIndex, String cleanName, CosmeticCategory category) {
            this.id = id;
            this.previewIndex = previewIndex;
            this.cleanName = cleanName;
            this.category = category;
        }
    }

    private static final List<CosmeticPreviewInfo> STATIC_PREVIEWS = List.of(
            new CosmeticPreviewInfo(23, 0, "Cape 2", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(58, 1, "Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(59, 2, "Dark Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(60, 3, "akvi4 Cape 2", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(76, 4, "bro94 Cape 3", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(77, 5, "bro94 Cape 2", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(79, 6, "fluger Fluger2 Cape", CosmeticCategory.CAPE),

            new CosmeticPreviewInfo(83, 7, "Fluger Fluger3 Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(87, 8, "Fluger Fluger5 Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(100, 9, "bro94 Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(101, 10, "akvi4 Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(102, 11, "Diamond sword Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(122, 12, "Glitch Cape", CosmeticCategory.CAPE),
            new CosmeticPreviewInfo(130, 13, "Sweetgod Cape", CosmeticCategory.CAPE),

            new CosmeticPreviewInfo(25, 14, "Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(61, 15, "Dark Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(62, 16, "Ghoul Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(63, 17, "Reeker Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(64, 18, "white Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(65, 19, "Fluger Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(82, 20, "bro94 Trident Wings", CosmeticCategory.WINGS),

            new CosmeticPreviewInfo(86, 21, "Easter Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(91, 22, "Angel Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(99, 23, "Baby Dragon Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(123, 24, "Dragon Wings Blue", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(124, 25, "Spider Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(136, 26, "Volcano Wings", CosmeticCategory.WINGS),
            new CosmeticPreviewInfo(137, 27, "Katana Back", CosmeticCategory.BODYWEAR),

            new CosmeticPreviewInfo(95, 28, "Frog Backpack", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(40, 29, "Backpack 5", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(41, 30, "Backpack 6", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(42, 31, "Backpack 7", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(43, 32, "Backpack 8", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(39, 33, "Backpack 4", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(44, 34, "Backpack 9", CosmeticCategory.BODYWEAR),

            new CosmeticPreviewInfo(38, 35, "Backpack 3", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(37, 36, "Backpack 2", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(36, 37, "Backpack 1", CosmeticCategory.BODYWEAR),
            new CosmeticPreviewInfo(135, 38, "Pet 4", CosmeticCategory.PET),
            new CosmeticPreviewInfo(134, 39, "Pet 3", CosmeticCategory.PET),
            new CosmeticPreviewInfo(133, 40, "Pet 2", CosmeticCategory.PET),
            new CosmeticPreviewInfo(126, 41, "Pet 1", CosmeticCategory.PET),

            new CosmeticPreviewInfo(132, 42, "Cake Pet", CosmeticCategory.PET),
            new CosmeticPreviewInfo(93, 43, "Bee", CosmeticCategory.PET),
            new CosmeticPreviewInfo(90, 44, "akvi4 Pet 2", CosmeticCategory.PET),
            new CosmeticPreviewInfo(81, 45, "Fluger Pet", CosmeticCategory.PET),
            new CosmeticPreviewInfo(84, 46, "lamfl Diamond Pet", CosmeticCategory.PET),
            new CosmeticPreviewInfo(47, 47, "Radish Pet", CosmeticCategory.PET),
            new CosmeticPreviewInfo(46, 48, "Demon Pet", CosmeticCategory.PET),

            new CosmeticPreviewInfo(45, 49, "Angel Pet", CosmeticCategory.PET),
            new CosmeticPreviewInfo(125, 50, "Dark Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(98, 51, "Nimb", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(97, 52, "Leaf Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(96, 53, "Frog Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(85, 54, "bro94 Hat Mask", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(88, 55, "akvi4 Penguin Hat", CosmeticCategory.HAT),

            new CosmeticPreviewInfo(80, 56, "Fluger Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(92, 57, "Bear Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(48, 58, "Armadillo Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(49, 59, "Camel Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(50, 60, "Chicken Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(53, 61, "Frog Hat", CosmeticCategory.HAT),
            new CosmeticPreviewInfo(57, 62, "Sheep Hat", CosmeticCategory.HAT)
    );

    private static final Map<Integer, CosmeticPreviewInfo> PREVIEWS_BY_ID = new HashMap<>();

    static {
        for (CosmeticPreviewInfo info : STATIC_PREVIEWS) {
            PREVIEWS_BY_ID.put(info.id, info);
        }
    }

    public static String getCosmeticDisplayName(CosmeticEntry entry) {
        if (entry == null) return "";
        CosmeticPreviewInfo info = PREVIEWS_BY_ID.get(entry.id());
        if (info != null) {
            return info.cleanName;
        }
        return entry.name() != null ? entry.name() : ("Item #" + entry.id());
    }

    public CosmeticsGuiScreen() {
        this(null);
    }

    public CosmeticsGuiScreen(Screen parent) {
        super(Component.literal("Cosmetics Menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        openTime = System.currentTimeMillis();
        exit = false;
        searchActive = false;
        searchTypeTime = System.currentTimeMillis();
        GuiSounds.open();
        globalAnim.run(1, 0.25f, Easings.SINE_OUT);

        panels.clear();
        panels.add(new CosmeticPanel(CosmeticCategory.CAPE, "Плащи", "J", Fonts.icon));
        panels.add(new CosmeticPanel(CosmeticCategory.WINGS, "Крылья", "M", Fonts.icon));
        panels.add(new CosmeticPanel(CosmeticCategory.BODYWEAR, "Одежда", "G", Fonts.icon));
        panels.add(new CosmeticPanel(CosmeticCategory.PET, "Питомцы", "I", Fonts.icon));
        panels.add(new CosmeticPanel(CosmeticCategory.HAT, "Шапки", "H", Fonts.icon));
        panels.add(new CosmeticPanel(CosmeticCategory.GRAFFITI, "Граффити", "D", Fonts.icon));

        for (CosmeticPanel panel : panels) {
            panel.getOpenAnimation().run(1, 0.25f, Easings.SINE_OUT);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int rawMouseX, int rawMouseY, float delta) {
        closeCheck();
        globalAnim.update();

        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        scaleFix = targetScale / currentScale;

        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        float mouseX = (float) (rawMouseX / scaleFix);
        float mouseY = (float) (rawMouseY / scaleFix);
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        float globalAlpha = (float) globalAnim.get();
        if (globalAlpha <= 0.001f) return;

        ClickGui clickGui = Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(ClickGui.class) : null;
        S = clickGui != null ? clickGui.size.getValue() : 1.0f;

        // Render background effects (grayscale, blur, rays, halftone, scanlines, glow, particles)
        backgroundRenderer.render(mouseX, mouseY, screenWidth, screenHeight, globalAlpha, S, exit);

        Render2D.beginOverlay();
        try {
            renderGUI(context, mouseX, mouseY, delta, screenWidth, screenHeight, globalAlpha);
        } finally {
            Render2D.endOverlay();
        }
    }

    private void renderGUI(GuiGraphicsExtractor context, float mouseX, float mouseY, float delta, int screenWidth, int screenHeight, float globalAlpha) {
        int numPanels = panels.size();

        float panelWidth = 105.0f * S;
        float panelHeight = 295.0f * S;

        for (CosmeticPanel panel : panels) {
            panel.getBounds().z = panelWidth;
            panel.getBounds().w = panelHeight;
        }

        float spacing = 6.0f * S;
        float totalPanelsWidth = (panelWidth * numPanels) + (spacing * Math.max(0, numPanels - 1));

        float maxWidth = screenWidth - 16 * S;
        if (totalPanelsWidth > maxWidth) {
            float factor = maxWidth / totalPanelsWidth;
            panelWidth *= factor;
            totalPanelsWidth = maxWidth;

            for (CosmeticPanel panel : panels) {
                panel.getBounds().z = panelWidth;
            }
        }

        float startX = (screenWidth - totalPanelsWidth) / 2;
        float panelY = (screenHeight - panelHeight) / 2;

        float maxHeight = screenHeight - 40 * S;
        if (panelHeight > maxHeight) {
            panelHeight = maxHeight;
            for (CosmeticPanel panel : panels) {
                panel.getBounds().w = panelHeight;
            }
        }

        if (exit) {
            panelY += 40 * S - 40 * S * globalAlpha;
        } else {
            panelY += -40 * S + 40 * S * globalAlpha;
        }

        float currentX = startX;

        List<CosmeticEntry> allEntries = getAllCosmetics();

        for (CosmeticPanel panel : panels) {
            panel.getBounds().x = currentX;
            panel.getBounds().y = panelY;

            List<CosmeticEntry> filteredList = new ArrayList<>();
            for (CosmeticEntry entry : allEntries) {
                if (entry.category() != panel.getCategory()) {
                    continue;
                }
                if (searching() && !cosmeticVisible(entry)) {
                    continue;
                }
                filteredList.add(entry);
            }

            filteredList.sort(Comparator.comparing(CosmeticsGuiScreen::getCosmeticDisplayName, String.CASE_INSENSITIVE_ORDER));
            panel.setEntries(filteredList);
            panel.render(context, mouseX, mouseY, delta, globalAlpha, S);

            currentX += panelWidth + spacing;
        }

        // Bottom hint & Reset all button
        float hintY = panelY + panelHeight + 10 * S;
        int hintColor = ThemeColor.getHudText(globalAlpha * 0.65f);
        Fonts.gt_regular.drawCentered("ctrl + f поиск косметики", screenWidth / 2.0f, hintY, 5.5f * S, hintColor);

        // Center Search Overlay (Ctrl+F)
        renderCenterSearchOverlay(screenWidth, screenHeight, globalAlpha);

        int found = searchResults();
        searchEmptyAnim.setDirection(searching() && found == 0 ? Direction.FORWARDS : Direction.BACKWARDS);
        float emptyAnim = searchEmptyAnim.getOutput();

        if (emptyAnim > 0.01F) {
            float xEmpty = screenWidth / 2F;
            float yEmpty = panelY + panelHeight / 2 - 8 * S - 6 * S * emptyAnim;
            Fonts.gui.drawCentered("A", xEmpty, yEmpty, 8 * S, ThemeColor.getHudColor(globalAlpha * emptyAnim * 0.7F));
            Fonts.gt_regular.drawCentered("Ничего не найдено", xEmpty, yEmpty + 14 * S, 7 * S, ThemeColor.getHudText(globalAlpha * emptyAnim * 0.8F));
        }
    }

    private void renderCenterSearchOverlay(float screenWidth, float screenHeight, float globalAlpha) {
        if (!searchActive && searchQuery.isEmpty()) return;

        float cardW = 175.0f * S;
        float cardH = 48.0f * S;
        float cardX = (screenWidth - cardW) / 2.0f;
        float cardY = (screenHeight - cardH) / 2.0f;
        float radius = 10.0f * S;

        int bg = ThemeColor.getHudBg(0.5f * globalAlpha);
        RenderUtil.Render2D.glow(cardX, cardY, cardW, cardH, ThemeColor.getHudOutline(0.18f * globalAlpha), radius, 12, 1);
        RenderUtil.Blur.blur(cardX, cardY, cardW, cardH, 1.0f * globalAlpha, radius, bg);
        RenderUtil.Render2D.rect(cardX, cardY, cardW, cardH, bg, radius);
        RenderUtil.Render2D.outline(cardX, cardY, cardW, cardH, 0.5f * S, ThemeColor.getHudOutline(globalAlpha * 0.35f), radius);

        Fonts.gt_regular.drawCentered("Впишите название косметики", screenWidth / 2.0f, cardY + 9.0f * S, 6.0f * S, ThemeColor.getHudText(globalAlpha));

        RenderUtil.Render2D.rect(cardX + 12.0f * S, cardY + 22.0f * S, cardW - 24.0f * S, 0.5f * S, ThemeColor.getSeparatorColor(0.35f * globalAlpha), 0.25f * S);

        boolean showCaret = searchActive && (System.currentTimeMillis() / 400) % 2 == 0;
        if (searchQuery.isEmpty()) {
            String text = "Wings" + (showCaret ? "_" : "");
            Fonts.gt_regular.drawCentered(text, screenWidth / 2.0f, cardY + 29.0f * S, 5.5f * S, ThemeColor.getHudText(globalAlpha * 0.45f));
        } else {
            String text = searchQuery + (showCaret ? "_" : "");
            Fonts.gt_regular.drawCentered(text, screenWidth / 2.0f, cardY + 29.0f * S, 5.5f * S, ThemeColor.getHudColor(globalAlpha));
        }
    }

    private boolean searching() {
        return !searchQuery.trim().isEmpty();
    }

    private boolean cosmeticVisible(CosmeticEntry entry) {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        String name = getCosmeticDisplayName(entry).toLowerCase(Locale.ROOT);
        String cat = entry.category() != null ? entry.category().name().toLowerCase(Locale.ROOT) : "";
        return name.contains(q) || cat.contains(q) || String.valueOf(entry.id()).contains(q);
    }

    private int searchResults() {
        int count = 0;
        for (CosmeticEntry entry : getAllCosmetics()) {
            if (cosmeticVisible(entry)) count++;
        }
        return count;
    }

    private void searchChanged() {
        searchTypeTime = System.currentTimeMillis();
        for (CosmeticPanel panel : panels) {
            panel.getScrollAnimation().run(0, 0.2F, Easings.LINEAR);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean bl) {
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);

        for (CosmeticPanel panel : panels) {
            if (panel.mouseClicked(mouseX, mouseY, click.button(), S)) {
                return true;
            }
        }

        return super.mouseClicked(click, bl);
    }

    @Override
    public boolean mouseScrolled(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
        float mouseX = (float) (mouseXRaw / scaleFix);
        float mouseY = (float) (mouseYRaw / scaleFix);

        for (CosmeticPanel panel : panels) {
            if (panel.mouseScrolled(mouseX, mouseY, verticalAmount)) {
                GuiSounds.scroll();
                return true;
            }
        }

        return super.mouseScrolled(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        int key = input.key();

        if (searchActive) {
            if (key == InputCodes.KEY_ENTER || key == InputCodes.KEY_ESCAPE) {
                searchActive = false;
                GuiSounds.editCommit();
                return true;
            }
            if (key == InputCodes.KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                searchChanged();
                GuiSounds.erase();
                return true;
            }
            return true;
        }

        boolean isControl = (input.modifiers() & 2) != 0 || (input.modifiers() & 8) != 0;
        if (key == InputCodes.KEY_F && isControl) {
            searchActive = !searchActive;
            if (searchActive) {
                searchTypeTime = System.currentTimeMillis();
                GuiSounds.editStart();
            } else {
                GuiSounds.searchClear();
            }
            return true;
        }

        if (key == InputCodes.KEY_ESCAPE) {
            shouldCloseOnEsc();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        if (searchActive) {
            if (input.isAllowedChatCharacter() && searchQuery.length() < SEARCH_LIMIT) {
                searchQuery += input.codepointAsString();
                searchChanged();
                GuiSounds.type();
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (!exit) {
            globalAnim.run(0, 0.25F, Easings.SINE_IN);
            exit = true;
            GuiSounds.close();
        }
        return false;
    }

    private void closeCheck() {
        if (exit && globalAnim.isFinished()) {
            super.onClose();
            if (minecraft != null) {
                minecraft.gui.setScreen(parent);
            }
            exit = false;
        }
    }

    public static List<CosmeticEntry> getAllCosmetics() {
        if (!Cosmetics.isPulseLoaded()) {
            return Collections.emptyList();
        }
        try {
            List<CosmeticEntry> all = CosmeticCatalog.all();
            if (all == null) return Collections.emptyList();
            return new ArrayList<>(all);
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    public static boolean isCosmeticSelected(CosmeticEntry entry) {
        if (!Cosmetics.isPulseLoaded() || entry == null) return false;
        try {
            return CosmeticSelection.isSelected(entry);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void toggleCosmetic(CosmeticEntry entry) {
        if (!Cosmetics.isPulseLoaded() || entry == null) return;
        try {
            CosmeticSelection.toggle(entry);
            boolean isSelectedNow = CosmeticSelection.isSelected(entry);
            GuiSounds.toggle(isSelectedNow);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    // ==========================================
    // COSMETIC PANEL (Matching GUIPanel exactly)
    // ==========================================
    public static class CosmeticPanel {
        private final Vector4f bounds = new Vector4f(0.0f, 0.0f, 105.0f, 295.0f);
        private final Animation scrollAnimation = new Animation();
        private final Animation openAnimation = new Animation();
        private final CosmeticCategory category;
        private final String title;
        private final String icon;
        private final Font iconFont;

        private List<CosmeticEntry> entries = new ArrayList<>();
        private float scrollTarget = 0;
        private float scrollCurrent = 0;
        private float maxScroll = 0;

        private final Map<Integer, daunleak.base.utils.animation.satoshi.Animation> itemHoverAnims = new HashMap<>();
        private final Map<Integer, daunleak.base.utils.animation.satoshi.Animation> itemEnableAnims = new HashMap<>();
        private final Map<Integer, daunleak.base.utils.animation.satoshi.Animation> itemOutlineAnims = new HashMap<>();

        public CosmeticPanel(CosmeticCategory category, String title, String icon, Font iconFont) {
            this.category = category;
            this.title = title;
            this.icon = icon;
            this.iconFont = iconFont;
            openAnimation.run(1, 0.25f, Easings.SINE_OUT);
        }

        public Vector4f getBounds() { return bounds; }
        public CosmeticCategory getCategory() { return category; }
        public Animation getOpenAnimation() { return openAnimation; }
        public Animation getScrollAnimation() { return scrollAnimation; }
        public void setEntries(List<CosmeticEntry> entries) { this.entries = entries; }

        private daunleak.base.utils.animation.satoshi.Animation getAnim(Map<Integer, daunleak.base.utils.animation.satoshi.Animation> map, int id) {
            return map.computeIfAbsent(id, k -> new EaseInOutQuad(220, 1));
        }

        public void render(GuiGraphicsExtractor context, float mouseX, float mouseY, float delta, float globalAlpha, float scale) {
            openAnimation.update();
            float openProgress = (float) openAnimation.get();
            float alpha = globalAlpha * openProgress;

            int hudColor = ThemeColor.getHudColor(alpha);
            float panelRadius = 7.0f * scale;
            int panelBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * alpha);

            RenderUtil.Render2D.glow(bounds.x, bounds.y, bounds.z, bounds.w, ColorUtil.getColor(0, 0.18f * alpha), panelRadius, 12, 1);
            RenderUtil.Blur.blur(bounds.x, bounds.y, bounds.z, bounds.w, 1.0f * alpha, panelRadius, panelBg);
            RenderUtil.Render2D.rect(bounds.x, bounds.y, bounds.z, bounds.w, panelBg, panelRadius);

            int borderColor = ThemeColor.getHudOutline(alpha * 0.35f);
            RenderUtil.Render2D.outline(bounds.x, bounds.y, bounds.z, bounds.w, 0.5f * scale, borderColor, panelRadius);

            renderHeader(alpha, scale, hudColor);
            renderEntries(context, mouseX, mouseY, delta, alpha, scale, hudColor);
        }

        private void renderHeader(float alpha, float scale, int hudColor) {
            float headerBoxX = bounds.x + 5.0f * scale;
            float headerBoxY = bounds.y + 5.0f * scale;
            float headerBoxW = bounds.z - 10.0f * scale;
            float headerBoxH = 18.0f * scale;
            float headerCenterY = headerBoxY + (headerBoxH / 2.0f);

            float titleX = headerBoxX + 4.0f * scale;
            Fonts.gt_regular.draw(
                    title,
                    titleX,
                    headerCenterY - Fonts.gt_regular.getHeight(6.2f * scale) / 2.0f + 0.3f * scale,
                    6.2f * scale,
                    hudColor
            );

            float iconSize = 7.0f * scale;
            float iconWidth = iconFont.getWidth(icon, iconSize);
            float iconX = (headerBoxX + headerBoxW) - 4.0f * scale - iconWidth;

            iconFont.draw(
                    icon,
                    iconX,
                    headerCenterY - iconFont.getHeight(iconSize) / 2.0f + 0.8f * scale,
                    iconSize,
                    hudColor
            );
        }

        private void renderEntries(GuiGraphicsExtractor context, float mouseX, float mouseY, float delta, float alpha, float scale, int hudColor) {
            float listStartY = bounds.y + 26.0f * scale;
            float listHeight = bounds.w - 33.0f * scale;
            float listBottom = listStartY + listHeight;

            scrollCurrent += (scrollTarget - scrollCurrent) * 0.25f;

            float itemY = listStartY - scrollCurrent;
            float itemX = bounds.x + 5.0f * scale;
            float itemW = bounds.z - 10.0f * scale;
            float contentHeight = 0;

            Scissor.enable(bounds.x + 2.0f * scale, listStartY, bounds.z - 4.0f * scale, listHeight, 2);

            for (CosmeticEntry entry : entries) {
                float itemH = 17.5f * scale;

                boolean isSelected = isCosmeticSelected(entry);
                boolean isHovered = MathUtil.isHovered(mouseX, mouseY, itemX, itemY, itemW, itemH)
                        && itemY >= listStartY && itemY + itemH <= listBottom;

                daunleak.base.utils.animation.satoshi.Animation hoverAnim = getAnim(itemHoverAnims, entry.id());
                daunleak.base.utils.animation.satoshi.Animation enableAnim = getAnim(itemEnableAnims, entry.id());
                daunleak.base.utils.animation.satoshi.Animation outlineAnim = getAnim(itemOutlineAnims, entry.id());

                hoverAnim.setDirection(isHovered ? Direction.FORWARDS : Direction.BACKWARDS);
                enableAnim.setDirection(isSelected ? Direction.FORWARDS : Direction.BACKWARDS);
                outlineAnim.setDirection(isHovered ? Direction.FORWARDS : Direction.BACKWARDS);

                float hoverProgress = hoverAnim.getOutput();
                float enableProgress = enableAnim.getOutput();
                float outlineProgress = outlineAnim.getOutput();

                if (itemY + itemH >= listStartY && itemY <= listBottom) {
                    int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * alpha);
                    float cardRadius = 7.0f * scale;

                    RenderUtil.Render2D.glow(itemX, itemY, itemW, itemH, ColorUtil.getColor(0, 0.18f * alpha), cardRadius, 12, 1);
                    RenderUtil.Blur.blur(itemX, itemY, itemW, itemH, 1.0f * alpha, cardRadius, cardBg);
                    RenderUtil.Render2D.rect(itemX, itemY, itemW, itemH, cardBg, cardRadius);
                    RenderUtil.Render2D.outline(itemX, itemY, itemW, itemH, 0.5f * scale, ThemeColor.getHudOutline(alpha * 0.18f), cardRadius);

                    if (outlineProgress > 0.01f) {
                        RenderUtil.Render2D.glow(itemX - 1.0f * scale, itemY - 1.0f * scale, itemW + 2.0f * scale, itemH + 2.0f * scale,
                                ColorUtil.multAlpha(hudColor, alpha * outlineProgress * 0.25f), cardRadius, 14, 1);
                        RenderUtil.Render2D.outline(itemX, itemY, itemW, itemH, 0.8f * scale,
                                ColorUtil.multAlpha(hudColor, alpha * outlineProgress * 0.45f), cardRadius);
                    }

                    renderItemRow(entry, itemX, itemY, itemW, itemH, alpha, enableProgress, hoverProgress, scale, hudColor);
                }

                itemY += itemH + 2.5f * scale;
                contentHeight += itemH + 2.5f * scale;
            }

            maxScroll = Math.max(0, contentHeight - listHeight);
            if (scrollTarget > maxScroll) {
                scrollTarget = maxScroll;
            }

            Scissor.disable();
        }

        private void renderItemRow(CosmeticEntry entry, float x, float y, float w, float h,
                                   float alpha, float enableProgress, float hoverProgress, float scale, int hudColor) {
            float centerY = y + h / 2.0f;
            float curX = x + 6.0f * scale;

            String name = getCosmeticDisplayName(entry);

            int nameColor;
            if (enableProgress > 0.01f) {
                int defaultColor = ColorUtil.multAlpha(ThemeColor.getHudText(), alpha * 0.70f);
                int whiteColor = ColorUtil.getColor(255, 255, 255, (int) (alpha * 255));
                nameColor = ColorUtil.overCol(defaultColor, whiteColor, enableProgress);
            } else if (hoverProgress > 0.01f) {
                int defaultColor = ColorUtil.multAlpha(ThemeColor.getHudText(), alpha * 0.70f);
                int whiteColor = ColorUtil.getColor(255, 255, 255, (int) (alpha * 255));
                nameColor = ColorUtil.overCol(defaultColor, whiteColor, hoverProgress);
            } else {
                nameColor = ColorUtil.multAlpha(ThemeColor.getHudText(), alpha * 0.70f);
            }

            float toggleW = 12.0f * scale;
            float toggleH = 6.5f * scale;
            float maxNameW = w - (curX - x) - toggleW - 6.0f * scale;

            Fonts.gt_regular.drawFadingText(name, curX, centerY - Fonts.gt_regular.getHeight(5.6f * scale) / 2.0f + 0.3f * scale, maxNameW, nameColor, 5.6f * scale);

            // Toggle Slider (Ползунок)
            float toggleX = x + w - toggleW - 5.0f * scale;
            float toggleY = centerY - toggleH / 2.0f;
            float toggleRadius = toggleH / 2.0f;

            int offTrack = ColorUtil.getColor(25, 24, 34, (int) (alpha * 230));
            int onTrack = ColorUtil.multAlpha(hudColor, alpha);
            int trackColor = ColorUtil.overCol(offTrack, onTrack, enableProgress);

            if (enableProgress > 0.05f) {
                RenderUtil.Render2D.glow(toggleX, toggleY, toggleW, toggleH, ColorUtil.multAlpha(hudColor, alpha * enableProgress * 0.35f), toggleRadius, 8, 1);
            }

            RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH, trackColor, toggleRadius);
            RenderUtil.Render2D.outline(toggleX, toggleY, toggleW, toggleH, 0.4f * scale, ThemeColor.getHudOutline(alpha * 0.3f), toggleRadius);

            float knobSize = 4.5f * scale;
            float knobMargin = 1.0f * scale;
            float knobMinX = toggleX + knobMargin;
            float knobMaxX = toggleX + toggleW - knobMargin - knobSize;
            float knobX = knobMinX + (knobMaxX - knobMinX) * enableProgress;
            float knobY = toggleY + (toggleH - knobSize) / 2.0f;

            int offKnob = ColorUtil.getColor(140, 140, 155, (int) (alpha * 255));
            int onKnob = ColorUtil.getColor(255, 255, 255, (int) (alpha * 255));
            int knobColor = ColorUtil.overCol(offKnob, onKnob, enableProgress);

            RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, knobColor, knobSize / 2.0f);
        }

        public boolean mouseClicked(float mouseX, float mouseY, int button, float scale) {
            if (button != 0 && button != 1) return false;

            float listStartY = bounds.y + 26.0f * scale;
            float listHeight = bounds.w - 33.0f * scale;
            float listBottom = listStartY + listHeight;

            float itemY = listStartY - scrollCurrent;
            float itemX = bounds.x + 5.0f * scale;
            float itemW = bounds.z - 10.0f * scale;

            for (CosmeticEntry entry : entries) {
                float itemH = 17.5f * scale;

                if (MathUtil.isHovered(mouseX, mouseY, itemX, itemY, itemW, itemH)
                        && itemY >= listStartY && itemY + itemH <= listBottom) {
                    toggleCosmetic(entry);
                    return true;
                }

                itemY += itemH + 2.5f * scale;
            }

            return false;
        }

        public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
            if (MathUtil.isHovered(mouseX, mouseY, bounds.x, bounds.y, bounds.z, bounds.w)) {
                scrollTarget = MathUtil.clamp((float) (scrollTarget - amount * 22f), 0, maxScroll);
                return true;
            }
            return false;
        }
    }
}
