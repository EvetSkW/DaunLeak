package daunleak.base.display.interfaceimpl;

import daunleak.base.Client;
import daunleak.base.display.InterFace;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.Keyboard;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.screen.ChatScreen;

import java.util.*;
import java.util.stream.Collectors;

public class KeyBinds implements element {

    private final daunleak.base.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final Map<String, KeyBindData> displayedKeyBinds = new LinkedHashMap<>();

    private static class KeyBindData {
        String name;
        String key;
        Category category;
        final Animation animation = new Animation();
        boolean active;

        KeyBindData(String name, String key, Category category) {
            this.name = name;
            this.key = key;
            this.category = category;
            this.active = true;
            this.animation.set(0.0F);
        }
    }

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {
        if (mc.player == null) return;

        displayedKeyBinds.values().forEach(data -> data.active = false);

        boolean isChat = mc.currentScreen instanceof ChatScreen;

        List<Module> activeModules = Client.get().moduleManager().values().stream()
                .filter(m -> m.getKey() > 0
                        && !m.getName().equalsIgnoreCase("ClickGui")
                        && m.isEnabled())
                .sorted(Comparator.comparing(Module::getName))
                .collect(Collectors.toList());

        boolean isPreviewMode = isChat && activeModules.isEmpty();

        if (isPreviewMode) {
            KeyBindData preview = displayedKeyBinds.computeIfAbsent("AttackAura", k -> {
                KeyBindData d = new KeyBindData("AttackAura", "R", Category.PLAYER);
                d.animation.set(1.0F);
                return d;
            });
            preview.key = "R";
            preview.category = Category.PLAYER;
            preview.active = true;
        } else {
            if (activeModules.stream().noneMatch(m -> m.getName().equals("AttackAura"))) {
                displayedKeyBinds.remove("AttackAura");
            }

            for (Module m : activeModules) {
                String keyName = Keyboard.keyName(m.getKey());
                KeyBindData data = displayedKeyBinds.computeIfAbsent(m.getName(), k -> new KeyBindData(m.getName(), keyName, m.getCategory()));
                data.key = keyName;
                data.category = m.getCategory();
                data.active = true;
            }
        }

        boolean isEmpty = displayedKeyBinds.values().stream().noneMatch(data -> data.active || data.animation.get() > 0.01f);
        boolean closeCondition = isEmpty && !isChat;

        animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        dragSetting.active = !closeCondition;

        float alpha = animation1.getOutput();
        if (closeCondition && alpha <= 0.005F) return;

        float hudAlpha = InterFace.getInstance().alphaHUD.getValue();
        float cardAlpha = isChat ? 1.0F : alpha;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        float RADIUS = 4.5F * S;
        float PAD_X = 5.0F * S;
        float PAD_TOP = 4.2F * S;
        float PAD_BOTTOM = 4.0F * S;

        float TITLE_FONT_SIZE = 5.5F * S;
        float ICON_FONT_SIZE = 6.5F * S;
        float FONT_SIZE = 5.2F * S;
        float CAT_ICON_SIZE = 5.5F * S;
        float ROW_H = 10.0F * S;
        float ROW_GAP = 1.5F * S;

        Font titleFont = Fonts.sf_bold;
        Font itemFont = Fonts.sf_bold;
        Font keyFont = Fonts.sf_medium;
        Font headerIconFont = Fonts.hud;

        List<KeyBindData> sortedBinds = displayedKeyBinds.values().stream()
                .sorted(Comparator.comparing((KeyBindData data) -> data.name.toLowerCase()))
                .collect(Collectors.toList());

        // Расчёт ширины шапки
        float titleW = titleFont.getWidth("Keybinds", TITLE_FONT_SIZE);
        float headerIconW = headerIconFont.getWidth("z", ICON_FONT_SIZE);
        float minHeaderW = PAD_X + titleW + 20.0F * S + headerIconW + PAD_X;

        // Расчёт ширины строк
        float maxRowW = 0;
        for (KeyBindData data : sortedBinds) {
            float nameW = itemFont.getWidth(data.name, FONT_SIZE);
            float keyW = keyFont.getWidth(data.key, FONT_SIZE);
            Font cFont = getCategoryFont(data.category);
            float iconW = cFont.getWidth(getCategoryIcon(data.category), CAT_ICON_SIZE);
            float rowNeededW = PAD_X + nameW + 10.0F * S + keyW + 3.5F * S + iconW + PAD_X;
            maxRowW = Math.max(maxRowW, rowNeededW);
        }

        float minCardW = 86.0F * S;
        float cardW = Math.max(minCardW, Math.max(minHeaderW, maxRowW));

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        float headerH = PAD_TOP + TITLE_FONT_SIZE + 3.8F * S;
        float dividerY = y + headerH;
        float startRowsY = dividerY + 3.2F * S;

        List<KeyBindData> activeRows = new ArrayList<>();
        List<String> toRemove = new ArrayList<>();
        float currentY = startRowsY;

        for (KeyBindData data : sortedBinds) {
            data.animation.update();
            data.animation.run(data.active ? 1.0F : 0.0F, 0.15F, Easings.QUAD_OUT, true);

            float a = data.animation.get();
            if (a <= 0.01F && !data.active) {
                toRemove.add(data.name);
                continue;
            }

            activeRows.add(data);
            currentY += (ROW_H + ROW_GAP) * a;
        }

        toRemove.forEach(displayedKeyBinds::remove);

        float cardH = (currentY - y) + PAD_BOTTOM - ROW_GAP;
        dragSetting.size.set(cardW, cardH);

        // 1. Отрисовка единого темного фона карточки
        renderBackground(x, y, cardW, cardH, cardAlpha, hudAlpha, RADIUS);

        // 2. Шапка "Keybinds" и иконка клавиатуры справа
        float titleX = x + PAD_X;
        float titleY = y + PAD_TOP;
        titleFont.draw("Keybinds", titleX, titleY, TITLE_FONT_SIZE, ColorUtil.getColor(245, 245, 250, cardAlpha));

        float headerIconX = x + cardW - PAD_X - headerIconW;
        float headerIconY = titleY + (TITLE_FONT_SIZE - ICON_FONT_SIZE) / 2F;
        int iconColor = ColorUtil.replAlpha(ColorUtil.client(), cardAlpha);
        headerIconFont.draw("z", headerIconX, headerIconY, ICON_FONT_SIZE, iconColor);

        // 3. Тонкая разделительная линия под шапкой
        RenderUtil.Render2D.rect(x + PAD_X, dividerY, cardW - PAD_X * 2F, 0.5F, ColorUtil.getColor(255, 255, 255, cardAlpha * 0.12F));

        // 4. Отрисовка строк биндов
        float renderRowY = startRowsY;

        for (KeyBindData data : activeRows) {
            float a = data.animation.get();
            float rowAlpha = cardAlpha * a;
            if (rowAlpha <= 0.01F) continue;

            float rowCenterY = renderRowY + ROW_H / 2F;

            // Название модуля слева
            float nameX = x + PAD_X;
            float nameY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            itemFont.draw(data.name, nameX, nameY, FONT_SIZE, ColorUtil.getColor(245, 245, 250, rowAlpha));

            // Иконка категории на правом краю
            String catIcon = getCategoryIcon(data.category);
            Font cFont = getCategoryFont(data.category);
            float catW = cFont.getWidth(catIcon, CAT_ICON_SIZE);
            float catX = x + cardW - PAD_X - catW;
            float catY = rowCenterY - CAT_ICON_SIZE / 2F;
            int catColor = ColorUtil.replAlpha(ColorUtil.client(), rowAlpha);
            cFont.draw(catIcon, catX, catY, CAT_ICON_SIZE, catColor);

            // Название кнопки бинда левее иконки
            float keyW = keyFont.getWidth(data.key, FONT_SIZE);
            float keyX = catX - 3.5F * S - keyW;
            float keyY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            keyFont.draw(data.key, keyX, keyY, FONT_SIZE, ColorUtil.getColor(180, 185, 195, rowAlpha));

            renderRowY += (ROW_H + ROW_GAP) * a;
        }
    }

    private String getCategoryIcon(Category category) {
        if (category == null) return "S";
        return switch (category) {
            case COMBAT -> "Q";
            case MOVEMENT -> "R";
            case PLAYER -> "S";
            case RENDER -> "U";
            case OTHER -> "V";
        };
    }

    private Font getCategoryFont(Category category) {
        return Fonts.category;
    }

    private void renderBackground(float x, float y, float w, float h, float alpha, float hudAlpha, float radius) {
        RenderUtil.Render2D.glow(x, y, w, h - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha * 0.12F), radius, 7, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, radius, ColorUtil.replAlpha(ColorUtil.background(), alpha * hudAlpha * 0.6F));
        RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(18, 20, 24, alpha * 0.85F), radius);
    }
}
