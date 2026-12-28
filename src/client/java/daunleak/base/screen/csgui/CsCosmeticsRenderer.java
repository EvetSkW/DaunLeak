package daunleak.base.screen.csgui;

import daunleak.base.module.impl.render.Cosmetics;
import daunleak.base.screen.CosmeticsGuiScreen;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticSelection;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class CsCosmeticsRenderer {

    private CosmeticCategory selectedCat = null;
    private final Map<Integer, Animation> itemHoverAnims = new HashMap<>();
    private final Map<Integer, Animation> itemEnableAnims = new HashMap<>();
    private final Map<String, Animation> catHoverAnims = new HashMap<>();

    private Animation getHoverAnim(int id) {
        return itemHoverAnims.computeIfAbsent(id, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    private Animation getEnableAnim(int id) {
        return itemEnableAnims.computeIfAbsent(id, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    private Animation getCatAnim(String name) {
        return catHoverAnims.computeIfAbsent(name, k -> new EaseInOutQuad(200, 1, Direction.BACKWARDS));
    }

    public void render(GuiGraphicsExtractor context, float startX, float startY, float width, float height,
                       float scrollOffset, String searchQuery,
                       double mouseX, double mouseY, float delta, float globalAlpha, float scale) {

        int hudColor = ThemeColor.getHudColor(globalAlpha);

        // Top Category Pills Bar
        float catBarH = 14.0f * scale;
        renderCategoryFilterBar(startX, startY, width, catBarH, (float) mouseX, (float) mouseY, globalAlpha, scale, hudColor);

        float listY = startY + catBarH + 4.0f * scale;
        float listH = height - catBarH - 4.0f * scale;

        List<CosmeticEntry> all = CosmeticsGuiScreen.getAllCosmetics();
        List<CosmeticEntry> filtered = new ArrayList<>();

        for (CosmeticEntry entry : all) {
            if (selectedCat != null && entry.category() != selectedCat) continue;
            if (searchQuery != null && !searchQuery.trim().isEmpty()) {
                String q = searchQuery.trim().toLowerCase(Locale.ROOT);
                if (!entry.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            }
            filtered.add(entry);
        }

        int columns = 3;
        float spacing = 5.5f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float itemH = 22.0f * scale;

        Scissor.enable(startX - 2.0f * scale, listY, width + 4.0f * scale, listH, 2);

        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = listY - scrollOffset;
        }

        for (CosmeticEntry entry : filtered) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) targetCol = i;
            }

            float itemX = startX + targetCol * (colWidth + spacing);
            float itemCurrentY = colY[targetCol];

            if (itemCurrentY + itemH >= listY - 10.0f * scale && itemCurrentY <= listY + listH + 10.0f * scale) {
                renderCosmeticCard(context, entry, itemX, itemCurrentY, colWidth, itemH, (float) mouseX, (float) mouseY, globalAlpha, scale, hudColor);
            }

            colY[targetCol] += itemH + spacing;
        }

        Scissor.disable();
    }

    private void renderCategoryFilterBar(float x, float y, float w, float h,
                                         float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float cx = x;
        float btnH = h;
        float radius = 3.5f * scale;

        // "All" button
        boolean isAllSelected = (selectedCat == null);
        float allW = Fonts.gt_regular.getWidth("Все", 4.6f * scale) + 12.0f * scale;
        renderFilterButton("Все", isAllSelected, cx, y, allW, btnH, radius, mouseX, mouseY, globalAlpha, scale, hudColor);
        cx += allW + 4.0f * scale;

        // Category buttons
        for (CosmeticCategory cat : CosmeticCategory.values()) {
            boolean isSelected = (selectedCat == cat);
            String title = getCategoryName(cat);
            float bw = Fonts.gt_regular.getWidth(title, 4.6f * scale) + 12.0f * scale;
            if (cx + bw > x + w) break;

            renderFilterButton(title, isSelected, cx, y, bw, btnH, radius, mouseX, mouseY, globalAlpha, scale, hudColor);
            cx += bw + 4.0f * scale;
        }
    }

    private void renderFilterButton(String title, boolean selected, float bx, float by, float bw, float bh, float radius,
                                    float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        boolean isHover = MathUtil.isHovered(mouseX, mouseY, bx, by, bw, bh);
        Animation anim = getCatAnim(title);
        anim.setDirection((isHover || selected) ? Direction.FORWARDS : Direction.BACKWARDS);
        float p = anim.getOutput();

        int bg = selected
                ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.35f)
                : ColorUtil.getColor(24 + (int) (6 * p), 23 + (int) (6 * p), 32 + (int) (8 * p), (int) (globalAlpha * 240));

        RenderUtil.Render2D.rect(bx, by, bw, bh, bg, radius);
        RenderUtil.Render2D.outline(bx, by, bw, bh, 0.4f * scale,
                selected ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.8f) : ColorUtil.getColor(46, 44, 58, (int) (globalAlpha * 200)), radius);

        int textCol = selected
                ? ColorUtil.multAlpha(hudColor, globalAlpha)
                : ColorUtil.getColor(190, 188, 205, (int) (globalAlpha * 255));
        Fonts.gt_regular.drawCentered(title, bx + bw / 2.0f, by + (bh - Fonts.gt_regular.getHeight(4.6f * scale)) / 2.0f + 0.2f * scale, 4.6f * scale, textCol);
    }

    private void renderCosmeticCard(GuiGraphicsExtractor context, CosmeticEntry entry, float x, float y, float w, float h,
                                    float mouseX, float mouseY, float globalAlpha, float scale, int hudColor) {
        float radius = 5.5f * scale;
        boolean isHover = MathUtil.isHovered(mouseX, mouseY, x, y, w, h);
        boolean isSelected = CosmeticSelection.isSelected(entry);

        Animation hoverAnim = getHoverAnim(entry.id());
        hoverAnim.setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
        float hp = hoverAnim.getOutput();

        Animation enableAnim = getEnableAnim(entry.id());
        enableAnim.setDirection(isSelected ? Direction.FORWARDS : Direction.BACKWARDS);
        float ep = enableAnim.getOutput();

        int cardBg = ColorUtil.getColor(20, 19, 26, (int) (globalAlpha * 240));
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, radius);

        // No theme color outline on selected items (clean neutral outline)
        int outlineCol = ColorUtil.getColor(40 + (int) (18 * hp), 38 + (int) (16 * hp), 52 + (int) (20 * hp), (int) (globalAlpha * 255));
        RenderUtil.Render2D.outline(x, y, w, h, 0.5f * scale, outlineCol, radius);

        // Clean Name and Category on left (no gray square box)
        String cleanName = entry.name().replaceAll("^[А-Яа-яA-Za-z0-9]+\\s*-\\s*", "").trim();
        float textX = x + 7.0f * scale;
        float maxTextW = w - (textX - x) - 20.0f * scale;

        int nameCol = ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255));
        Fonts.sf_bold.drawFadingText(cleanName, textX, y + 4.5f * scale, maxTextW, nameCol, 4.8f * scale);

        String catName = getCategoryName(entry.category());
        Fonts.gt_regular.draw(catName, textX, y + 12.5f * scale, 3.8f * scale, ColorUtil.getColor(170, 168, 188, (int) (globalAlpha * 255)));

        // Toggle Switch on Right
        float toggleW = 11.0f * scale;
        float toggleH = 6.2f * scale;
        float toggleX = x + w - toggleW - 5.5f * scale;
        float toggleY = y + (h - toggleH) / 2.0f;
        float toggleRadius = toggleH / 2.0f;

        int offTrack = ColorUtil.getColor(35, 33, 44, (int) (globalAlpha * 255));
        int onTrack = ColorUtil.multAlpha(hudColor, globalAlpha);
        int trackCol = ColorUtil.overCol(offTrack, onTrack, ep);

        if (ep > 0.05f) {
            RenderUtil.Render2D.glow(toggleX, toggleY, toggleW, toggleH, ColorUtil.multAlpha(hudColor, globalAlpha * ep * 0.35f), toggleRadius, 6, 1);
        }
        RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH, trackCol, toggleRadius);

        float knobSize = 4.4f * scale;
        float knobMargin = 0.9f * scale;
        float minX = toggleX + knobMargin;
        float maxX = toggleX + toggleW - knobMargin - knobSize;
        float knobX = minX + (maxX - minX) * ep;
        float knobY = toggleY + (toggleH - knobSize) / 2.0f;

        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), knobSize / 2.0f);
    }

    public float getTotalContentHeight(String searchQuery, float width, float scale) {
        List<CosmeticEntry> all = CosmeticsGuiScreen.getAllCosmetics();
        int count = 0;
        for (CosmeticEntry entry : all) {
            if (selectedCat != null && entry.category() != selectedCat) continue;
            if (searchQuery != null && !searchQuery.trim().isEmpty()) {
                String q = searchQuery.trim().toLowerCase(Locale.ROOT);
                if (!entry.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            }
            count++;
        }

        int columns = 3;
        int rows = (int) Math.ceil((double) count / columns);
        float itemH = 22.0f * scale;
        float spacing = 5.5f * scale;

        return rows * (itemH + spacing) + 20.0f * scale;
    }

    public boolean mouseClicked(float mouseX, float mouseY, int button, float startX, float startY, float width, float height,
                                float scrollOffset, String searchQuery, float scale) {

        float catBarH = 14.0f * scale;
        // Check filter bar click
        if (MathUtil.isHovered(mouseX, mouseY, startX, startY, width, catBarH)) {
            float cx = startX;
            float btnH = catBarH;

            float allW = Fonts.gt_regular.getWidth("Все", 4.6f * scale) + 12.0f * scale;
            if (MathUtil.isHovered(mouseX, mouseY, cx, startY, allW, btnH)) {
                selectedCat = null;
                return true;
            }
            cx += allW + 4.0f * scale;

            for (CosmeticCategory cat : CosmeticCategory.values()) {
                String title = getCategoryName(cat);
                float bw = Fonts.gt_regular.getWidth(title, 4.6f * scale) + 12.0f * scale;
                if (MathUtil.isHovered(mouseX, mouseY, cx, startY, bw, btnH)) {
                    selectedCat = cat;
                    return true;
                }
                cx += bw + 4.0f * scale;
            }
            return true;
        }

        float listY = startY + catBarH + 4.0f * scale;
        float listH = height - catBarH - 4.0f * scale;

        if (!MathUtil.isHovered(mouseX, mouseY, startX, listY, width, listH)) return false;

        List<CosmeticEntry> all = CosmeticsGuiScreen.getAllCosmetics();
        List<CosmeticEntry> filtered = new ArrayList<>();
        for (CosmeticEntry entry : all) {
            if (selectedCat != null && entry.category() != selectedCat) continue;
            if (searchQuery != null && !searchQuery.trim().isEmpty()) {
                String q = searchQuery.trim().toLowerCase(Locale.ROOT);
                if (!entry.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            }
            filtered.add(entry);
        }

        int columns = 3;
        float spacing = 5.5f * scale;
        float colWidth = (width - spacing * (columns - 1)) / columns;
        float itemH = 22.0f * scale;

        float[] colY = new float[columns];
        for (int i = 0; i < columns; i++) {
            colY[i] = listY - scrollOffset;
        }

        for (CosmeticEntry entry : filtered) {
            int targetCol = 0;
            for (int i = 1; i < columns; i++) {
                if (colY[i] < colY[targetCol]) targetCol = i;
            }

            float itemX = startX + targetCol * (colWidth + spacing);
            float itemCurrentY = colY[targetCol];

            if (MathUtil.isHovered(mouseX, mouseY, itemX, itemCurrentY, colWidth, itemH)) {
                CosmeticsGuiScreen.toggleCosmetic(entry);
                return true;
            }

            colY[targetCol] += itemH + spacing;
        }

        return false;
    }

    private static String getCategoryName(CosmeticCategory cat) {
        if (cat == null) return "Все";
        return switch (cat) {
            case CAPE -> "Плащи";
            case WINGS -> "Крылья";
            case PET -> "Питомцы";
            case GRAFFITI -> "Граффити";
            default -> cat.name();
        };
    }
}
