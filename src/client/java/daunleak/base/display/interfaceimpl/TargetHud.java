package daunleak.base.display.interfaceimpl;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.display.InterFace;
import daunleak.base.module.impl.utils.NameProtect;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import daunleak.base.utils.taskript.StopWatch;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class TargetHud implements element {

    private static final Identifier HEART_ICON = Identifier.of("client", "textures/hud/heart.png");

    private final daunleak.base.utils.animation.satoshi.Animation openAnimation = new EaseInOutQuad(220, 1);
    private final Animation animBaseHP = new Animation();
    private final Animation animAbsHP = new Animation();
    private final Animation animHpText = new Animation();
    private final Animation animCircleHp = new Animation();
    private final Animation settingsAnim = new Animation();
    private final Animation particleSwitchAnim = new Animation();
    private final StopWatch time = new StopWatch();
    private final List<TargetParticle> particles = new ArrayList<>();

    private LivingEntity target;
    private long lastParticleSpawn = 0;
    private float maxAbsorptionSeen = 16F;

    private boolean settingsOpen = false;
    private float lastX, lastY, lastW, lastH;
    private float panelX, panelY, panelW, panelH;

    @Override
    public void onRender(DragSetting drag, InterFace interFace) {
    }

    public boolean onMouseClick(MousePressEvent event) {
        if (event.getAction() != 1) return false;
        if (!(mc.currentScreen instanceof ChatScreen)) return false;

        float mouseX = (float) event.getMouseX();
        float mouseY = (float) event.getMouseY();
        InterFace interFace = InterFace.getInstance();

        // ПКМ (кнопка 1): Открытие / закрытие панели настроек
        if (event.getButton() == 1) {
            if (isHover(mouseX, mouseY, lastX, lastY, lastW, lastH)) {
                settingsOpen = !settingsOpen;
                return true;
            }
            if (settingsAnim.get() > 0.05F && isHover(mouseX, mouseY, panelX, panelY, panelW, panelH)) {
                settingsOpen = !settingsOpen;
                return true;
            }
        }

        // ЛКМ (кнопка 0): Клик внутри панели настроек
        if (event.getButton() == 0) {
            if (settingsOpen && settingsAnim.get() > 0.1F) {
                float S = interFace != null ? interFace.sizeHud.getValue() * 1.06F : 1.0F;
                float btnH = 9.0F * S;
                float btnGap = 3.0F * S;
                float btnW = (panelW - 10F * S - btnGap) / 2F;
                float btn1X = panelX + 5F * S;
                float btn2X = btn1X + btnW + btnGap;

                // Кнопки режима ("Полоска" / "Кружочек")
                float btnModeY = panelY + 12.0F * S;
                if (isHover(mouseX, mouseY, btn1X, btnModeY, btnW, btnH)) {
                    if (interFace != null) {
                        interFace.targetHudMode.set("Полоска");
                        interFace.saveHudSettings();
                    }
                    return true;
                }
                if (isHover(mouseX, mouseY, btn2X, btnModeY, btnW, btnH)) {
                    if (interFace != null) {
                        interFace.targetHudMode.set("Кружочек");
                        interFace.saveHudSettings();
                    }
                    return true;
                }

                // Кнопки позиции брони ("Сверху" / "Внутри")
                float btnArmorY = panelY + 23.0F * S;
                if (isHover(mouseX, mouseY, btn1X, btnArmorY, btnW, btnH)) {
                    if (interFace != null) {
                        interFace.targetHudArmorPos.set("Сверху");
                        interFace.saveHudSettings();
                    }
                    return true;
                }
                if (isHover(mouseX, mouseY, btn2X, btnArmorY, btnW, btnH)) {
                    if (interFace != null) {
                        interFace.targetHudArmorPos.set("Внутри");
                        interFace.saveHudSettings();
                    }
                    return true;
                }

                // Переключатель "Частицы"
                float partY = panelY + 34.5F * S;
                float partH = 8.0F * S;
                if (isHover(mouseX, mouseY, panelX + 4F * S, partY, panelW - 8F * S, partH)) {
                    if (interFace != null) {
                        interFace.targetHudParticles.set(!interFace.targetHudParticles.getValue());
                        interFace.saveHudSettings();
                    }
                    return true;
                }

                // Клик вне панели и таргетхуда закрывает настройки
                if (!isHover(mouseX, mouseY, panelX, panelY, panelW, panelH)
                        && !isHover(mouseX, mouseY, lastX, lastY, lastW, lastH)) {
                    settingsOpen = false;
                }
            }
        }
        return false;
    }

    public void onRender(DragSetting drag, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null || mc.world == null) return;

        boolean isChat = mc.currentScreen instanceof ChatScreen;
        if (!isChat && settingsOpen) {
            settingsOpen = false;
        }

        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        LivingEntity auraTarget = AttackAura.target;
        if (Client.get().moduleManager().get(AttackAura.class).isEnabled() && auraTarget != null) {
            target = auraTarget;
            time.reset();
        }

        if (auraTarget == null && mc.targetedEntity != null) {
            target = mc.targetedEntity.getEntity();
            time.reset();
        }

        if (isChat) {
            target = mc.player;
            time.reset();
        }

        boolean inWorld = target != null && mc.world != null && !target.isRemoved();
        boolean out = !inWorld || time.finished(400);
        openAnimation.setDirection(out ? Direction.BACKWARDS : Direction.FORWARDS);

        float alpha = openAnimation.getOutput();
        if (alpha <= 0.0F || target == null) {
            drag.active = false;
            particles.clear();
            return;
        }

        drag.active = true;

        String mode = interFace != null ? interFace.targetHudMode.getValue() : "Полоска";
        boolean isCircleMode = "Кружочек".equalsIgnoreCase(mode);
        boolean armorAbove = interFace == null || "Сверху".equalsIgnoreCase(interFace.targetHudArmorPos.getValue());

        // --- Расчет здоровья, золотых сердец и форматирования ---
        float maxBaseHp = Math.max(1F, target.getMaxHealth());
        float totalHp = getHealth(target);
        float baseHp = Math.min(maxBaseHp, target.getHealth());

        float absorption = Math.max(target.getAbsorptionAmount(), Math.max(0F, totalHp - maxBaseHp));
        if (absorption > 0F && totalHp > maxBaseHp) {
            baseHp = maxBaseHp;
        }

        // В чате при предпросмотре режима "Полоска" показываем золотую полоску, если нет поглощения
        if (isChat && !isCircleMode && absorption <= 0F) {
            absorption = 4.0F;
        }

        if (absorption > maxAbsorptionSeen) {
            maxAbsorptionSeen = absorption;
        } else if (absorption <= 0F) {
            maxAbsorptionSeen = 16F;
        }

        animHpText.update();
        animHpText.run(totalHp, 0.2F, Easings.LINEAR);

        float displayHp = animHpText.get();
        String hpText;
        if (displayHp >= 100F || displayHp == (long) displayHp) {
            hpText = String.format(Locale.US, "%.0f", displayHp);
        } else {
            hpText = String.format(Locale.US, "%.1f", displayHp);
        }

        String name = target.getName().getString();
        if (mc.player != null && name.equals(mc.player.getName().getString()) &&
                Client.get().moduleManager().get(NameProtect.class).isEnabled()) {
            name = "Exclusive";
        }

        // Оборудование
        List<ItemStack> armorList = getArmorStacks(target, isChat);
        List<ItemStack> heldList = getHeldStacks(target, isChat);
        List<ItemStack> allEquip = new ArrayList<>(armorList);
        allEquip.addAll(heldList);

        Font nameFont = Fonts.sf_bold;
        float nameSize = 5.2F * S;
        float nameW = nameFont.getWidth(name, nameSize);

        float H;
        float RADIUS;
        float facePad;
        float faceSize;
        float faceRadius;
        float contentStartX;
        float rightPad;
        float W;

        float equipItemSize = 7.2F * S;
        float equipItemSpacing = equipItemSize + 2.0F * S;
        float totalEquipW = allEquip.isEmpty() ? 0F : (allEquip.size() * equipItemSpacing - 2.0F * S);

        if (armorAbove) {
            // Режим: Броня сверху таргет худа
            H = 20.0F * S;
            RADIUS = 5.0F * S;
            facePad = 2.5F * S;
            faceSize = 15.0F * S;
            faceRadius = 3.0F * S;
            contentStartX = facePad + faceSize + 4.0F * S;
            rightPad = 4.5F * S;

            if (isCircleMode) {
                float minContentW = contentStartX + nameW + 6F * S + 22F * S;
                W = Math.max(76F * S, minContentW);
                if (totalEquipW > 0) {
                    W = Math.max(W, totalEquipW + 12F * S);
                }
            } else {
                Font hpFont = Fonts.sf_bold;
                float hpSize = 5.0F * S;
                float heartSize = 4.6F * S;
                float hpTextW = hpFont.getWidth(hpText, hpSize);
                float hpGroupW = hpTextW + 2.2F * S + heartSize;
                float minContentW = contentStartX + nameW + 10F * S + hpGroupW + rightPad;
                W = Math.max(82F * S, minContentW);
                if (totalEquipW > 0) {
                    W = Math.max(W, totalEquipW + 12F * S);
                }
            }
        } else {
            // Режим: Броня внутри таргет худа
            if (isCircleMode) {
                H = 24.0F * S;
                RADIUS = 5.5F * S;
                facePad = 3.0F * S;
                faceSize = 17.0F * S;
                faceRadius = 3.2F * S;
                contentStartX = facePad + faceSize + 3.8F * S;
                rightPad = 4.0F * S;

                float itemSize = 5.8F * S;
                float itemSpacing = itemSize + 1.2F * S;
                float equipW = allEquip.size() * itemSpacing;
                float centerContentW = Math.max(nameW, equipW);
                float circleReserve = 19.0F * S;
                W = Math.max(80F * S, contentStartX + centerContentW + circleReserve);
            } else {
                H = 29.0F * S;
                RADIUS = 5.5F * S;
                facePad = 3.0F * S;
                faceSize = 19.0F * S;
                faceRadius = 3.2F * S;
                contentStartX = facePad + faceSize + 3.8F * S;
                rightPad = 4.0F * S;

                Font hpFont = Fonts.sf_bold;
                float hpSize = 5.0F * S;
                float heartSize = 4.6F * S;
                float hpTextW = hpFont.getWidth(hpText, hpSize);
                float hpGroupW = hpTextW + 2.2F * S + heartSize;

                float itemSize = 6.2F * S;
                float itemSpacing = itemSize + 1.5F * S;
                float armorW = armorList.size() * itemSpacing;
                float heldW = heldList.size() * itemSpacing;
                float minItemsW = contentStartX + armorW + (heldList.isEmpty() ? 0 : (2.5F * S + heldW)) + rightPad;
                float minTextW = contentStartX + nameW + 8F * S + hpGroupW + rightPad;
                W = Math.max(86F * S, Math.max(minTextW, minItemsW));
            }
        }

        drag.size.set(W, H);

        float x = drag.position.x;
        float y = drag.position.y;
        lastX = x;
        lastY = y;
        lastW = W;
        lastH = H;

        float yAnim = y + (1.0F - alpha) * 4F * S;

        // --- 0. Отрисовка брони и предметов в руках СВЕРХУ таргет худа ---
        if (armorAbove && !allEquip.isEmpty()) {
            float equipStartX = x + (W - totalEquipW) / 2F;
            float equipY = yAnim - equipItemSize - 3.2F * S;

            float curEquipX = equipStartX;
            for (ItemStack stack : allEquip) {
                renderSlotItem(eventDisplay, stack, curEquipX, equipY, equipItemSize, alpha, S);
                curEquipX += equipItemSpacing;
            }
        }

        // --- 1. Фоновая подложка (Dark frosted plate) ---
        float hudAlpha = interFace != null ? interFace.alphaHUD.getValue() : 0.75F;
        renderBackground(x, yAnim, W, H, alpha, hudAlpha, RADIUS);

        // --- 2. Голова игрока ---
        float faceY = yAnim + (H - faceSize) / 2F;
        drawFace(target, eventDisplay.getPartialTicks(), x + facePad, faceY, faceSize, faceRadius, alpha);

        if (isCircleMode) {
            // --- РЕЖИМ: «Кружочек» ---
            renderCircleMode(eventDisplay, target, x, yAnim, W, H, contentStartX, name, nameFont, nameSize,
                    armorList, heldList, hpText, totalHp, maxBaseHp, armorAbove, alpha, S);
        } else {
            // --- РЕЖИМ: «Полоска» ---
            renderBarMode(eventDisplay, target, x, yAnim, W, H, contentStartX, rightPad, name, nameFont, nameSize,
                    hpText, armorList, heldList, totalHp, baseHp, maxBaseHp, absorption, armorAbove, alpha, S);
        }

        // --- Частицы ---
        if (interFace != null && interFace.targetHudParticles.getValue()) {
            updateAndRenderParticles(x, yAnim, W, H, alpha, S);
        }

        // --- Отрисовка панели настроек по ПКМ в чате ---
        float mouseX = (float) (mc.mouse.getX() * mc.getWindow().getScaledWidth() / mc.getWindow().getWidth());
        float mouseY = (float) (mc.mouse.getY() * mc.getWindow().getScaledHeight() / mc.getWindow().getHeight());
        renderSettingsPanel(mouseX, mouseY, interFace, S);
    }

    private void renderBarMode(EventDisplay eventDisplay, LivingEntity entity, float x, float yAnim, float W, float H,
                               float contentStartX, float rightPad, String name, Font nameFont, float nameSize,
                               String hpText, List<ItemStack> armorList, List<ItemStack> heldList,
                               float totalHp, float baseHp, float maxBaseHp, float absorption,
                               boolean armorAbove, float alpha, float S) {
        float hpRatio = MathHelper.clamp(totalHp / maxBaseHp, 0F, 1F);
        int hpColor;
        int heartColor;
        if (hpRatio > 0.5F) {
            hpColor = ColorUtil.interpolateColor(ColorUtil.getColor(250, 204, 21), ColorUtil.getColor(74, 222, 128), (hpRatio - 0.5F) * 2F);
            heartColor = ColorUtil.interpolateColor(ColorUtil.getColor(234, 179, 8), ColorUtil.getColor(34, 197, 94), (hpRatio - 0.5F) * 2F);
        } else {
            hpColor = ColorUtil.interpolateColor(ColorUtil.getColor(239, 68, 68), ColorUtil.getColor(250, 204, 21), hpRatio * 2F);
            heartColor = ColorUtil.interpolateColor(ColorUtil.getColor(220, 38, 38), ColorUtil.getColor(234, 179, 8), hpRatio * 2F);
        }
        hpColor = ColorUtil.replAlpha(hpColor, alpha);
        heartColor = ColorUtil.replAlpha(heartColor, alpha);

        // 1. Верхний ряд: Имя игрока слева, Сердечко + HP справа
        float topY = armorAbove ? (yAnim + 3.0F * S) : (yAnim + 2.8F * S);
        Font hpFont = Fonts.sf_bold;
        float hpSize = 5.0F * S;
        float heartSize = 4.6F * S;
        float hpTextW = hpFont.getWidth(hpText, hpSize);

        float heartX = x + W - rightPad - heartSize;
        float heartY = topY + (hpSize - heartSize) / 2F;
        float hpTextX = heartX - 2.2F * S - hpTextW;

        // Имя игрока
        float maxNameW = hpTextX - (x + contentStartX) - 3F * S;
        nameFont.drawFadingText(name, x + contentStartX, topY, maxNameW, ColorUtil.getColor(245, alpha), nameSize);

        // HP текст и сердечко
        hpFont.draw(hpText, hpTextX, topY, hpSize, hpColor);
        RenderUtil.Images.texture(HEART_ICON, heartX, heartY, heartSize, heartSize, 1F, heartColor);

        // 2. Если броня внутри - отображаем ряд предметов
        if (!armorAbove) {
            float itemsY = yAnim + 10.0F * S;
            float itemSize = 6.2F * S;
            float itemSpacing = itemSize + 1.5F * S;

            // Броня
            float curArmorX = x + contentStartX;
            for (ItemStack stack : armorList) {
                renderSlotItem(eventDisplay, stack, curArmorX, itemsY, itemSize, alpha, S);
                curArmorX += itemSpacing;
            }

            // Предметы в руках (следуют сразу за броней с небольшим отступом)
            float curHeldX = curArmorX + (armorList.isEmpty() ? 0F : 2.5F * S);
            for (ItemStack stack : heldList) {
                renderSlotItem(eventDisplay, stack, curHeldX, itemsY, itemSize, alpha, S);
                curHeldX += itemSpacing;
            }
        }

        // 3. Хитбар (Фиолетовый + Золотое поглощение)
        float barH = armorAbove ? (4.0F * S) : (3.6F * S);
        float barY = armorAbove ? (yAnim + 11.2F * S) : (yAnim + H - 4.0F * S - barH);
        float barX = x + contentStartX;
        float barW = W - contentStartX - rightPad;
        float barRadius = barH / 2F;

        // Подложка бара
        RenderUtil.Render2D.rect(barX, barY, barW, barH, ColorUtil.getColor(28, 28, 34, (int) (180 * alpha)), barRadius);
        RenderUtil.Render2D.outline(barX, barY, barW, barH, 0.5F, ColorUtil.getColor(255, 0.05F * alpha), barRadius);

        float totalMax = maxBaseHp + (absorption > 0 ? absorption : 0F);
        float baseRatio = MathHelper.clamp(baseHp / totalMax, 0F, 1F);
        float absRatio = MathHelper.clamp(absorption / totalMax, 0F, 1F);

        animBaseHP.update();
        animBaseHP.run(baseRatio * barW, 0.25F, Easings.QUAD_OUT, true);
        float baseFilledW = MathHelper.clamp(animBaseHP.get(), 0F, barW);

        animAbsHP.update();
        animAbsHP.run(absRatio * barW, 0.25F, Easings.QUAD_OUT, true);
        float absFilledW = MathHelper.clamp(animAbsHP.get(), 0F, barW - baseFilledW);

        // Основная полоска здоровья в цвет темы
        if (baseFilledW > 0.5F) {
            float capW = Math.max(barH, baseFilledW);
            int themeStart = ThemeColor.getMenuAccent1(alpha);
            int themeEnd = ThemeColor.getMenuAccent2(alpha);
            RenderUtil.Render2D.glow(barX, barY, capW, barH, ColorUtil.replAlpha(themeStart, 0.35F * alpha), barRadius, 6 * S, 1);
            RenderUtil.Render2D.gradientRect(barX, barY, capW, barH,
                    new int[]{themeStart, themeEnd, themeEnd, themeStart}, barRadius);
        }

        // Золотая полоска поглощения справа от фиолетовой
        if (absorption > 0 && absFilledW > 0.5F) {
            float goldX = barX + baseFilledW;
            float goldW = Math.max(barH, absFilledW);
            if (goldX + goldW > barX + barW) {
                goldW = (barX + barW) - goldX;
            }

            if (goldW > 0.5F) {
                int goldLeft = ColorUtil.getColor(234, 179, 8, (int) (255 * alpha));
                int goldRight = ColorUtil.getColor(245, 158, 11, (int) (255 * alpha));
                RenderUtil.Render2D.glow(goldX, barY, goldW, barH, ColorUtil.getColor(255, 200, 30, (int) (70 * alpha)), barRadius, 5 * S, 1);
                RenderUtil.Render2D.gradientRect(goldX, barY, goldW, barH,
                        new int[]{goldLeft, goldRight, goldRight, goldLeft}, barRadius);
            }
        }
    }

    private void renderCircleMode(EventDisplay eventDisplay, LivingEntity entity, float x, float yAnim, float W, float H,
                                  float contentStartX, String name, Font nameFont, float nameSize,
                                  List<ItemStack> armorList, List<ItemStack> heldList,
                                  String hpText, float totalHp, float maxBaseHp,
                                  boolean armorAbove, float alpha, float S) {
        float circleRadius = armorAbove ? (6.8F * S) : (7.0F * S);
        float circleThickness = 1.8F * S;
        float circleCenterX = x + W - 11.5F * S;
        float circleCenterY = yAnim + H / 2F;

        if (armorAbove) {
            // Имя игрока по центру по вертикали
            float nameY = yAnim + (H - nameSize) / 2F;
            float maxNameW = (circleCenterX - circleRadius - 3.5F * S) - (x + contentStartX);
            nameFont.drawFadingText(name, x + contentStartX, nameY, maxNameW, ColorUtil.getColor(245, alpha), nameSize);
        } else {
            // Имя игрока сверху
            float nameY = yAnim + 3.0F * S;
            float maxNameW = (circleCenterX - circleRadius - 3.5F * S) - (x + contentStartX);
            nameFont.drawFadingText(name, x + contentStartX, nameY, maxNameW, ColorUtil.getColor(245, alpha), nameSize);

            // Ряд предметов под именем
            float itemsY = yAnim + 11.2F * S;
            float itemSize = 5.8F * S;
            float itemSpacing = itemSize + 1.2F * S;
            float curItemX = x + contentStartX;

            for (ItemStack stack : armorList) {
                renderSlotItem(eventDisplay, stack, curItemX, itemsY, itemSize, alpha, S);
                curItemX += itemSpacing;
            }
            for (ItemStack stack : heldList) {
                renderSlotItem(eventDisplay, stack, curItemX, itemsY, itemSize, alpha, S);
                curItemX += itemSpacing;
            }
        }

        // Круговой индикатор здоровья справа (с цифрой 15/20 по центру)
        float hpRatio = MathHelper.clamp(totalHp / maxBaseHp, 0F, 1F);
        animCircleHp.update();
        animCircleHp.run(hpRatio, 0.25F, Easings.QUAD_OUT, true);
        float circProgress = animCircleHp.get();

        int ringStart = ThemeColor.getMenuAccent1(alpha);
        int ringEnd = ThemeColor.getMenuAccent2(alpha);
        int bgRingColor = ColorUtil.getColor(35, 38, 48, (int) (200 * alpha));

        // Свечение вокруг кружочка
        if (circProgress > 0.01F) {
            RenderUtil.Render2D.glow(circleCenterX - circleRadius, circleCenterY - circleRadius,
                    circleRadius * 2F, circleRadius * 2F, ColorUtil.replAlpha(ringStart, 0.25F * alpha), circleRadius, 5 * S, 1);
        }

        // Рисуем кружок здоровья поверх фона в цвет темы
        RenderUtil.Render2D.roundedCircleProgress(eventDisplay.getDrawContext(),
                circleCenterX, circleCenterY, circleRadius, circleThickness, circProgress,
                bgRingColor, ringStart, ringEnd);

        // Белая цифра здоровья в центре кружочка
        Font circHpFont = Fonts.sf_bold;
        float circHpSize = 5.0F * S;
        circHpFont.drawCentered(hpText, circleCenterX, circleCenterY - circHpSize / 2F + 0.3F * S, circHpSize,
                ColorUtil.getColor(255, 255, 255, (int) (255 * alpha)));
    }

    private void renderSlotItem(EventDisplay eventDisplay, ItemStack stack, float x, float y, float size, float alpha, float S) {
        if (stack == null || stack.isEmpty() || alpha <= 0.01F) return;

        // 1. Отрисовка предмета
        drawItem(eventDisplay, stack, x, y, size, alpha);

        // 2. Линия прочности под предметом (ТОЛЬКО если предмет сломан / поврежден!)
        if (stack.isDamageable() && stack.isDamaged() && stack.getDamage() > 0) {
            float durPct = MathHelper.clamp(1.0F - (float) stack.getDamage() / (float) stack.getMaxDamage(), 0F, 1F);
            float barW = size;
            float barH = 1.0F * S;
            float barX = x;
            float barY = y + size + 0.8F * S;
            float barRad = barH / 2F;

            // Темная полоска подложки
            RenderUtil.Render2D.rect(barX, barY, barW, barH, ColorUtil.getColor(20, 20, 25, (int) (180 * alpha)), barRad);

            // Цвет заполнения: зеленый -> желтый -> красный
            int durColor;
            if (durPct > 0.5F) {
                durColor = ColorUtil.interpolateColor(ColorUtil.getColor(245, 195, 35), ColorUtil.getColor(52, 211, 100), (durPct - 0.5F) * 2F);
            } else {
                durColor = ColorUtil.interpolateColor(ColorUtil.getColor(239, 68, 68), ColorUtil.getColor(245, 195, 35), durPct * 2F);
            }
            float fillW = Math.max(barH, barW * durPct);
            RenderUtil.Render2D.rect(barX, barY, fillW, barH, ColorUtil.replAlpha(durColor, alpha), barRad);
        }

        // 3. Количество предметов (если больше 1, белым шрифтом)
        if (stack.getCount() > 1) {
            String countText = String.valueOf(stack.getCount());
            Font countFont = Fonts.sf_bold;
            float countSize = 4.2F * S;
            float countW = countFont.getWidth(countText, countSize);
            float countX = x + size - countW;
            float countY = y + size - countSize;
            countFont.draw(countText, countX, countY, countSize, ColorUtil.getColor(255, 255, 255, (int) (240 * alpha)));
        }
    }

    private void renderSettingsPanel(float mouseX, float mouseY, InterFace interFace, float S) {
        settingsAnim.update();
        settingsAnim.run(settingsOpen ? 1.0F : 0.0F, 0.2F, Easings.QUAD_OUT, true);

        float anim = settingsAnim.get();
        if (anim <= 0.005F) return;

        panelW = 84.0F * S;
        panelH = 47.0F * S;
        panelX = MathHelper.clamp(lastX + (lastW - panelW) / 2F, 4F * S, mc.getWindow().getScaledWidth() - panelW - 4F * S);

        if (lastY + lastH + panelH + 4F * S <= mc.getWindow().getScaledHeight()) {
            panelY = lastY + lastH + 3.0F * S;
        } else {
            panelY = Math.max(4F * S, lastY - panelH - 3.0F * S);
        }

        float radius = 4.5F * S;

        // Фоновая панель
        RenderUtil.Render2D.glow(panelX, panelY, panelW, panelH, ColorUtil.replAlpha(ColorUtil.getColor(0), 0.12F * anim), radius, 7, 1);
        RenderUtil.Blur.blur(panelX, panelY, panelW, panelH, anim, radius, ColorUtil.replAlpha(ColorUtil.background(), anim * 0.6F));
        RenderUtil.Render2D.rect(panelX, panelY, panelW, panelH, ColorUtil.getColor(18, 20, 24, anim * 0.85F), radius);

        // Заголовок
        Font titleFont = Fonts.sf_bold;
        titleFont.drawCentered("Настройки TargetHud", panelX + panelW / 2F, panelY + 3.5F * S, 4.6F * S, ThemeColor.getHudText(anim));
        RenderUtil.Render2D.rect(panelX + 5F * S, panelY + 10.5F * S, panelW - 10F * S, 0.5F, ThemeColor.getSeparatorColor(0.25F * anim));

        int clientColor = ThemeColor.getAccent();

        float btnH = 9.0F * S;
        float btnGap = 3.0F * S;
        float btnW = (panelW - 10F * S - btnGap) / 2F;
        float btn1X = panelX + 5F * S;
        float btn2X = btn1X + btnW + btnGap;

        // 1. Кнопки переключения режимов ("Полоска" / "Кружочек")
        String currentMode = interFace != null ? interFace.targetHudMode.getValue() : "Полоска";
        boolean isBar = "Полоска".equalsIgnoreCase(currentMode);
        float btnModeY = panelY + 12.0F * S;

        boolean hover1 = isHover(mouseX, mouseY, btn1X, btnModeY, btnW, btnH);
        renderModeButton("Полоска", btn1X, btnModeY, btnW, btnH, isBar, hover1, anim, clientColor, S);

        boolean hover2 = isHover(mouseX, mouseY, btn2X, btnModeY, btnW, btnH);
        renderModeButton("Кружочек", btn2X, btnModeY, btnW, btnH, !isBar, hover2, anim, clientColor, S);

        // 2. Кнопки позиции брони ("Сверху" / "Внутри")
        boolean isAbove = interFace == null || "Сверху".equalsIgnoreCase(interFace.targetHudArmorPos.getValue());
        float btnArmorY = panelY + 23.0F * S;

        boolean hoverAbove = isHover(mouseX, mouseY, btn1X, btnArmorY, btnW, btnH);
        renderModeButton("Сверху", btn1X, btnArmorY, btnW, btnH, isAbove, hoverAbove, anim, clientColor, S);

        boolean hoverInside = isHover(mouseX, mouseY, btn2X, btnArmorY, btnW, btnH);
        renderModeButton("Внутри", btn2X, btnArmorY, btnW, btnH, !isAbove, hoverInside, anim, clientColor, S);

        // 3. Ряд настроек: «Частицы»
        float partY = panelY + 34.5F * S;
        float partH = 8.0F * S;
        Font optFont = Fonts.sf_bold;
        optFont.draw("Частицы", panelX + 7F * S, partY + 1.8F * S, 4.3F * S, ThemeColor.getHudText(anim));

        boolean particlesEnabled = interFace != null && interFace.targetHudParticles.getValue();
        particleSwitchAnim.update();
        particleSwitchAnim.run(particlesEnabled ? 1.0F : 0.0F, 0.2F, Easings.QUAD_OUT, true);
        float swVal = particleSwitchAnim.get();

        float swW = 12.0F * S;
        float swH = 6.2F * S;
        float swX = panelX + panelW - 5.0F * S - swW - 1.0F * S;
        float swY = partY + (partH - swH) / 2F;
        float swRad = swH / 2F;

        int trackOff = ColorUtil.getColor(40, 42, 50, (int) (190 * anim));
        int trackOn = ColorUtil.replAlpha(clientColor, 0.85F * anim);
        int trackColor = ColorUtil.interpolateColor(trackOff, trackOn, swVal);
        RenderUtil.Render2D.rect(swX, swY, swW, swH, trackColor, swRad);

        float knobSize = 4.6F * S;
        float knobPad = 0.8F * S;
        float knobMinX = swX + knobPad;
        float knobMaxX = swX + swW - knobSize - knobPad;
        float knobX = knobMinX + (knobMaxX - knobMinX) * swVal;
        float knobY = swY + knobPad;
        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, ColorUtil.getColor(255, 255, 255, (int) (255 * anim)), knobSize / 2F);
    }

    private void renderModeButton(String text, float x, float y, float w, float h, boolean active, boolean hovered, float anim, int clientColor, float S) {
        float rad = 2.6F * S;
        Font font = Fonts.sf_bold;
        float fontSize = 4.2F * S;
        float textY = y + (h - fontSize) / 2F;

        if (active) {
            RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.replAlpha(clientColor, 0.2F * anim), rad, 4 * S, 1);
            RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.replAlpha(clientColor, 0.88F * anim), rad);

            int textColor = getContrastTextColor(clientColor);
            font.drawCentered(text, x + w / 2F, textY, fontSize, ColorUtil.replAlpha(textColor, anim));
        } else {
            int bg = hovered ? ColorUtil.getColor(40, 42, 50, (int) (190 * anim)) : ColorUtil.getColor(26, 27, 34, (int) (170 * anim));
            RenderUtil.Render2D.rect(x, y, w, h, bg, rad);
            RenderUtil.Render2D.outline(x, y, w, h, 0.5F, ColorUtil.getColor(255, 0.05F * anim), rad);

            int textColor = hovered ? ColorUtil.getColor(220, 225, 235, (int) (240 * anim)) : ColorUtil.getColor(160, 165, 175, (int) (200 * anim));
            font.drawCentered(text, x + w / 2F, textY, fontSize, textColor);
        }
    }

    private int getContrastTextColor(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        double luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
        return luminance > 0.6 ? 0xFF141418 : 0xFFFFFFFF;
    }

    private boolean isHover(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    private List<ItemStack> getArmorStacks(LivingEntity entity, boolean isChat) {
        List<ItemStack> list = new ArrayList<>();
        EquipmentSlot[] slots = new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };

        boolean allEmpty = true;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = entity.getEquippedStack(slot);
            if (stack != null && !stack.isEmpty()) {
                allEmpty = false;
                break;
            }
        }

        if (allEmpty && isChat) {
            list.add(new ItemStack(Items.NETHERITE_HELMET));
            list.add(new ItemStack(Items.NETHERITE_CHESTPLATE));
            list.add(new ItemStack(Items.NETHERITE_LEGGINGS));
            list.add(new ItemStack(Items.NETHERITE_BOOTS));
            return list;
        }

        for (EquipmentSlot slot : slots) {
            ItemStack stack = entity.getEquippedStack(slot);
            if (stack != null && !stack.isEmpty()) {
                list.add(stack);
            }
        }
        return list;
    }

    private List<ItemStack> getHeldStacks(LivingEntity entity, boolean isChat) {
        List<ItemStack> list = new ArrayList<>();

        boolean allArmorEmpty = true;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = entity.getEquippedStack(slot);
            if (stack != null && !stack.isEmpty()) {
                allArmorEmpty = false;
                break;
            }
        }

        if (allArmorEmpty && isChat) {
            ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
            totem.setCount(16);
            list.add(totem);
            list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
            return list;
        }

        ItemStack main = entity.getMainHandStack();
        ItemStack off = entity.getOffHandStack();
        if (main != null && !main.isEmpty()) list.add(main);
        if (off != null && !off.isEmpty()) list.add(off);

        if (list.isEmpty() && isChat) {
            ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
            totem.setCount(16);
            list.add(totem);
            list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        }
        return list;
    }

    private void renderBackground(float x, float y, float w, float h, float alpha, float hudAlpha, float radius) {
        RenderUtil.Render2D.glow(x, y, w, h - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha * 0.12F), radius, 7, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, radius, ColorUtil.replAlpha(ColorUtil.background(), alpha * hudAlpha * 0.6F));
        RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(18, 20, 24, alpha * 0.85F), radius);
    }

    private void drawItem(EventDisplay eventDisplay, ItemStack stack, float x, float y, float size, float alpha) {
        if (stack == null || stack.isEmpty() || alpha <= 0.01F) return;
        float centerX = x + size / 2F;
        float centerY = y + size / 2F;
        if (ItemRender.needsContextRender(stack)) {
            ItemRender.drawItemCenteredNoOverlay(eventDisplay.getDrawContext(), stack, centerX, centerY, size, alpha);
        } else {
            ItemRender.drawItemCentered(stack, centerX, centerY, size / 16F, alpha);
        }
    }

    private void drawFace(LivingEntity lastTarget, float lastTickDelta, float x, float y, float size, float radius, float alpha) {
        try {
            EntityRenderer<? super LivingEntity, ?> baseRenderer = mc.getEntityRenderDispatcher().getRenderer(lastTarget);
            if (!(baseRenderer instanceof LivingEntityRenderer<?, ?, ?>)) return;

            LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?> renderer =
                    (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>) baseRenderer;

            LivingEntityRenderState state = renderer.getAndUpdateRenderState(lastTarget, lastTickDelta);
            Identifier textureLocation = renderer.getTexture(state);

            float hurtPercent = lastTarget.hurtTime > 0 ? lastTarget.hurtTime / 10.0f : 0.0f;
            int r = 255;
            int g = (int) (255 * (1.0f - hurtPercent));
            int b = (int) (255 * (1.0f - hurtPercent));
            int color = new Color(r, g, b, (int) (255 * alpha)).getRGB();

            RenderUtil.Render2D.rect(x, y, size, size, ColorUtil.getColor(25, 25, 30, (int) (180 * alpha)), radius);

            RenderUtil.Images.texture(textureLocation, x, y, size, size,
                    8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f, color, 0f, radius);

            RenderUtil.Images.texture(textureLocation, x, y, size, size,
                    40f / 64f, 8f / 64f, 48f / 64f, 16f / 64f, color, 0f, radius);

            RenderUtil.Render2D.outline(x, y, size, size, 0.5F, ColorUtil.getColor(255, 0.08F * alpha), radius);
        } catch (Exception ignored) {
        }
    }

    private float getHealth(LivingEntity entity) {
        float hp = entity.getHealth() + entity.getAbsorptionAmount();
        if (entity instanceof PlayerEntity player && mc.world != null) {
            ScoreboardObjective scoreBoard = mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
            if (scoreBoard != null) {
                MutableText text = ReadableScoreboardScore.getFormattedScore(
                        mc.world.getScoreboard().getScore(player, scoreBoard),
                        scoreBoard.getNumberFormatOr(StyledNumberFormat.EMPTY)
                );
                try {
                    hp = Float.parseFloat(ColorUtil.removeFormatting(text.getString()));
                } catch (Exception ignored) {
                }
            }
        }
        return MathHelper.clamp(hp, 0, Math.max(entity.getMaxHealth() + entity.getAbsorptionAmount(), hp));
    }

    private void updateAndRenderParticles(float x, float y, float w, float h, float alpha, float S) {
        long now = System.currentTimeMillis();
        if (now - lastParticleSpawn > 180 && particles.size() < 10 && alpha > 0.4F) {
            lastParticleSpawn = now;
            float px, py;
            double side = Math.random();
            if (side < 0.35) {
                px = x + (float) Math.random() * (24F * S) - 2F * S;
                py = y + (float) Math.random() * h;
            } else if (side < 0.7) {
                px = x + (float) Math.random() * w;
                py = y + h - (float) Math.random() * (6F * S);
            } else {
                px = x + (float) Math.random() * w;
                py = y + (float) Math.random() * (8F * S) - 2F * S;
            }

            float vx = (float) (Math.random() - 0.5) * 0.3F * S;
            float vy = -0.12F * S - (float) Math.random() * 0.2F * S;
            float size = (1.2F + (float) Math.random() * 1.0F) * S;
            int maxLife = 25 + (int) (Math.random() * 20);

            int clientColor = ColorUtil.client();
            int[] colors = new int[]{
                    ColorUtil.replAlpha(clientColor, 1.0F),
                    ColorUtil.overCol(clientColor, ColorUtil.getColor(255), 0.4F),
                    ColorUtil.getColor(255, 255, 255)
            };
            int col = colors[(int) (Math.random() * colors.length)];

            particles.add(new TargetParticle(px, py, vx, vy, size, maxLife, col));
        }

        Iterator<TargetParticle> it = particles.iterator();
        while (it.hasNext()) {
            TargetParticle p = it.next();
            if (!p.update()) {
                it.remove();
            } else {
                p.render(alpha);
            }
        }
    }

    private static class TargetParticle {
        float x, y;
        float vx, vy;
        float size;
        float alpha;
        int maxLife;
        int life;
        int color;

        TargetParticle(float x, float y, float vx, float vy, float size, int maxLife, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.maxLife = maxLife;
            this.life = 0;
            this.color = color;
        }

        boolean update() {
            x += vx;
            y += vy;
            life++;
            float progress = (float) life / maxLife;
            if (progress < 0.25F) {
                alpha = progress / 0.25F;
            } else {
                alpha = 1.0F - (progress - 0.25F) / 0.75F;
            }
            return life < maxLife;
        }

        void render(float globalAlpha) {
            float a = alpha * globalAlpha;
            if (a <= 0.01F) return;
            int c = ColorUtil.replAlpha(color, a);
            int cGlow = ColorUtil.replAlpha(color, a * 0.4F);
            RenderUtil.Render2D.glow(x - size, y - size, size * 2F, size * 2F, cGlow, size, 4, 1);
            RenderUtil.Render2D.rect(x - size / 2F, y - size / 2F, size, size, c, size / 2F);
        }
    }
}
