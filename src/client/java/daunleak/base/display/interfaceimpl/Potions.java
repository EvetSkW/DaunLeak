package daunleak.base.display.interfaceimpl;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

import java.util.*;

public class Potions implements IMinecraft {

    private final daunleak.base.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1);
    private final Map<String, EffectData> displayedEffects = new LinkedHashMap<>();

    public void onPacket(EventPacket event) {
        // Кастомные зелья больше не объединяются
    }

    public boolean onMouseClick(MousePressEvent event) {
        return false;
    }

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        boolean isChat = mc.currentScreen instanceof ChatScreen;

        // 1. Сбор всех актуальных эффектов игрока индивидуально
        collectEffects();

        // 2. Проверяем, есть ли реальные эффекты
        boolean hasRealActive = displayedEffects.values().stream()
                .anyMatch(data -> data.active && !data.key.startsWith("preview_"));

        boolean isPreviewMode = isChat && !hasRealActive;

        if (isPreviewMode) {
            setupPreviewData();
        } else {
            displayedEffects.keySet().removeIf(k -> k.startsWith("preview_"));
        }

        boolean isEmpty = displayedEffects.values().stream().noneMatch(data -> data.active || data.animation.get() > 0.01F);
        boolean closeCondition = isEmpty && !isChat;

        animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        dragSetting.active = !closeCondition;

        float alpha = animation1.getOutput();
        if (closeCondition && alpha <= 0.005F) return;

        float hudAlpha = InterFace.getInstance().alphaHUD.getValue();
        float cardAlpha = isChat ? 1.0F : alpha;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        // Компактные размеры, идентичные Cooldowns и KeyBinds
        float RADIUS = 4.5F * S;
        float PAD_X = 5.0F * S;
        float PAD_TOP = 4.2F * S;
        float PAD_BOTTOM = 4.0F * S;

        float TITLE_FONT_SIZE = 5.5F * S;
        float HEADER_ICON_SIZE = 6.5F * S;
        float FONT_SIZE = 5.2F * S;
        float EFFECT_ICON_SIZE = 8.5F * S;
        float ITEM_GAP = 2.5F * S;
        float ROW_H = 10.0F * S;
        float ROW_GAP = 1.5F * S;
        float SCROLL_OFFSET_Y = 3.0F * S;

        Font titleFont = Fonts.sf_bold;
        Font itemFont = Fonts.sf_bold;
        Font timeFont = Fonts.sf_medium;
        Font headerIconFont = Fonts.nightix_2;

        List<EffectData> sortedEffects = new ArrayList<>(displayedEffects.values());
        sortedEffects.sort((d1, d2) -> Integer.compare(d2.durationTicks, d1.durationTicks));

        // Расчёт ширины шапки
        float titleW = titleFont.getWidth("Potions", TITLE_FONT_SIZE);
        float headerIconW = headerIconFont.getWidth("P", HEADER_ICON_SIZE);
        float minHeaderW = PAD_X + titleW + 20.0F * S + headerIconW + PAD_X;

        // Расчёт ширины строк
        float maxRowW = 0;
        for (EffectData data : sortedEffects) {
            float nameW = getEffectNameWidth(itemFont, data, FONT_SIZE);
            float timeW = timeFont.getWidth(data.duration, FONT_SIZE);
            float rowNeededW = PAD_X + nameW + 10.0F * S + timeW + ITEM_GAP + EFFECT_ICON_SIZE + PAD_X;
            maxRowW = Math.max(maxRowW, rowNeededW);
        }

        float minCardW = 86.0F * S;
        float cardW = Math.max(minCardW, Math.max(minHeaderW, maxRowW));

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        float headerH = PAD_TOP + TITLE_FONT_SIZE + 3.8F * S;
        float dividerY = y + headerH;
        float startRowsY = dividerY + 3.2F * S;

        List<EffectData> activeRows = new ArrayList<>();
        List<String> toRemove = new ArrayList<>();
        float currentY = startRowsY;

        for (EffectData data : sortedEffects) {
            data.animation.update();
            data.animation.run(data.active ? 1.0F : 0.0F, 0.15F, Easings.QUAD_OUT, true);
            data.digitAnim.update();

            float a = data.animation.get();
            if (a <= 0.01F && !data.active) {
                toRemove.add(data.key);
                continue;
            }

            activeRows.add(data);
            currentY += (ROW_H + ROW_GAP) * a;
        }
        toRemove.forEach(displayedEffects::remove);

        float cardH = activeRows.isEmpty()
                ? (headerH + PAD_BOTTOM)
                : (currentY - y) + PAD_BOTTOM - ROW_GAP;
        dragSetting.size.set(cardW, cardH);

        // 1. Отрисовка единого тёмного фона карточки со свечением
        renderBackground(x, y, cardW, cardH, cardAlpha, hudAlpha, RADIUS);

        // 2. Шапка "Potions" и иконка зелья справа
        float titleX = x + PAD_X;
        float titleY = y + PAD_TOP;
        titleFont.draw("Potions", titleX, titleY, TITLE_FONT_SIZE, ColorUtil.replAlpha(ColorUtil.getColor(245, 245, 250), cardAlpha));

        float headerIconX = x + cardW - PAD_X - headerIconW;
        float headerIconY = titleY + (TITLE_FONT_SIZE - HEADER_ICON_SIZE) / 2F + 0.3F * S;
        int iconColor = ColorUtil.replAlpha(ColorUtil.client(), cardAlpha);
        headerIconFont.draw("P", headerIconX, headerIconY, HEADER_ICON_SIZE, iconColor);

        // 3. Тонкая разделительная линия под шапкой
        RenderUtil.Render2D.rect(x + PAD_X, dividerY, cardW - PAD_X * 2F, 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(255, 255, 255), cardAlpha * 0.12F));

        // 4. Отрисовка строк эффектов
        float renderRowY = startRowsY;

        for (EffectData data : activeRows) {
            float a = data.animation.get();
            float rowAlpha = cardAlpha * a;
            if (rowAlpha <= 0.01F) continue;

            float rowCenterY = renderRowY + ROW_H / 2F;

            // Название эффекта (+ уровень) слева
            float nameX = x + PAD_X;
            float nameY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            drawEffectName(itemFont, data, nameX, nameY, FONT_SIZE, rowAlpha, S);

            // Иконка эффекта справа
            float iconX = x + cardW - PAD_X - EFFECT_ICON_SIZE;
            float iconY = rowCenterY - EFFECT_ICON_SIZE / 2F;
            drawEffectIcon(eventDisplay, data.effectType, iconX, iconY, EFFECT_ICON_SIZE, rowAlpha);

            // Время перед иконкой
            float timeW = timeFont.getWidth(data.duration, FONT_SIZE);
            float timeX = iconX - ITEM_GAP - timeW;
            float timeY = rowCenterY - FONT_SIZE / 2F - 0.2F * S;
            int timeColor = ColorUtil.replAlpha(ColorUtil.getColor(235, 235, 240), rowAlpha);
            drawDuration(timeFont, data, timeX, timeY, FONT_SIZE, timeColor, SCROLL_OFFSET_Y);

            renderRowY += (ROW_H + ROW_GAP) * a;
        }
    }

    private void collectEffects() {
        displayedEffects.values().forEach(data -> data.active = false);
        if (mc.player == null) return;

        Collection<StatusEffectInstance> currentEffects = mc.player.getStatusEffects();
        if (currentEffects.isEmpty()) return;

        // Отображаем каждый активный эффект индивидуально
        for (StatusEffectInstance effect : currentEffects) {
            String rawName = effect.getEffectType().value().getName().getString();
            int amplifier = effect.getAmplifier() + 1;
            String duration = getDurationString(effect);
            boolean isNegative = effect.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL;

            addOrUpdateEffect(rawName, rawName, duration, amplifier, isNegative, effect.getDuration(), effect.getEffectType());
        }
    }

    private void setupPreviewData() {
        addPreview("preview_strength", "\u0421\u0438\u043b\u0430", "56\u0441", 2, false, 1120, StatusEffects.STRENGTH);
        addPreview("preview_speed", "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c", "4\u043c 56\u0441", 2, false, 5920, StatusEffects.SPEED);
        addPreview("preview_resistance", "\u0421\u043e\u043f\u0440\u043e\u0442\u0438\u0432\u043b\u0435\u043d\u0438\u0435", "9\u043c 56\u0441", 1, false, 11920, StatusEffects.RESISTANCE);
        addPreview("preview_fire_res", "\u041e\u0433\u043d\u0435\u0441\u0442\u043e\u0439\u043a\u043e\u0441\u0442\u044c", "9\u043c 56\u0441", 1, false, 11920, StatusEffects.FIRE_RESISTANCE);
        addPreview("preview_regen", "\u0420\u0435\u0433\u0435\u043d\u0435\u0440\u0430\u0446\u0438\u044f", "45\u0441", 1, false, 900, StatusEffects.REGENERATION);
        addPreview("preview_invis", "\u041d\u0435\u0432\u0438\u0434\u0438\u043c\u043e\u0441\u0442\u044c", "14\u043c 56\u0441", 1, false, 17920, StatusEffects.INVISIBILITY);
    }

    private void addPreview(String key, String name, String duration, int lvl, boolean negative,
                            int durationTicks, RegistryEntry<StatusEffect> effectType) {
        EffectData data = displayedEffects.computeIfAbsent(key, k -> {
            EffectData d = new EffectData(k, name, duration, lvl, negative, durationTicks, effectType);
            d.animation.set(1.0F);
            d.digitAnim.set(1.0F);
            return d;
        });
        data.name = name;
        data.duration = duration;
        data.lvl = lvl;
        data.negative = negative;
        data.durationTicks = durationTicks;
        data.effectType = effectType;
        data.active = true;
    }

    private void renderBackground(float x, float y, float w, float h, float alpha, float hudAlpha, float radius) {
        RenderUtil.Render2D.glow(x, y, w, h - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha * 0.12F), radius, 7, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, radius, ColorUtil.replAlpha(ColorUtil.background(), alpha * hudAlpha * 0.6F));
        RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(18, 20, 24, alpha * 0.85F), radius);
    }

    private void drawEffectName(Font font, EffectData data, float x, float y, float size, float alpha, float S) {
        int nameColor = data.negative ? ColorUtil.getColor(255, 105, 105, alpha) : ColorUtil.getColor(245, 245, 250, alpha);
        font.draw(data.name, x, y, size, nameColor);
        if (data.lvl > 1) {
            float nameW = font.getWidth(data.name, size);
            int lvlColor = data.negative ? ColorUtil.getColor(211, 47, 47, alpha) : ColorUtil.getColor(185, 160, 195, alpha);
            font.draw(" " + data.lvl, x + nameW, y, size, lvlColor);
        }
    }

    private float getEffectNameWidth(Font font, EffectData data, float size) {
        float w = font.getWidth(data.name, size);
        if (data.lvl > 1) {
            w += font.getWidth(" " + data.lvl, size);
        }
        return w;
    }

    private void drawDuration(Font font, EffectData data, float x, float y, float size, int color, float scrollOffsetY) {
        float t = data.digitAnim.get();

        String now = data.duration;
        String was = data.prevDuration == null ? now : data.prevDuration;

        if (was == null || t >= 1F || was.length() != now.length()) {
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

    private void drawEffectIcon(EventDisplay eventDisplay, RegistryEntry<StatusEffect> effectType, float x, float y, float iconSize, float alpha) {
        if (alpha <= 0.01F) return;
        Identifier effectTex = getEffectTexture(effectType);

        var matrices = eventDisplay.getDrawContext().getMatrices();

        matrices.pushMatrix();
        matrices.translate(x, y);

        matrices.scale(iconSize / 12F, iconSize / 12F);

        eventDisplay.getDrawContext().drawGuiTexture(RenderPipelines.GUI_TEXTURED, effectTex,
                0, 0, 12, 12, ColorUtil.getColor(255, alpha));

        matrices.popMatrix();
    }

    private static Identifier getEffectTexture(RegistryEntry<StatusEffect> effect) {
        if (effect == null) return Identifier.ofVanilla("mob_effect/speed");
        return effect.getKey()
                .map(RegistryKey::getValue)
                .map(id -> id.withPrefixedPath("mob_effect/"))
                .orElse(Identifier.ofVanilla("mob_effect/speed"));
    }

    private String getDurationString(StatusEffectInstance effect) {
        if (effect.isInfinite()) return "\u221e";
        int totalSeconds = effect.getDuration() / 20;
        return formatDuration(totalSeconds);
    }

    private String formatDuration(int totalSeconds) {
        if (totalSeconds < 0) return "\u221e";
        int h = totalSeconds / 3600;
        int m = (totalSeconds % 3600) / 60;
        int s = totalSeconds % 60;
        if (h > 0) {
            return m > 0 ? String.format("%d\u0447 %d\u043c", h, m) : String.format("%d\u0447", h);
        }
        if (m > 0) {
            return String.format("%d\u043c %d\u0441", m, s);
        }
        return String.format("%d\u0441", s);
    }

    private void addOrUpdateEffect(String key, String name, String duration, int lvl, boolean negative,
                                   int durationTicks, RegistryEntry<StatusEffect> effectType) {
        EffectData data = displayedEffects.computeIfAbsent(key, k -> new EffectData(
                k, name, duration, lvl, negative, durationTicks, effectType
        ));

        if (!duration.equals(data.duration)) {
            data.prevDuration = data.duration;
            data.duration = duration;
            data.digitAnim.set(0);
            data.digitAnim.run(1, 0.18, Easings.QUAD_OUT, true);
        }

        data.name = name;
        data.durationTicks = durationTicks;
        data.negative = negative;
        data.effectType = effectType;
        data.lvl = lvl;
        data.active = true;
    }

    private static class EffectData {
        String key;
        String name;
        String duration;
        String prevDuration;
        final Animation digitAnim = new Animation();
        final Animation animation = new Animation();
        boolean active;
        boolean negative;
        int durationTicks;
        int lvl;
        RegistryEntry<StatusEffect> effectType;

        public EffectData(String key, String name, String duration, int lvl, boolean negative, int durationTicks,
                          RegistryEntry<StatusEffect> effectType) {
            this.key = key;
            this.name = name;
            this.duration = duration;
            this.prevDuration = duration;
            this.lvl = lvl;
            this.negative = negative;
            this.durationTicks = durationTicks;
            this.active = true;
            this.effectType = effectType;
            this.animation.set(1.0F);
            this.digitAnim.set(1.0F);
        }
    }
}
