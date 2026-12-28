package daunleak.base.display.interfaceimpl;

import org.joml.Matrix3x2fStack;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.module.impl.player.ServerAssistant;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorFormatting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.notification.NotificationManager;
import daunleak.base.utils.render.EffectIconUtil;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

import java.util.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class Notify implements element {

    private static final java.util.regex.Pattern STATUS_PATTERN = java.util.regex.Pattern.compile(
            "(?iu)(деактивирован[а-яё]*\\.?|выключен[а-яё]*\\.?|не\\s+найден[а-яё]*\\.?|ошибк[а-яё]*\\.?|лишил[а-яё]*\\.?|потерял[а-яё]*\\.?|сломает[а-яё]*\\.?|заканчивает[а-яё]*\\.?|находится\\s+в\\s+кд\\.?|нет\\s+в\\s+инвентаре\\.?|в\\s+кд\\.?|включен[а-яё]*\\.?|найден[а-яё]*\\.?|использован[а-яё]*\\.?|использова[а-яё]*\\.?|активирован[а-яё]*\\.?|выстрелил[а-яё]*\\.?|свапнул[а-яё]*\\.?)"
    );

    private final Animation notifyGhostAnim = new Animation();
    private final Set<String> notifiedEffectExpiry = new HashSet<>();
    private final Map<Module, Boolean> prevModuleStates = new IdentityHashMap<>();
    private boolean moduleStatesInitialized = false;
    private final Set<EquipmentSlot> armorNotified = new HashSet<>();

    private static float S = 1.0F;

    private static float FONT_GHOST = 5.5F * S;
    private static float FONT_MAIN = 6.5F * S;

    private static float RADIUS = 5F * S;
    private static float ITEM_H = 16F * S;
    private static float GLOW_H = 15.5F * S;
    private static float STEP_Y = 19F * S;

    private static float GHOST_W = 80F * S;
    private static float GHOST_H = 14F * S;

    private static float STACK_BASE_W = 24F * S;
    private static float ITEM_BASE_W = 12F * S;

    public void onTick(BooleanSetting notifModules, BooleanSetting notifArmor, BooleanSetting notifEffects) {
        if (mc.player == null || mc.level == null) return;

        Collection<Module> allMods = Client.get().moduleManager().values();
        if (!moduleStatesInitialized) {
            for (Module m : allMods) prevModuleStates.put(m, m.isEnabled());
            moduleStatesInitialized = true;
        } else if (notifModules.getValue()) {
            for (Module m : allMods) {
                boolean prev = prevModuleStates.getOrDefault(m, false);
                boolean curr = m.isEnabled();
                if (prev != curr) {
                    NotificationManager.send(
                            m.getBigName() + (curr ? " включена" : " выключена"),
                            NotificationManager.Type.MODULE, m.getBigName());
                }
                prevModuleStates.put(m, curr);
            }
        } else {
            for (Module m : allMods) prevModuleStates.put(m, m.isEnabled());
        }

        if (notifArmor.getValue()) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (EquipmentSlot slot : slots) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (stack.isEmpty() || stack.getMaxDamage() == 0) {
                    armorNotified.remove(slot);
                    continue;
                }
                float dur = 1f - (float) stack.getDamageValue() / stack.getMaxDamage();
                if (dur <= 0.2f && !armorNotified.contains(slot)) {
                    armorNotified.add(slot);
                    NotificationManager.send("Броня сломается!", NotificationManager.Type.WARNING);
                } else if (dur > 0.2f) {
                    armorNotified.remove(slot);
                }
            }
        }

        if (notifEffects.getValue()) {
            for (MobEffectInstance inst : mc.player.getActiveEffects()) {
                String name = inst.getEffect().value().getDisplayName().getString();
                Identifier tex = getEffectTexture(inst.getEffect());
                if (inst.getDuration() <= 200 && !notifiedEffectExpiry.contains(name)) {
                    notifiedEffectExpiry.add(name);
                    NotificationManager.send(name + " заканчивается!", NotificationManager.Type.EFFECT, tex, 4000);
                }
            }
        }
    }

    private static Category resolveCategory(NotificationManager.Entry e) {
        if (e.iconGlyph != null && !e.iconGlyph.isEmpty()) {
            for (Module m : Client.get().moduleManager().values()) {
                if (e.iconGlyph.equalsIgnoreCase(m.getName()) || e.iconGlyph.equalsIgnoreCase(m.getBigName())) {
                    return m.getCategory();
                }
            }
        }
        if (e.text != null && !e.text.isEmpty()) {
            for (Module m : Client.get().moduleManager().values()) {
                if (e.text.toLowerCase(Locale.ROOT).contains(m.getBigName().toLowerCase(Locale.ROOT))
                        || e.text.toLowerCase(Locale.ROOT).contains(m.getName().toLowerCase(Locale.ROOT))) {
                    return m.getCategory();
                }
            }
        }
        return null;
    }

    private static Identifier resolveEffect(NotificationManager.Entry e) {
        if (e.effectTexture != null) return e.effectTexture;
        if (e.type == NotificationManager.Type.EFFECT) {
            return EffectIconUtil.getEffectTexture(e.itemStack, e.text);
        }
        return null;
    }

    private static ItemStack resolveItem(NotificationManager.Entry e) {
        if (e.itemStack != null && !e.itemStack.isEmpty()) {
            return e.itemStack;
        }
        if (e.text == null || e.text.isEmpty()) return null;
        String lower = e.text.toLowerCase(Locale.ROOT);

        if (mc.player != null) {
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack invStack = mc.player.getInventory().getItem(i);
                if (invStack.isEmpty()) continue;
                String invName = invStack.getHoverName().getString().toLowerCase(Locale.ROOT);
                if (!invName.isEmpty() && (lower.contains(invName) || invName.contains(lower))) {
                    return invStack;
                }
            }
        }

        if (lower.contains("дезориентаци")) return new ItemStack(net.minecraft.world.item.Items.ENDER_EYE);
        if (lower.contains("трапк")) return new ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP);
        if (lower.contains("пласт")) return new ItemStack(net.minecraft.world.item.Items.DRIED_KELP);
        if (lower.contains("явная пыль") || lower.contains("пыли") || lower.contains("пыль")) return new ItemStack(net.minecraft.world.item.Items.SUGAR);
        if (lower.contains("заморозк") || lower.contains("снег")) return new ItemStack(net.minecraft.world.item.Items.SNOWBALL);
        if (lower.contains("божья") || lower.contains("аур")) return new ItemStack(net.minecraft.world.item.Items.PHANTOM_MEMBRANE);
        if (lower.contains("гнев")) return ServerAssistant.createPotionStack(0xFF5555);
        if (lower.contains("ассасин")) return ServerAssistant.createPotionStack(0xFF55FF);
        if (lower.contains("снотвор")) return ServerAssistant.createPotionStack(0x5555FF);
        if (lower.contains("радиаци")) return ServerAssistant.createPotionStack(0x55FF55);
        if (lower.contains("палладин") || lower.contains("паладин")) return ServerAssistant.createPotionStack(0x55FFFF);
        if (lower.contains("святая") || lower.contains("святой")) return ServerAssistant.createPotionStack(0xFFFFFF);
        if (lower.contains("смерч")) return new ItemStack(net.minecraft.world.item.Items.FIRE_CHARGE);
        if (lower.contains("арбалет")) return new ItemStack(net.minecraft.world.item.Items.CROSSBOW);
        if (lower.contains("заряд ветра") || lower.contains("ветра")) return new ItemStack(net.minecraft.world.item.Items.WIND_CHARGE);
        if (lower.contains("перышко") || lower.contains("перо")) return new ItemStack(net.minecraft.world.item.Items.FEATHER);
        if (lower.contains("ливалка с платформой")) return new ItemStack(net.minecraft.world.item.Items.CLAY);
        if (lower.contains("ливалка") || lower.contains("магма")) return new ItemStack(net.minecraft.world.item.Items.MAGMA_CREAM);
        if (lower.contains("опыт")) return new ItemStack(net.minecraft.world.item.Items.EXPERIENCE_BOTTLE);
        if (lower.contains("хорус")) return new ItemStack(net.minecraft.world.item.Items.CHORUS_FRUIT);
        if (lower.contains("перл")) return new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL);
        if (lower.contains("фейерверк")) return new ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
        if (lower.contains("элитр")) return new ItemStack(net.minecraft.world.item.Items.ELYTRA);
        if (lower.contains("тотем")) return new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
        if (lower.contains("золотое яблоко") || lower.contains("гэппл")) return new ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE);
        if (lower.contains("чарк")) return new ItemStack(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE);
        if (lower.contains("шлем")) return new ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET);
        if (lower.contains("нагрудник")) return new ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE);
        if (lower.contains("поножи")) return new ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS);
        if (lower.contains("ботинки")) return new ItemStack(net.minecraft.world.item.Items.NETHERITE_BOOTS);
        return null;
    }

    public void onRender(DragSetting drag, InterFace interFace, EventDisplay eventDisplay) {

        S = 1.0F;
        FONT_GHOST = 5.5F * S;
        FONT_MAIN = 6.5F * S;
        RADIUS = 5F * S;
        ITEM_H = 16F * S;
        GLOW_H = 15.5F * S;
        STEP_Y = 19F * S;
        GHOST_W = 80F * S;
        GHOST_H = 14F * S;
        STACK_BASE_W = 24F * S;
        ITEM_BASE_W = 12F * S;

        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix = targetScale / currentScale;

        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        float alpha = getAlpha();

        synchronized (NotificationManager.entries()) {
            List<NotificationManager.Entry> notifs = NotificationManager.entries();
            notifs.removeIf(e -> e.removing && e.anim.get() <= 0.01f);

            for (NotificationManager.Entry e : notifs) {
                e.anim.update();
                if (e.isExpired()) e.removing = true;
                e.anim.run(e.removing ? 0f : 1f, 0.15f, Easings.SINE_OUT);
            }

            float PAD_LEFT = 5.0F * S;
            float PAD_RIGHT = 5.5F * S;
            float ICON_GAP = 3.8F * S;

            float stackW = 0;
            float stackH = 0;
            for (NotificationManager.Entry e : notifs) {
                float a = e.anim.get();
                if (a <= 0.01f) continue;
                Identifier effectTex = resolveEffect(e);
                ItemStack item = (effectTex == null) ? resolveItem(e) : null;
                Category cat = (item == null || item.isEmpty()) && effectTex == null ? resolveCategory(e) : null;
                boolean hasItemIcon = item != null && !item.isEmpty();
                boolean hasEffectIcon = effectTex != null;
                boolean hasCategoryIcon = cat != null || e.type == NotificationManager.Type.MODULE;
                boolean hasIcon = hasItemIcon || hasEffectIcon || hasCategoryIcon;

                float iconW = 0F;
                if (hasItemIcon || hasEffectIcon) {
                    iconW = 9.5F * S;
                } else if (hasCategoryIcon) {
                    Font catFont = (cat != null) ? cat.getIconFont() : Fonts.clickgui;
                    String catIcon = (cat != null) ? cat.getIcon() : "Q";
                    iconW = catFont.getWidth(catIcon, 8.2F * S);
                }

                String formatted = formatText(e, a, a);
                float tw = Fonts.sf_medium.getWidth(formatted, FONT_MAIN);
                float nw = hasIcon ? (PAD_LEFT + iconW + ICON_GAP + tw + PAD_RIGHT) : (PAD_LEFT + tw + PAD_RIGHT);
                stackW = Math.max(stackW, nw);
                stackH += (ITEM_H + 2 * S) * a;
            }

            boolean showGhost = mc.gui.screen() instanceof ChatScreen
                    && notifs.stream().noneMatch(e -> e.anim.get() > 0.01f);

            if (showGhost) {
                Category[] categories = Category.values();
                int cycleIndex = (int) ((System.currentTimeMillis() / 1000L) % categories.length);
                Category currentCat = categories[cycleIndex];

                String ghostText = "Уведомление";
                float tw = Fonts.sf_medium.getWidth(ghostText, FONT_MAIN);

                Font catFont = currentCat.getIconFont();
                String catIcon = currentCat.getIcon();
                float glyphSize = 8.2F * S;
                float glyphW = catFont.getWidth(catIcon, glyphSize);

                float ghostW = PAD_LEFT + glyphW + ICON_GAP + tw + PAD_RIGHT;
                stackW = Math.max(stackW, ghostW);
            }

            if (stackH <= 0) stackH = ITEM_H;
            if (stackW <= 0) stackW = GHOST_W;

            drag.size.set(stackW, stackH);

            float ny = drag.position.y;

            drag.active = showGhost || notifs.stream().anyMatch(e -> e.anim.get() > 0.01f);

            notifyGhostAnim.update();
            notifyGhostAnim.run(showGhost ? 1 : 0, 0.2, Easings.BACK_OUT, true);
            float ga = Mth.clamp(notifyGhostAnim.get(), 0F, 1F);

            if (ga > 0.01F) {
                Category[] categories = Category.values();
                int cycleIndex = (int) ((System.currentTimeMillis() / 1000L) % categories.length);
                Category currentCat = categories[cycleIndex];

                String ghostText = "Уведомление";
                float tw = Fonts.sf_medium.getWidth(ghostText, FONT_MAIN);

                Font catFont = currentCat.getIconFont();
                String catIcon = currentCat.getIcon();
                float glyphSize = 8.2F * S;
                float glyphW = catFont.getWidth(catIcon, glyphSize);

                float nw = PAD_LEFT + glyphW + ICON_GAP + tw + PAD_RIGHT;
                float nx = drag.position.x;
                float gy = ny;
                int glowColor = ColorUtil.getColor(0, 0.18F * ga);

                float notifyAlpha = 1.0F;
                float totalGaAlpha = ga * notifyAlpha;
                int bg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalGaAlpha);
                RenderUtil.Render2D.glow(nx, gy, nw, GLOW_H, glowColor, RADIUS, 12, 1);
                RenderUtil.Blur.blur(nx, gy, nw, ITEM_H, ga, RADIUS, bg);
                RenderUtil.Render2D.rect(nx, gy, nw, ITEM_H, bg, RADIUS);
                RenderUtil.Render2D.outline(nx, gy, nw, ITEM_H, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalGaAlpha), RADIUS);

                float glyphX = nx + PAD_LEFT;
                float glyphY = gy + (ITEM_H - catFont.getHeight(glyphSize)) / 2F - 0.5F * S;
                catFont.draw(catIcon, glyphX, glyphY, glyphSize, ThemeColor.getHudColor(ga));

                float textX = glyphX + glyphW + ICON_GAP;
                float textY = gy + (ITEM_H - Fonts.sf_medium.getHeight(FONT_MAIN)) / 2F + 0.2F * S;
                Fonts.sf_medium.draw(ghostText, textX, textY, FONT_MAIN, ThemeColor.getHudText(ga));
            }

            for (NotificationManager.Entry e : notifs) {
                float a = e.anim.get();
                if (a <= 0.01f) continue;

                Identifier effectTex = resolveEffect(e);
                ItemStack item = (effectTex == null) ? resolveItem(e) : null;
                Category cat = (item == null || item.isEmpty()) && effectTex == null ? resolveCategory(e) : null;
                boolean hasItemIcon = item != null && !item.isEmpty();
                boolean hasEffectIcon = effectTex != null;
                boolean hasCategoryIcon = cat != null || e.type == NotificationManager.Type.MODULE;
                boolean hasIcon = hasItemIcon || hasEffectIcon || hasCategoryIcon;

                Font catFont = hasCategoryIcon ? ((cat != null) ? cat.getIconFont() : Fonts.clickgui) : null;
                String catIcon = hasCategoryIcon ? ((cat != null) ? cat.getIcon() : "Q") : null;
                float glyphSize = 8.2F * S;
                float itemIconSize = 9.5F * S;

                float iconW = 0F;
                if (hasItemIcon || hasEffectIcon) {
                    iconW = itemIconSize;
                } else if (hasCategoryIcon) {
                    iconW = catFont.getWidth(catIcon, glyphSize);
                }

                String formatted = formatText(e, a, a);
                float tw = Fonts.sf_medium.getWidth(formatted, FONT_MAIN);
                float nw = hasIcon ? (PAD_LEFT + iconW + ICON_GAP + tw + PAD_RIGHT) : (PAD_LEFT + tw + PAD_RIGHT);

                float nx = drag.position.x;
                float actualY = ny;

                boolean isNegative = e.type == NotificationManager.Type.WARNING
                        || e.text.contains("не найден") || e.text.contains("не найдена")
                        || e.text.contains("не найдено") || e.text.contains("выключен")
                        || e.text.contains("деактивирована")
                        || e.text.contains("лишился") || e.text.contains("потерял")
                        || e.text.contains("сломается") || e.text.contains("заканчивается")
                        || e.text.contains("в кд") || e.text.contains("нет в инвентаре");
                boolean isPositive = e.text.contains("включен") || e.text.contains("активирована")
                        || e.text.toLowerCase(Locale.ROOT).contains("использова")
                        || e.text.toLowerCase(Locale.ROOT).contains("выстрелил")
                        || e.text.toLowerCase(Locale.ROOT).contains("свапнул");

                int glowColor = isNegative
                        ? ColorUtil.getColor(255, 75, 75, (int) (a * 0.22F * 255))
                        : (isPositive
                        ? ColorUtil.getColor(75, 255, 120, (int) (a * 0.18F * 255))
                        : ColorUtil.getColor(0, 0.18F * a));

                float notifyAlpha = 1.0F;
                float totalAlpha = a * notifyAlpha;
                int bg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalAlpha);
                RenderUtil.Render2D.glow(nx, actualY, nw, GLOW_H, glowColor, RADIUS, 12, 1);
                RenderUtil.Blur.blur(nx, actualY, nw, ITEM_H, a, RADIUS, bg);
                RenderUtil.Render2D.rect(nx, actualY, nw, ITEM_H, bg, RADIUS);
                RenderUtil.Render2D.outline(nx, actualY, nw, ITEM_H, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalAlpha), RADIUS);

                if (hasIcon) {
                    float iconX = nx + PAD_LEFT;

                    if (hasEffectIcon && eventDisplay != null && eventDisplay.getDrawContext() != null) {
                        float effY = actualY + (ITEM_H - itemIconSize) / 2F - 0.5F * S;
                        Matrix3x2fStack matrix = eventDisplay.getDrawContext().pose();
                        matrix.pushMatrix();
                        matrix.translate(iconX * scaleFix, effY * scaleFix);
                        eventDisplay.getDrawContext().blitSprite(
                                RenderPipelines.GUI_TEXTURED, effectTex,
                                0, 0, (int) (itemIconSize * scaleFix), (int) (itemIconSize * scaleFix));
                        matrix.popMatrix();
                    } else if (hasItemIcon && eventDisplay != null && eventDisplay.getDrawContext() != null) {
                        float iconCenterX = iconX + itemIconSize / 2F;
                        float iconCenterY = actualY + ITEM_H / 2F - 0.5F * S;
                        ItemRender.drawItemCenteredWithContext(eventDisplay.getDrawContext(), item, iconCenterX, iconCenterY, itemIconSize, a);
                    } else if (hasCategoryIcon) {
                        float glyphX = iconX;
                        float glyphY = actualY + (ITEM_H - catFont.getHeight(glyphSize)) / 2F - 0.5F * S;
                        catFont.draw(catIcon, glyphX, glyphY, glyphSize, ThemeColor.getHudColor(a));
                    }
                }

                float textX = hasIcon ? (nx + PAD_LEFT + iconW + ICON_GAP) : (nx + nw / 2f);
                float textY = actualY + (ITEM_H - Fonts.sf_medium.getHeight(FONT_MAIN)) / 2F + 0.2F * S;

                Client.get().render2D().flushAll();

                if (hasIcon) {
                    Fonts.sf_medium.draw(formatted, textX, textY, FONT_MAIN, ThemeColor.getHudText(a));
                } else {
                    Fonts.sf_medium.drawCentered(formatted, textX, textY, FONT_MAIN, ThemeColor.getHudText(a));
                }

                ny += STEP_Y * a;
            }
        }
    }

    private static String formatText(NotificationManager.Entry e, float a, float alpha) {
        if (e.text == null || e.text.isEmpty()) {
            return "";
        }
        String text = e.text;

        int redColor = ColorUtil.getColor(255, 85, 85, (int) (255 * a));
        int greenColor = ColorUtil.getColor(85, 255, 120, (int) (255 * a));
        int themeColor = ThemeColor.getHudColor(a * alpha);
        int defaultColor = ThemeColor.getHudText(a);

        int whiteColor = ColorUtil.getColor(255, 255, 255, (int) (255 * a));
        String redTag = ColorFormatting.getColor(redColor);
        String greenTag = ColorFormatting.getColor(greenColor);
        String whiteTag = ColorFormatting.getColor(whiteColor);
        String themeTag = ColorFormatting.getColor(themeColor);
        String defaultTag = ColorFormatting.getColor(defaultColor);

        if (e.iconGlyph != null && !e.iconGlyph.isEmpty() && text.contains(e.iconGlyph)) {
            text = text.replace(e.iconGlyph, whiteTag + e.iconGlyph + defaultTag);
        }

        java.util.regex.Matcher matcher = STATUS_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String word = matcher.group(1);
            String lower = word.toLowerCase(Locale.ROOT);
            if (lower.startsWith("деактивирован") || lower.startsWith("выключен") || lower.startsWith("не") || lower.startsWith("ошибк") || lower.startsWith("лишил") || lower.startsWith("потерял") || lower.startsWith("сломает") || lower.startsWith("заканчивает") || lower.contains("в кд") || lower.contains("нет в инвентаре")) {
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(redTag + word + defaultTag));
            } else {
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(greenTag + word + defaultTag));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static float getAlpha() {
        return ThemeColor.getOpacity() < 0.98f ? ThemeColor.getOpacity() : 0.98F;
    }

    private static Identifier getEffectTexture(Holder<MobEffect> effect) {
        return effect.unwrapKey()
                .map(ResourceKey::identifier)
                .map(id -> id.withPrefix("mob_effect/"))
                .orElse(Identifier.withDefaultNamespace("mob_effect/speed"));
    }

    @Override
    public void onRender(DragSetting drag, InterFace interFace) {
    }
}