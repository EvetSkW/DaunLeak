package daunleak.base.display.interfaceimpl;

import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class Cooldowns implements IMinecraft {

    private final daunleak.base.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final Map<String, CooldownData> displayedCooldowns = new LinkedHashMap<>();

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null) return;

        displayedCooldowns.values().forEach(data -> data.active = false);

        boolean isChat = mc.gui.screen() instanceof ChatScreen;

        // 1. Собираем актуальные кулдауны
        collectCooldowns();

        // 2. Проверяем, есть ли реальные активные кулдауны в инвентаре/мире
        boolean hasRealActive = displayedCooldowns.values().stream()
                .anyMatch(data -> data.active && !data.key.startsWith("preview_"));

        boolean isPreviewMode = isChat && !hasRealActive;

        if (isPreviewMode) {
            setupPreviewData();
        } else {
            displayedCooldowns.keySet().removeIf(k -> k.startsWith("preview_"));
        }

        boolean isEmpty = displayedCooldowns.values().stream().noneMatch(data -> data.active || data.animation.get() > 0.01f);
        boolean closeCondition = isEmpty && !isChat;

        animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        dragSetting.active = !closeCondition;

        float alpha = animation1.getOutput();
        if (closeCondition && alpha <= 0.005F) return;

        float hudAlpha = InterFace.getInstance().alphaHUD.getValue();
        float cardAlpha = isChat ? 1.0F : alpha;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        // Более плотные и компактные размеры
        float RADIUS = 4.5F * S;
        float PAD_X = 5.0F * S;
        float PAD_TOP = 4.2F * S;
        float PAD_BOTTOM = 4.0F * S;

        float TITLE_FONT_SIZE = 5.5F * S;
        float ICON_FONT_SIZE = 6.5F * S;
        float FONT_SIZE = 5.2F * S;
        float ITEM_ICON_SIZE = 8.5F * S;
        float ITEM_GAP = 2.5F * S;
        float ROW_H = 10.0F * S;
        float ROW_GAP = 1.5F * S;
        float SCROLL_OFFSET_Y = 3.0F * S;

        Font titleFont = Fonts.sf_bold;
        Font itemFont = Fonts.sf_bold;
        Font timeFont = Fonts.sf_medium;
        Font iconFont = Fonts.hud;

        List<CooldownData> sortedCooldowns = displayedCooldowns.values().stream()
                .sorted(Comparator.comparing((CooldownData data) -> data.name.toLowerCase()))
                .collect(Collectors.toList());

        // Расчёт ширины карточки
        float titleW = titleFont.getWidth("Cooldowns", TITLE_FONT_SIZE);
        float headerIconW = iconFont.getWidth("1", ICON_FONT_SIZE);
        float minHeaderW = PAD_X + titleW + 20.0F * S + headerIconW + PAD_X;

        float maxRowW = 0;
        for (CooldownData data : sortedCooldowns) {
            float nameW = itemFont.getWidth(data.name, FONT_SIZE);
            float timeW = timeFont.getWidth(data.timeStr, FONT_SIZE);
            float rowNeededW = PAD_X + nameW + 10.0F * S + timeW + ITEM_GAP + ITEM_ICON_SIZE + PAD_X;
            maxRowW = Math.max(maxRowW, rowNeededW);
        }

        float minCardW = 88.0F * S;
        float cardW = Math.max(minCardW, Math.max(minHeaderW, maxRowW));

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        float headerH = PAD_TOP + TITLE_FONT_SIZE + 3.8F * S;
        float dividerY = y + headerH;
        float startRowsY = dividerY + 3.2F * S;

        List<CooldownData> activeRows = new ArrayList<>();
        List<String> toRemove = new ArrayList<>();
        float currentY = startRowsY;

        for (CooldownData data : sortedCooldowns) {
            data.animation.update();
            data.animation.run(data.active ? 1f : 0f, 0.15f, Easings.QUAD_OUT, true);
            data.digitAnim.update();

            float a = data.animation.get();
            if (a <= 0.01f && !data.active) {
                toRemove.add(data.key);
                continue;
            }

            activeRows.add(data);
            currentY += (ROW_H + ROW_GAP) * a;
        }

        toRemove.forEach(displayedCooldowns::remove);

        float cardH = activeRows.isEmpty()
                ? (headerH + PAD_BOTTOM)
                : (currentY - y) + PAD_BOTTOM - ROW_GAP;
        dragSetting.size.set(cardW, cardH);

        // 1. Отрисовка единого темного фона карточки со свечением
        renderBackground(x, y, cardW, cardH, cardAlpha, hudAlpha, RADIUS);

        // 2. Шапка "Cooldowns" и круговая иконка таймера
        float titleX = x + PAD_X;
        float titleY = y + PAD_TOP;
        titleFont.draw("Cooldowns", titleX, titleY, TITLE_FONT_SIZE, ColorUtil.replAlpha(ColorUtil.getColor(245, 245, 250), cardAlpha));

        float headerIconX = x + cardW - PAD_X - headerIconW;
        float headerIconY = titleY + (TITLE_FONT_SIZE - ICON_FONT_SIZE) / 2F;
        int iconColor = ColorUtil.replAlpha(ColorUtil.client(), cardAlpha);
        iconFont.draw("1", headerIconX, headerIconY, ICON_FONT_SIZE, iconColor);

        // 3. Тонкая разделительная линия
        RenderUtil.Render2D.rect(x + PAD_X, dividerY, cardW - PAD_X * 2F, 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(255, 255, 255), cardAlpha * 0.12F));

        // 4. Отрисовка строк кулдаунов
        float renderRowY = startRowsY;

        for (CooldownData data : activeRows) {
            float a = data.animation.get();
            float rowAlpha = cardAlpha * a;
            if (rowAlpha <= 0.01F) continue;

            float rowCenterY = renderRowY + ROW_H / 2F;

            // Название предмета слева
            float nameX = x + PAD_X;
            float nameY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            itemFont.draw(data.name, nameX, nameY, FONT_SIZE, ColorUtil.replAlpha(data.color, rowAlpha));

            // Иконка предмета справа
            float iconCenterX = x + cardW - PAD_X - ITEM_ICON_SIZE / 2F;
            drawItemIcon(eventDisplay, data.stack, iconCenterX, rowCenterY, ITEM_ICON_SIZE, rowAlpha);

            // Время перед иконкой
            float timeW = timeFont.getWidth(data.timeStr, FONT_SIZE);
            float timeX = iconCenterX - ITEM_ICON_SIZE / 2F - ITEM_GAP - timeW;
            float timeY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            int timeColor = ColorUtil.replAlpha(ColorUtil.getColor(235, 235, 240), rowAlpha);
            drawDuration(timeFont, data, timeX, timeY, FONT_SIZE, timeColor, SCROLL_OFFSET_Y);

            renderRowY += (ROW_H + ROW_GAP) * a;
        }
    }

    private void renderBackground(float x, float y, float w, float h, float alpha, float hudAlpha, float radius) {
        RenderUtil.Render2D.glow(x, y, w, h - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha * 0.12F), radius, 7, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, radius, ColorUtil.replAlpha(ColorUtil.background(), alpha * hudAlpha * 0.6F));
        RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(18, 20, 24, alpha * 0.85F), radius);
    }

    private void setupPreviewData() {
        addPreview("preview_notch", Items.ENCHANTED_GOLDEN_APPLE.getDefaultInstance(), "\u0447\u0430\u0440\u043a\u0430", 0xFF26C6DA, "1m 42s");
        addPreview("preview_gepple", Items.GOLDEN_APPLE.getDefaultInstance(), "\u0433\u0435\u043f\u043b", 0xFFFFD700, "28s");
    }

    private void addPreview(String key, ItemStack stack, String name, int color, String timeStr) {
        CooldownData data = displayedCooldowns.computeIfAbsent(key,
                k -> new CooldownData(k, stack, name, color, timeStr));
        data.stack = stack;
        data.name = name;
        data.color = color;
        data.timeStr = timeStr;
        data.active = true;
    }

    private void collectCooldowns() {
        if (mc.player == null) return;

        ItemCooldowns manager = mc.player.getCooldowns();
        if (manager == null || manager.cooldowns == null || manager.cooldowns.isEmpty()) return;

        int currentTick = manager.tickCount;

        for (Map.Entry<Identifier, ItemCooldowns.CooldownInstance> entry : manager.cooldowns.entrySet()) {
            Identifier id = entry.getKey();
            ItemCooldowns.CooldownInstance cdEntry = entry.getValue();
            if (id == null || cdEntry == null) continue;

            int remainingTicks = cdEntry.endTime - currentTick;
            if (remainingTicks > 0) {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                if (item == null) continue;

                boolean hasInInventory = false;
                ItemStack foundStack = ItemStack.EMPTY;

                for (int i = 0; i < 36; i++) {
                    ItemStack stack = mc.player.getInventory().getItem(i);
                    if (!stack.isEmpty() && stack.getItem() == item) {
                        hasInInventory = true;
                        foundStack = stack;
                        break;
                    }
                }

                if (!hasInInventory) {
                    ItemStack offhand = mc.player.getOffhandItem();
                    if (!offhand.isEmpty() && offhand.getItem() == item) {
                        hasInInventory = true;
                        foundStack = offhand;
                    }
                }

                float seconds = remainingTicks / 20.0F;
                String timeStr = formatTime(seconds);

                ItemStack stack = !foundStack.isEmpty() ? foundStack : item.getDefaultInstance();
                ItemInfo info = getItemInfo(stack);

                String key = id.toString();
                CooldownData data = displayedCooldowns.get(key);
                if (data == null) {
                    data = new CooldownData(key, stack, info.name, info.color, timeStr);
                    data.animation.set(0.0F);
                    displayedCooldowns.put(key, data);
                } else {
                    data.stack = stack;
                    data.name = info.name;
                    data.color = info.color;
                }

                if (!timeStr.equals(data.timeStr)) {
                    data.prevTimeStr = data.timeStr;
                    data.timeStr = timeStr;
                    data.digitAnim.set(0);
                    data.digitAnim.run(1, 0.18, Easings.QUAD_OUT, true);
                }

                data.active = true;
            }
        }
    }

    private ItemInfo getItemInfo(ItemStack stack) {
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            Component custom = stack.getHoverName();
            int color = 0xFFF5F5FA;
            if (custom.getStyle() != null && custom.getStyle().getColor() != null) {
                color = custom.getStyle().getColor().getValue() | 0xFF000000;
            }
            return new ItemInfo(custom.getString(), color);
        }
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            return new ItemInfo("\u0447\u0430\u0440\u043a\u0430", 0xFF26C6DA);
        }
        if (stack.is(Items.GOLDEN_APPLE)) {
            return new ItemInfo("\u0433\u0435\u043f\u043b", 0xFFFFD700);
        }
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            return new ItemInfo("\u0422\u043e\u0442\u0435\u043c \u0431\u0435\u0441\u0441\u043c\u0435\u0440\u0442\u0438\u044f", 0xFFF5F5FA);
        }
        if (stack.is(Items.FIREWORK_ROCKET)) {
            return new ItemInfo("\u0424\u0435\u0439\u0435\u0440\u0432\u0435\u0440\u043a", 0xFFF5F5FA);
        }
        if (stack.is(Items.CHORUS_FRUIT)) {
            return new ItemInfo("\u0445\u043e\u0440\u0443\u0441", 0xFFCE93D8);
        }
        if (stack.is(Items.ENDER_PEARL)) {
            return new ItemInfo("\u043f\u0435\u0440\u043b", 0xFF80CBC4);
        }
        if (stack.is(Items.WIND_CHARGE)) {
            return new ItemInfo("\u0431\u0440\u0438\u0437", 0xFF81D4FA);
        }
        if (stack.is(Items.DRIED_KELP)) {
            return new ItemInfo("\u043f\u043b\u0430\u0441\u0442", 0xFF81C784);
        }
        if (stack.is(Items.NETHERITE_SCRAP)) {
            return new ItemInfo("\u0442\u0440\u0430\u043f\u043a\u0430", 0xFFBCAAA4);
        }
        return new ItemInfo(stack.getHoverName().getString(), 0xFFF5F5FA);
    }

    private String formatTime(float remainingSeconds) {
        if (remainingSeconds >= 60.0F) {
            int mins = (int) (remainingSeconds / 60.0F);
            int secs = (int) (remainingSeconds % 60.0F);
            return String.format(Locale.US, "%dm %02ds", mins, secs);
        } else if (remainingSeconds >= 5.0F) {
            return String.format(Locale.US, "%ds", (int) Math.ceil(remainingSeconds));
        } else {
            return String.format(Locale.US, "%.1fs", remainingSeconds);
        }
    }

    private void drawDuration(Font font, CooldownData data, float x, float y, float size, int color, float scrollOffsetY) {
        float t = data.digitAnim.get();

        String now = data.timeStr;
        String was = data.prevTimeStr;

        if (was == null || was.length() != now.length() || t >= 1F || was.equals(now)) {
            font.draw(now, x, y, size, color);
            return;
        }

        float cx = x;

        for (int i = 0; i < now.length(); i++) {
            String ch = now.substring(i, i + 1);

            int j = was.length() - (now.length() - i);
            String old = j >= 0 && j < was.length() ? was.substring(j, j + 1) : null;

            if (ch.equals(old)) {
                font.draw(ch, cx, y, size, color);
            } else {
                font.draw(ch, cx, y + scrollOffsetY * (1 - t), size, ColorUtil.multAlpha(color, t));
                if (old != null) {
                    font.draw(old, cx, y - scrollOffsetY * t, size, ColorUtil.multAlpha(color, 1 - t));
                }
            }

            cx += font.getWidth(ch, size);
        }
    }

    private void drawItemIcon(EventDisplay eventDisplay, ItemStack stack, float centerX, float centerY, float size, float alpha) {
        if (stack == null || stack.isEmpty() || alpha <= 0.01f) return;
        ItemRender.drawItemCenteredWithContext(eventDisplay.getDrawContext(), stack, centerX, centerY, size, alpha);
    }

    private record ItemInfo(String name, int color) {}

    private static class CooldownData {
        final String key;
        ItemStack stack;
        String name;
        int color;
        String timeStr;
        String prevTimeStr;
        final Animation digitAnim = new Animation();
        final Animation animation = new Animation();
        boolean active;

        public CooldownData(String key, ItemStack stack, String name, int color, String timeStr) {
            this.key = key;
            this.stack = stack;
            this.name = name;
            this.color = color;
            this.timeStr = timeStr;
            this.prevTimeStr = timeStr;
            this.active = true;
            this.digitAnim.set(1.0F);
            this.animation.set(1.0F);
        }
    }
}
