package daunleak.base.screen;

import daunleak.base.alt.Account;
import daunleak.base.alt.AltManager;
import daunleak.base.lang.Lang;
import daunleak.base.manager.MenuMusicManager;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.ScreenBlur;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import daunleak.base.utils.math.InputCodes;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class AltManagerScreen extends Screen implements IMinecraft {

    private static final Identifier BG_TEX = Identifier.fromNamespaceAndPath("client", "textures/mainmenu/background.png");

    private final Screen parent;
    private final Animation alpha = new Animation();
    private float scaleFix = 1F;
    private float mouseX, mouseY;

    private String searchText = "";
    private boolean searchFocused = false;
    private float scroll = 0, scrollTarget = 0;

    private boolean editing = false;
    private String editName = "";
    private Account editingAccount = null;

    private final Animation searchFocusAnim = new Animation();
    private final Animation addBtnHover = new Animation();
    private final Animation delBtnHover = new Animation();
    private final Animation delAllBtnHover = new Animation();
    private final Animation randomBtnHover = new Animation();

    private final Map<Account, RowAnimState> rowAnims = new IdentityHashMap<>();
    private final Set<Account> removing = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

    private static final class RowAnimState {
        final Animation hover = new Animation();
        final Animation active = new Animation();
        final Animation appear = new Animation();
        final Animation headFade = new Animation();
        float curOff;
        boolean hasOff;

        RowAnimState() {
            appear.set(0);
            headFade.set(0);
        }
    }

    private float panelX, panelY, panelW, panelH;
    private float searchX, searchY, searchW, searchH;
    private float listX, listY, listW, listH;
    private float delBtnX, delBtnY, delBtnW, delBtnH;
    private float delAllBtnX, delAllBtnY, delAllBtnW, delAllBtnH;
    private float randomBtnX, randomBtnY, randomBtnW, randomBtnH;
    private float addBtnX, addBtnY, addBtnW, addBtnH;

    private final List<float[]> rowRects = new ArrayList<>();
    private final List<Account> rowRefs = new ArrayList<>();

    private static final float ROW_H = 32F;
    private static final float ROW_GAP = 4F;

    public AltManagerScreen(Screen parent) {
        super(Component.literal("AltManager"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        alpha.set(0);
        alpha.run(1, 0.5F, Easings.BACK_OUT);

        ScreenBlur.invalidate();
        MenuMusicManager.get().start();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        this.mouseX = mouseX / scaleFix;
        this.mouseY = mouseY / scaleFix;
        alpha.update();
        searchFocusAnim.update();
        addBtnHover.update();
        delBtnHover.update();
        delAllBtnHover.update();
        randomBtnHover.update();

        MenuMusicManager.get().tick();

        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        scaleFix = targetScale / currentScale;

        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        if (context != null) context.pose().pushMatrix();
        Render2D.beginOverlay();

        float a = alpha.get();

        // 1. Fullscreen background texture matching Main Menu
        RenderUtil.Render2D.rect(0, 0, screenWidth, screenHeight, ColorUtil.getColor(6, 8, 12, 1F));
        RenderUtil.Images.textureCover(BG_TEX, 0, 0, screenWidth, screenHeight, ColorUtil.getColor(240, 245, 255, a));
        Draw.flush();

        // Atmospheric background darkening and cinematic vignette
        Draw.rect(0, 0, screenWidth, screenHeight, ColorUtil.getColor(5, 8, 14, (int) (45 * a)));

        // Seamless fullscreen vertical gradient from top to bottom (no horizontal cutoff lines)
        int topFade = ColorUtil.getColor(3, 5, 8, (int) (45 * a));
        int botFade = ColorUtil.getColor(3, 5, 8, (int) (95 * a));
        Draw.gradientRect(0, 0, screenWidth, screenHeight,
                new int[]{topFade, topFade, botFade, botFade}, 0F);

        ScreenBlur.capture(2);

        Font font = Fonts.gt_regular;

        float totalW = 380F;
        float totalH = Math.min(320F, screenHeight - 40F);
        float startX = screenWidth / 2F - totalW / 2F;
        float startY = screenHeight / 2F - totalH / 2F + 14F - 14F * a;

        float curY = startY;

        String titleText = "AltManager";
        float baseSize = 12F;
        Fonts.Exclusive.drawCentered(titleText, screenWidth / 2F, curY + 8F, baseSize, ColorUtil.replAlpha(ColorUtil.client(), a));

        curY += 26F;

        float leftW = totalW - 95F;
        float leftH = totalH - (curY - startY) - 34F;

        listX = startX;
        listY = curY;
        listW = leftW;
        listH = leftH;

        RenderUtil.Blur.blur(listX, listY, listW, listH, a, 6F, ColorUtil.getColor(18, a * 0.45F));
        RenderUtil.Render2D.outline(listX, listY, listW, listH, 0.5F,
                ColorUtil.getColor(255, 255, 255, a * 0.06F), 6F);

        renderAccountList(a, font);

        float rightX = startX + leftW + 6F;
        float rightW = 89F;
        float btnH = 22F;
        float btnGap = 4F;

        delBtnX = rightX;
        delBtnY = curY;
        delBtnW = rightW;
        delBtnH = btnH;

        boolean delHov = MathUtil.isHovered(this.mouseX, this.mouseY, delBtnX, delBtnY, delBtnW, delBtnH);
        delBtnHover.run(delHov ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        float dhp = delBtnHover.get();

        RenderUtil.Blur.blur(delBtnX, delBtnY, delBtnW, delBtnH, a, 5F,
                ColorUtil.getColor(30, 10, 10, a * (0.45F + 0.12F * dhp)));
        RenderUtil.Render2D.outline(delBtnX, delBtnY, delBtnW, delBtnH, 0.5F,
                ColorUtil.getColor(255, 100, 100, a * (0.20F + 0.25F * dhp)), 5F);

        int delTextColor = ColorUtil.getColor(255, 180, 180, a * (0.85F + 0.15F * dhp));
        Fonts.gt_regular.drawCentered(Lang.pick("удалить", "delete"), delBtnX + delBtnW / 2F, delBtnY + delBtnH / 2F - 3.6F, 6.6F, delTextColor);

        delAllBtnX = rightX;
        delAllBtnY = curY + btnH + btnGap;
        delAllBtnW = rightW;
        delAllBtnH = btnH;

        boolean delAllHov = MathUtil.isHovered(this.mouseX, this.mouseY, delAllBtnX, delAllBtnY, delAllBtnW, delAllBtnH);
        delAllBtnHover.run(delAllHov ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        float dahp = delAllBtnHover.get();

        RenderUtil.Blur.blur(delAllBtnX, delAllBtnY, delAllBtnW, delAllBtnH, a, 5F,
                ColorUtil.getColor(40, 10, 10, a * (0.45F + 0.15F * dahp)));
        RenderUtil.Render2D.outline(delAllBtnX, delAllBtnY, delAllBtnW, delAllBtnH, 0.5F,
                ColorUtil.getColor(255, 100, 100, a * (0.25F + 0.35F * dahp)), 5F);

        int delAllTextColor = ColorUtil.getColor(255, 200, 200, a * (0.85F + 0.15F * dahp));
        Fonts.gt_regular.drawCentered(Lang.pick("удалить все", "delete all"), delAllBtnX + delAllBtnW / 2F, delAllBtnY + delAllBtnH / 2F - 3.6F, 6.6F, delAllTextColor);

        randomBtnX = rightX;
        randomBtnY = curY + (btnH + btnGap) * 2;
        randomBtnW = rightW;
        randomBtnH = btnH;

        boolean randomHov = MathUtil.isHovered(this.mouseX, this.mouseY, randomBtnX, randomBtnY, randomBtnW, randomBtnH);
        randomBtnHover.run(randomHov ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        float rhp = randomBtnHover.get();

        RenderUtil.Blur.blur(randomBtnX, randomBtnY, randomBtnW, randomBtnH, a, 5F,
                ColorUtil.getColor(20, a * (0.42F + 0.12F * rhp)));
        RenderUtil.Render2D.outline(randomBtnX, randomBtnY, randomBtnW, randomBtnH, 0.5F,
                ColorUtil.getColor(255, 255, 255, a * (0.05F + 0.15F * rhp)), 5F);

        int randomTextColor = ColorUtil.getColor(240, 240, 250, a * (0.85F + 0.15F * rhp));
        Fonts.gt_regular.drawCentered(Lang.pick("рандом", "random"), randomBtnX + randomBtnW / 2F, randomBtnY + randomBtnH / 2F - 3.6F, 6.6F, randomTextColor);

        float inputY = startY + totalH - 24F;
        searchX = startX;
        searchY = inputY;
        searchW = totalW - 30F;
        searchH = 22F;

        searchFocusAnim.run(searchFocused ? 1 : 0, 0.2F, Easings.QUAD_OUT);
        float sfp = searchFocusAnim.get();

        RenderUtil.Blur.blur(searchX, searchY, searchW, searchH, a, 5F,
                ColorUtil.getColor(18, a * (0.45F + 0.10F * sfp)));
        RenderUtil.Render2D.outline(searchX, searchY, searchW, searchH, 0.5F,
                ColorUtil.getColor(255, 255, 255, a * (0.05F + 0.15F * sfp)), 5F);

        boolean blink = searchFocused && (System.currentTimeMillis() / 450L) % 2L == 0L;
        String placeholder = Lang.pick("вписать ник/найти ник", "enter/search name");
        String shownSearch = searchText.isEmpty() && !searchFocused
                ? placeholder
                : searchText + (blink ? "_" : "");

        font.draw(shownSearch, searchX + 10F, searchY + searchH / 2F - 3.6F, 6.8F,
                searchText.isEmpty() && !searchFocused
                        ? ColorUtil.getColor(135, 135, 150, a * 0.65F)
                        : ColorUtil.getColor(225, 225, 235, a));

        addBtnX = searchX + searchW + 4F;
        addBtnY = searchY;
        addBtnW = 22F;
        addBtnH = 22F;

        boolean addHov = MathUtil.isHovered(this.mouseX, this.mouseY, addBtnX, addBtnY, addBtnW, addBtnH);
        addBtnHover.run(addHov ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        float ahp = addBtnHover.get();

        RenderUtil.Blur.blur(addBtnX, addBtnY, addBtnW, addBtnH, a, 5F,
                ColorUtil.getColor(20, a * (0.42F + 0.12F * ahp)));
        RenderUtil.Render2D.outline(addBtnX, addBtnY, addBtnW, addBtnH, 0.5F,
                ColorUtil.replAlpha(ColorUtil.client(), a * (0.35F + 0.45F * ahp)), 5F);

        Fonts.icon.drawCentered("T", addBtnX + addBtnW / 2F, addBtnY + addBtnH / 2F - 3.8F, 8F,
                ColorUtil.replAlpha(ColorUtil.client(), a * (0.7F + 0.3F * ahp)));

        Render2D.endOverlay();
        if (context != null) context.pose().popMatrix();
    }

    private void renderAccountList(float a, Font font) {
        rowRects.clear();
        rowRefs.clear();

        List<Account> all = AltManager.get().getAccounts();
        List<Account> sorted = AltManager.get().getSorted();

        List<Account> accs = new ArrayList<>();
        String query = searchText.trim().toLowerCase();
        for (Account acc : sorted) {
            if (query.isEmpty() || acc.name.toLowerCase().contains(query)) {
                accs.add(acc);
            }
        }

        float contentH = accs.size() * (ROW_H + ROW_GAP);
        float maxScroll = Math.max(0, contentH - listH);
        scrollTarget = MathUtil.clamp(scrollTarget, 0, maxScroll);
        scroll += (scrollTarget - scroll) * 0.4F;

        rowAnims.keySet().retainAll(all);

        Scissor.enable(listX, listY, listW, listH, 2);
        float off = 0;
        String current = AltManager.get().currentName();
        List<Account> finished = null;

        for (Account acc : accs) {
            RowAnimState an = rowAnims.computeIfAbsent(acc, k -> new RowAnimState());
            boolean leaving = removing.contains(acc);

            an.appear.run(leaving ? 0 : 1, leaving ? 0.22 : 0.35, Easings.QUAD_OUT, true);
            float ap = MathUtil.clamp(an.appear.get(), 0F, 1F);
            float slotH = (ROW_H + ROW_GAP) * ap;

            if (!an.hasOff) {
                an.curOff = off;
                an.hasOff = true;
            } else {
                an.curOff += (off - an.curOff) * 0.35F;
            }

            float ry = listY - scroll + an.curOff + 4F;

            if (RenderUtil.Images.isUrlLoaded(acc.headUrl())) {
                an.headFade.run(1, 0.3, Easings.QUAD_OUT, true);
            }

            boolean visible = ry + slotH >= listY && ry <= listY + listH;
            boolean inside = mouseY >= listY && mouseY <= listY + listH;
            boolean hovered = !leaving && visible && inside && MathUtil.isHovered(mouseX, mouseY, listX + 4F, ry, listW - 8F, ROW_H);
            boolean active = acc.name.equalsIgnoreCase(current);

            an.hover.run(hovered ? 1 : 0, 0.18, Easings.QUAD_OUT, true);
            an.active.run(active ? 1 : 0, 0.25, Easings.QUAD_OUT, true);
            an.hover.update();
            an.active.update();
            an.appear.update();
            an.headFade.update();

            float hp = MathUtil.clamp(an.hover.get(), 0F, 1F);
            float acp = MathUtil.clamp(an.active.get(), 0F, 1F);
            float hf = MathUtil.clamp(an.headFade.get(), 0F, 1F);

            if (visible) {
                float ra = a * ap;
                float rx = listX + 4F;
                float rw = listW - 8F;

                int rowBg = ColorUtil.getColor(255, ra * (0.02F + 0.04F * hp));
                RenderUtil.Render2D.rect(rx, ry, rw, ROW_H, rowBg, 5F);

                if (active) {
                    RenderUtil.Render2D.outline(rx, ry, rw, ROW_H, 1.5F,
                            ColorUtil.replAlpha(ColorUtil.client(), ra * (0.85F + 0.15F * hp)), 5F);
                } else {
                    RenderUtil.Render2D.outline(rx, ry, rw, ROW_H, 0.5F,
                            ColorUtil.getColor(255, 255, 255, ra * (0.035F + 0.08F * hp)), 5F);
                }

                float asz = 24F;
                float axx = rx + 4F;
                float ay = ry + (ROW_H - asz) / 2F;

                RenderUtil.Render2D.rect(axx, ay, asz, asz, ColorUtil.getColor(255, ra * 0.08F), 4F);
                RenderUtil.Images.url(acc.headUrl(), axx, ay, asz, asz, 1F, 4F, ColorUtil.getColor(255, ra * (0.3F + 0.7F * hf)));

                float tx = axx + asz + 6F;
                int nameColor = active
                        ? ColorUtil.getColor(255, 255, 255, ra)
                        : ColorUtil.getColor(235, 235, 245, ra * (0.8F + 0.2F * hp));
                font.draw(acc.name, tx, ry + ROW_H / 2F - 4F, 7.5F, nameColor);

                if (!leaving) {
                    rowRects.add(new float[]{rx, ry, rw, ROW_H});
                    rowRefs.add(acc);
                }
            }

            if (leaving && ap <= 0.01F) {
                if (finished == null) finished = new ArrayList<>();
                finished.add(acc);
            }

            off += slotH;
        }

        if (finished != null) {
            for (Account acc : finished) {
                AltManager.get().remove(acc);
                rowAnims.remove(acc);
                removing.remove(acc);
            }
        }

        if (accs.isEmpty()) {
            font.drawCentered(Lang.pick("Аккаунты не найдены", "No accounts found"),
                    listX + listW / 2F, listY + listH / 2F - 4F, 7.5F, ColorUtil.getColor(200, 200, 210, a * 0.35F));
        }

        Scissor.disable();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        float mx = (float) (click.x() / scaleFix);
        float my = (float) (click.y() / scaleFix);

        if (click.button() == 1) {
            for (int i = 0; i < rowRects.size(); i++) {
                float[] r = rowRects.get(i);
                if (MathUtil.isHovered(mx, my, r[0], r[1], r[2], r[3])) {
                    removing.add(rowRefs.get(i));
                    return true;
                }
            }
        }

        if (click.button() != 0) return super.mouseClicked(click, doubled);

        if (MathUtil.isHovered(mx, my, searchX, searchY, searchW, searchH)) {
            searchFocused = true;
            return true;
        } else {
            searchFocused = false;
        }

        if (MathUtil.isHovered(mx, my, addBtnX, addBtnY, addBtnW, addBtnH)) {
            if (!searchText.trim().isEmpty()) {
                Account acc = AltManager.get().add(searchText.trim());
                if (acc != null) {
                    AltManager.get().login(acc);
                    searchText = "";
                    scrollTarget = Float.MAX_VALUE;
                }
            } else {
                searchFocused = true;
            }
            return true;
        }

        if (MathUtil.isHovered(mx, my, delBtnX, delBtnY, delBtnW, delBtnH)) {
            String current = AltManager.get().currentName();
            for (Account acc : AltManager.get().getAccounts()) {
                if (acc.name.equalsIgnoreCase(current)) {
                    removing.add(acc);
                    break;
                }
            }
            return true;
        }

        if (MathUtil.isHovered(mx, my, delAllBtnX, delAllBtnY, delAllBtnW, delAllBtnH)) {
            for (Account acc : new ArrayList<>(AltManager.get().getAccounts())) {
                removing.add(acc);
            }
            return true;
        }

        if (MathUtil.isHovered(mx, my, randomBtnX, randomBtnY, randomBtnW, randomBtnH)) {
            String name = AltManager.get().randomName();
            Account acc = AltManager.get().add(name);
            if (acc != null) {
                AltManager.get().login(acc);
                scrollTarget = Float.MAX_VALUE;
            }
            return true;
        }

        for (int i = 0; i < rowRects.size(); i++) {
            float[] r = rowRects.get(i);
            if (MathUtil.isHovered(mx, my, r[0], r[1], r[2], r[3])) {
                AltManager.get().login(rowRefs.get(i));
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyEvent keyInput) {
        int key = keyInput.key();
        if (searchFocused) {
            if (key == InputCodes.KEY_ENTER || key == InputCodes.KEY_KP_ENTER) {
                if (!searchText.trim().isEmpty()) {
                    Account acc = AltManager.get().add(searchText.trim());
                    if (acc != null) {
                        AltManager.get().login(acc);
                        searchText = "";
                        scrollTarget = Float.MAX_VALUE;
                    }
                }
                searchFocused = false;
                return true;
            } else if (key == InputCodes.KEY_ESCAPE) {
                searchFocused = false;
                return true;
            } else if (key == InputCodes.KEY_BACKSPACE && !searchText.isEmpty()) {
                searchText = searchText.substring(0, searchText.length() - 1);
                return true;
            }
        }

        if (key == InputCodes.KEY_ESCAPE) {
            mc.gui.setScreen(parent);
            return true;
        }

        return super.keyPressed(keyInput);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        if (searchFocused && input.isAllowedChatCharacter() && searchText.length() < 16) {
            String s = input.codepointAsString();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (Character.isLetterOrDigit(c) || c == '_') {
                    searchText += c;
                }
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scrollTarget -= (float) vertical * 22F;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void removed() {

        MenuMusicManager.get().stop();
        super.removed();
    }
}
