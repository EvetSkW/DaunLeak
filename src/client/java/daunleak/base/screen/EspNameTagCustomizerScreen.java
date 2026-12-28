package daunleak.base.screen;

import com.mojang.authlib.GameProfile;
import daunleak.base.Client;
import daunleak.base.module.api.settings.Setting;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.render.NameTag;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;
import daunleak.base.utils.math.InputCodes;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class EspNameTagCustomizerScreen extends Screen {

    private final Screen parent;
    private final Animation openAnim = new Animation();

    private static final String[] TABS = {"Игроки", "Боксы", "Мобы", "Предметы", "Все"};
    private int activeTab = 0;

    private RemotePlayer dummyPlayer;
    private float playerYaw = 0f;
    private boolean draggingPlayer = false;
    private float lastDragMouseX = 0f;

    private static final UUID PREVIEW_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private SliderSetting draggingSlider = null;
    private float sliderTrackX = 0f;
    private float sliderTrackW = 0f;

    public EspNameTagCustomizerScreen(Screen parent) {
        super(Component.literal("NameTag Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        openAnim.run(1, 0.25f, Easings.SINE_OUT);
        GuiSounds.open();
        createDummy();
    }

    private void createDummy() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        try {
            dummyPlayer = new RemotePlayer(mc.level, new GameProfile(PREVIEW_UUID, "Preview"));
            dummyPlayer.setHealth(20f);
            syncDummyEquipment();
        } catch (Exception ignored) {}
    }

    private void syncDummyEquipment() {
        if (dummyPlayer == null) return;
        NameTag nameTag = NameTag.get();
        boolean hasArmor = nameTag != null && nameTag.armor.getValue();
        boolean hasHands = nameTag != null && nameTag.handItems.getValue();

        if (hasArmor) {
            dummyPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            dummyPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            dummyPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            dummyPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        } else {
            dummyPlayer.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            dummyPlayer.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            dummyPlayer.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            dummyPlayer.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        }

        if (hasHands) {
            dummyPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
            dummyPlayer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        } else {
            dummyPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            dummyPlayer.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {

    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        openAnim.update();
        float alpha = (float) openAnim.get();
        if (alpha <= 0.001f) return;

        RenderUtil.Blur.blur(0, 0, width, height, alpha, 0, ColorUtil.getColor(0, 0));

        float scale = MenuScreen.S;
        float totalW = 510f * scale;
        float totalH = 280f * scale;
        float startX = (width - totalW) / 2f;
        float startY = (height - totalH) / 2f;

        float leftW = 310f * scale;
        float rightW = 185f * scale;
        float gap = 15f * scale;

        float leftX = startX;
        float rightX = startX + leftW + gap;

        Render2D.beginOverlay();
        try {
            syncDummyEquipment();

            renderLeftPanel(context, leftX, startY, leftW, totalH, mouseX, mouseY, scale, alpha);

            renderRightPreview(context, rightX, startY, rightW, totalH, mouseX, mouseY, scale, alpha);
            Draw.flush();
        } finally {
            Render2D.endOverlay();
        }

        super.extractRenderState(context, mouseX, mouseY, delta);
    }

    private void renderLeftPanel(GuiGraphicsExtractor context, float x, float y, float w, float h,
                                 int mouseX, int mouseY, float scale, float alpha) {
        float rad = 10f * scale;
        int panelBg = ThemeColor.getHudBg(0.85f * alpha);

        RenderUtil.Render2D.glow(x, y, w, h, ThemeColor.getHudOutline(0.18f * alpha), rad, 14, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, rad, panelBg);
        RenderUtil.Render2D.rect(x, y, w, h, panelBg, rad);
        RenderUtil.Render2D.outline(x, y, w, h, 0.7f * scale, ThemeColor.getHudOutline(alpha * 0.35f), rad);

        float closeBtnX = x + w - 16f * scale;
        float closeBtnY = y + 8f * scale;
        boolean closeHover = MathUtil.isHovered((float) mouseX, (float) mouseY, closeBtnX - 3f * scale, closeBtnY - 3f * scale, 12f * scale, 12f * scale);
        Fonts.sf_bold.draw("×", closeBtnX, closeBtnY, 8f * scale, closeHover ? 0xFFFF5555 : ThemeColor.getHudText(alpha * 0.7f));

        Fonts.sf_bold.draw("Настройки Name Tag", x + 12f * scale, y + 8f * scale, 7.5f * scale, 0xFFFFFFFF);

        float tabY = y + 24f * scale;
        float tabX = x + 12f * scale;
        for (int i = 0; i < TABS.length; i++) {
            String tabName = TABS[i];
            float tabW = Fonts.sf_medium.getWidth(tabName, 5.8f * scale) + 10f * scale;
            float tabH = 13f * scale;
            boolean isSelected = (activeTab == i);
            boolean isHover = MathUtil.isHovered((float) mouseX, (float) mouseY, tabX, tabY, tabW, tabH);

            if (isSelected) {
                RenderUtil.Render2D.rect(tabX, tabY, tabW, tabH, ThemeColor.getAccent(0.35f * alpha), 4f * scale);
                RenderUtil.Render2D.outline(tabX, tabY, tabW, tabH, 0.5f * scale, ThemeColor.getAccent(alpha), 4f * scale);
            }
            int textColor = isSelected ? 0xFFFFFFFF : (isHover ? ThemeColor.getHudText(alpha * 0.9f) : ThemeColor.getHudText(alpha * 0.6f));
            Fonts.sf_medium.draw(tabName, tabX + 5f * scale, tabY + 3.2f * scale, 5.8f * scale, textColor);

            tabX += tabW + 4f * scale;
        }

        NameTag nameTag = NameTag.get();
        if (nameTag == null) return;

        float contentStartY = tabY + 20f * scale;
        float col1X = x + 12f * scale;
        float col2X = x + 160f * scale;
        float colW = 138f * scale;

        float currY1 = contentStartY;
        float currY2 = contentStartY;
        int col = 0;

        List<Setting<?>> settings = nameTag.getSettings();
        for (Setting<?> s : settings) {
            if (s.getVisible() != null && !s.getVisible().get()) continue;

            if (activeTab == 0 && (s == nameTag.mobs || s == nameTag.items || s == nameTag.animals || s == nameTag.show3DBox || s == nameTag.show2DBoxes || s == nameTag.boxFilled || s == nameTag.boxFillMode || s == nameTag.boxType2D)) continue;
            if (activeTab == 1 && (s != nameTag.show3DBox && s != nameTag.boxFilled && s != nameTag.boxFillMode && s != nameTag.show2DBoxes && s != nameTag.boxType2D && s != nameTag.showHealthBar)) continue;
            if (activeTab == 2 && (s != nameTag.mobs && s != nameTag.animals)) continue;
            if (activeTab == 3 && s != nameTag.items) continue;

            float curX = (col == 0) ? col1X : col2X;
            float curY = (col == 0) ? currY1 : currY2;

            if (s instanceof BooleanSetting bool) {
                renderSwitch(curX, curY, colW, bool.getName(), bool.getValue(), scale, alpha, mouseX, mouseY);
                if (col == 0) currY1 += 18f * scale; else currY2 += 18f * scale;
            } else if (s instanceof SliderSetting slider) {
                renderSlider(curX, curY, colW, slider.getName(), slider.getValue(), slider.min, slider.max, slider.getName().contains("Прозрачность") ? "%.0f" : "%.2f", scale, alpha, mouseX, mouseY);
                if (col == 0) currY1 += 22f * scale; else currY2 += 22f * scale;
            } else if (s instanceof ModeSetting mode) {
                float hMode = renderModeChips(curX, curY, colW, mode, scale, alpha, mouseX, mouseY);
                if (col == 0) currY1 += hMode; else currY2 += hMode;
            }

            col = (col == 0) ? 1 : 0;
        }
    }

    private float renderModeChips(float x, float y, float w, ModeSetting mode, float scale, float alpha, int mouseX, int mouseY) {
        Fonts.gt_regular.draw(mode.getName(), x, y + 1.5f * scale, 5.5f * scale, ThemeColor.getHudText(alpha * 0.9f));
        float chipsY = y + 10f * scale;
        float chipX = x;
        float chipH = 11.5f * scale;

        if (mode.values != null) {
            for (String val : mode.values) {
                float textW = Fonts.gt_regular.getWidth(val, 5.5f * scale);
                float chipW = textW + 10f * scale;

                if (chipX + chipW > x + w && chipX > x) {
                    chipX = x;
                    chipsY += chipH + 3f * scale;
                }

                boolean isSelected = val.equalsIgnoreCase(mode.getValue());
                boolean isHover = MathUtil.isHovered((float) mouseX, (float) mouseY, chipX, chipsY, chipW, chipH);

                if (isSelected) {
                    RenderUtil.Render2D.rect(chipX, chipsY, chipW, chipH, ThemeColor.getAccent(alpha), 3f * scale);
                    Fonts.sf_bold.draw(val, chipX + 5f * scale, chipsY + 2.8f * scale, 5.5f * scale, 0xFFFFFFFF);
                } else {
                    if (isHover) {
                        RenderUtil.Render2D.rect(chipX, chipsY, chipW, chipH, ColorUtil.getColor(255, 255, 255, (int)(25 * alpha)), 3f * scale);
                    }
                    Fonts.gt_regular.draw(val, chipX + 5f * scale, chipsY + 2.8f * scale, 5.5f * scale, isHover ? 0xFFFFFFFF : ThemeColor.getHudText(alpha * 0.75F));
                }

                chipX += chipW + 4f * scale;
            }
            chipsY += chipH + 3f * scale;
        }
        return chipsY - y;
    }

    private void renderSwitch(float x, float y, float w, String label, boolean state,
                              float scale, float alpha, int mouseX, int mouseY) {
        float h = 14f * scale;
        boolean hover = MathUtil.isHovered((float) mouseX, (float) mouseY, x, y, w, h);

        int textColor = hover ? 0xFFFFFFFF : ThemeColor.getHudText(alpha * 0.9f);
        Fonts.gt_regular.draw(label, x, y + 3f * scale, 5.5f * scale, textColor);

        float switchW = 15f * scale;
        float switchH = 8f * scale;
        float switchX = x + w - switchW;
        float switchY = y + 3f * scale;
        float pillRad = switchH / 2f;

        int switchBg = state ? ThemeColor.getAccent(alpha) : ColorUtil.getColor(255, 255, 255, (int) (40 * alpha));
        RenderUtil.Render2D.rect(switchX, switchY, switchW, switchH, switchBg, pillRad);

        float dotSize = 6f * scale;
        float dotX = state ? (switchX + switchW - dotSize - 1f * scale) : (switchX + 1f * scale);
        float dotY = switchY + 1f * scale;
        RenderUtil.Render2D.rect(dotX, dotY, dotSize, dotSize, 0xFFFFFFFF, dotSize / 2f);
    }

    private void renderSlider(float x, float y, float w, String label, float val, float min, float max,
                              String format, float scale, float alpha, int mouseX, int mouseY) {
        int textColor = ThemeColor.getHudText(alpha * 0.9f);
        Fonts.gt_regular.draw(label, x, y + 1.5f * scale, 5.5f * scale, textColor);

        String valStr = String.format(format, val);
        float valW = Fonts.gt_regular.getWidth(valStr, 5.5f * scale);
        Fonts.gt_regular.draw(valStr, x + w - valW, y + 1.5f * scale, 5.5f * scale, ThemeColor.getAccent(alpha));

        float barX = x;
        float barY = y + 10f * scale;
        float barW = w;
        float barH = 2.5f * scale;

        RenderUtil.Render2D.rect(barX, barY, barW, barH, ColorUtil.getColor(255, 255, 255, (int) (35 * alpha)), 1.5f * scale);

        float pct = Mth.clamp((val - min) / (max - min), 0f, 1f);
        float filledW = barW * pct;
        if (filledW > 0) {
            RenderUtil.Render2D.rect(barX, barY, filledW, barH, ThemeColor.getAccent(alpha), 1.5f * scale);
        }

        float knobSize = 5.5f * scale;
        float knobX = barX + filledW - knobSize / 2f;
        float knobY = barY + barH / 2f - knobSize / 2f;
        RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, 0xFFFFFFFF, knobSize / 2f);
    }

    private void renderRightPreview(GuiGraphicsExtractor context, float x, float y, float w, float h,
                                    int mouseX, int mouseY, float scale, float alpha) {
        float rad = 10f * scale;
        int panelBg = ThemeColor.getHudBg(0.85f * alpha);

        RenderUtil.Render2D.glow(x, y, w, h, ThemeColor.getHudOutline(0.18f * alpha), rad, 14, 1);
        RenderUtil.Blur.blur(x, y, w, h, alpha, rad, panelBg);
        RenderUtil.Render2D.rect(x, y, w, h, panelBg, rad);
        RenderUtil.Render2D.outline(x, y, w, h, 0.7f * scale, ThemeColor.getHudOutline(alpha * 0.35f), rad);

        NameTag nameTag = NameTag.get();
        boolean showArmor = nameTag != null && nameTag.armor.getValue();
        boolean showPlayer = nameTag != null && nameTag.player.getValue();
        float bgAlphaVal = (nameTag != null) ? (nameTag.bgAlpha.getValue() / 255f) : 0.6f;
        float tagScale = (nameTag != null) ? nameTag.size.getValue() : 1.0f;
        boolean hasHurtTint = nameTag != null && nameTag.hurtTint.getValue();
        boolean hasHealthBar = nameTag != null && nameTag.showHealthBar.getValue();

        float previewCenterX = x + w / 2f;

        float playerEntityY = y + h - 25f * scale;
        float playerSize = 75f * scale;

        float boxW = 44f * scale;
        float boxH = 138f * scale;
        float boxX = previewCenterX - boxW / 2f;
        float boxY = playerEntityY - boxH - 2f * scale;

        float tagY = boxY - 14f * scale;

        if (showArmor) {
            ItemStack[] armorItems = new ItemStack[]{
                    new ItemStack(Items.NETHERITE_SWORD),
                    new ItemStack(Items.TOTEM_OF_UNDYING),
                    new ItemStack(Items.NETHERITE_HELMET),
                    new ItemStack(Items.NETHERITE_CHESTPLATE),
                    new ItemStack(Items.NETHERITE_LEGGINGS),
                    new ItemStack(Items.NETHERITE_BOOTS)
            };

            float itemSize = 11.5f * scale;
            float gap = 1.0f * scale;
            float totalArmorW = armorItems.length * itemSize + (armorItems.length - 1) * gap;
            float startArmorX = previewCenterX - totalArmorW / 2f;
            float armY = tagY - itemSize - 2.5f * scale;

            for (int i = 0; i < armorItems.length; i++) {
                float itemX = startArmorX + i * (itemSize + gap);
                ItemStack stack = armorItems[i];
                int slotBg = (stack.getItem() == Items.TOTEM_OF_UNDYING)
                        ? ColorUtil.getColor(125, 25, 25, (int) (190 * alpha))
                        : ColorUtil.getColor(46, 184, 60, (int) (190 * alpha));

                RenderUtil.Render2D.rect(itemX, armY, itemSize, itemSize, slotBg, 1.0f * scale);
                ItemRender.drawItemWithOverlay(context, stack, itemX + itemSize / 2f, armY + itemSize / 2f, itemSize * 0.85f, alpha);
            }
        }

        if (showPlayer) {
            String donateStr = "[VIP]";
            String nameStr = "Preview";
            String hpOpen = "[";
            String hpStr = "20";
            String hpClose = "]";

            float fontSize = 6.0f * scale * tagScale;
            float spaceW = Fonts.gt_regular.getWidth(" ", fontSize);
            float donateW = Fonts.gt_regular.getWidth(donateStr, fontSize);
            float nameW = Fonts.gt_regular.getWidth(nameStr, fontSize);
            float hpOpenW = Fonts.gt_regular.getWidth(hpOpen, fontSize);
            float hpW = Fonts.gt_regular.getWidth(hpStr, fontSize);
            float hpCloseW = Fonts.gt_regular.getWidth(hpClose, fontSize);
            float hpTotalW = hpOpenW + hpW + hpCloseW;

            float totalContentWidth = donateW + spaceW + nameW + spaceW + hpTotalW;

            float paddingX = 3.5f * scale * tagScale;
            float tagW = totalContentWidth + paddingX * 2.0f;
            float tagH = 11.5f * scale * tagScale;
            float tagX = previewCenterX - tagW / 2f;

            int plateBg = hasHurtTint
                    ? ColorUtil.getColor(120, 20, 20, (int) (200 * bgAlphaVal * alpha))
                    : ColorUtil.getColor(18, 18, 20, (int) (200 * bgAlphaVal * alpha));

            RenderUtil.Render2D.rect(tagX, tagY, tagW, tagH, plateBg, 2.0f * scale);

            float drawX = tagX + paddingX;
            float textY = tagY + (tagH - Fonts.gt_regular.getHeight(fontSize)) * 0.5f - 0.2f * scale;

            Fonts.gt_regular.draw(donateStr, drawX, textY, fontSize, ColorUtil.getColor(220, 60, 60, (int) (255 * alpha)));
            drawX += donateW + spaceW;
            Fonts.gt_regular.draw(nameStr, drawX, textY, fontSize, ColorUtil.getColor(255, 255, 255, (int) (255 * alpha)));
            drawX += nameW + spaceW;

            Fonts.gt_regular.draw(hpOpen, drawX, textY, fontSize, ColorUtil.getColor(170, 170, 170, (int) (255 * alpha)));
            drawX += hpOpenW;
            Fonts.gt_regular.draw(hpStr, drawX, textY, fontSize, ColorUtil.getColor(50, 220, 70, (int) (255 * alpha)));
            drawX += hpW;
            Fonts.gt_regular.draw(hpClose, drawX, textY, fontSize, ColorUtil.getColor(170, 170, 170, (int) (255 * alpha)));
        }

        boolean show3d = nameTag != null && nameTag.show3DBox.getValue();
        boolean show2d = nameTag != null && nameTag.show2DBoxes.getValue();
        boolean filled = nameTag != null && nameTag.boxFilled.getValue();

        if (show3d || show2d) {
            if (filled) {
                RenderUtil.Render2D.rect(boxX, boxY, boxW, boxH, ThemeColor.getAccent(0.18f * alpha), 3f * scale);
            }
            if (show2d && nameTag.boxType2D.getValue().equalsIgnoreCase("Углы")) {
                float lenX = boxW * 0.25f;
                float lenY = boxH * 0.2f;
                float t = 1.0f * scale;
                int col = ThemeColor.getAccent(alpha);

                RenderUtil.Render2D.rect(boxX, boxY, lenX, t, col);
                RenderUtil.Render2D.rect(boxX, boxY, t, lenY, col);

                RenderUtil.Render2D.rect(boxX + boxW - lenX, boxY, lenX, t, col);
                RenderUtil.Render2D.rect(boxX + boxW - t, boxY, t, lenY, col);

                RenderUtil.Render2D.rect(boxX, boxY + boxH - t, lenX, t, col);
                RenderUtil.Render2D.rect(boxX, boxY + boxH - lenY, t, lenY, col);

                RenderUtil.Render2D.rect(boxX + boxW - lenX, boxY + boxH - t, lenX, t, col);
                RenderUtil.Render2D.rect(boxX + boxW - t, boxY + boxH - lenY, t, lenY, col);
            } else {
                RenderUtil.Render2D.outline(boxX, boxY, boxW, boxH, 0.8f * scale, ThemeColor.getAccent(alpha), 3f * scale);
            }
        }

        if (hasHealthBar) {
            float barX = boxX - 4.5f * scale;
            float barY = boxY;
            float barH = boxH;
            float barW = 2.0f * scale;
            RenderUtil.Render2D.rect(barX - 0.5f, barY - 0.5f, barW + 1f, barH + 1f, ColorUtil.getColor(0, 0, 0, (int) (180 * alpha)), 1.5f * scale);
            RenderUtil.Render2D.rect(barX, barY, barW, barH, 0xFF00FF44, 1f * scale);
        }

        draw3DPlayerModel(context, (int) previewCenterX, (int) playerEntityY, (int) playerSize, mouseX, mouseY);
    }

    private void draw3DPlayerModel(GuiGraphicsExtractor context, int x, int y, int size, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        LivingEntity entityToDraw = (dummyPlayer != null) ? dummyPlayer : mc.player;
        try {
            int x1 = x - size / 2;
            int y1 = y - size * 2;
            int x2 = x + size / 2;
            int y2 = y;
            InventoryScreen.extractEntityInInventoryFollowsMouse(context, x1, y1, x2, y2, size, 0.0625f, (float) mouseX, (float) mouseY, entityToDraw);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean bl) {
        double mouseX = click.x();
        double mouseY = click.y();

        float scale = MenuScreen.S;
        float totalW = 510f * scale;
        float totalH = 280f * scale;
        float startX = (width - totalW) / 2f;
        float startY = (height - totalH) / 2f;

        float leftW = 310f * scale;
        float rightW = 185f * scale;
        float gap = 15f * scale;
        float leftX = startX;
        float rightX = startX + leftW + gap;

        float closeBtnX = leftX + leftW - 16f * scale;
        float closeBtnY = startY + 8f * scale;
        if (MathUtil.isHovered((float) mouseX, (float) mouseY, closeBtnX - 3f * scale, closeBtnY - 3f * scale, 12f * scale, 12f * scale)) {
            onClose();
            GuiSounds.button();
            return true;
        }

        float tabY = startY + 24f * scale;
        float tabX = leftX + 12f * scale;
        for (int i = 0; i < TABS.length; i++) {
            String tabName = TABS[i];
            float tabW = Fonts.sf_medium.getWidth(tabName, 5.8f * scale) + 10f * scale;
            float tabH = 13f * scale;
            if (MathUtil.isHovered((float) mouseX, (float) mouseY, tabX, tabY, tabW, tabH)) {
                activeTab = i;
                GuiSounds.button();
                return true;
            }
            tabX += tabW + 4f * scale;
        }

        NameTag nameTag = NameTag.get();
        if (nameTag != null) {
            float contentStartY = tabY + 20f * scale;
            float col1X = leftX + 12f * scale;
            float col2X = leftX + 160f * scale;
            float colW = 138f * scale;

            float currY1 = contentStartY;
            float currY2 = contentStartY;
            int col = 0;

            for (Setting<?> s : nameTag.getSettings()) {
                if (s.getVisible() != null && !s.getVisible().get()) continue;
                if (activeTab == 0 && (s == nameTag.mobs || s == nameTag.items || s == nameTag.animals || s == nameTag.show3DBox || s == nameTag.show2DBoxes || s == nameTag.boxFilled || s == nameTag.boxFillMode || s == nameTag.boxType2D)) continue;
                if (activeTab == 1 && (s != nameTag.show3DBox && s != nameTag.boxFilled && s != nameTag.boxFillMode && s != nameTag.show2DBoxes && s != nameTag.boxType2D && s != nameTag.showHealthBar)) continue;
                if (activeTab == 2 && (s != nameTag.mobs && s != nameTag.animals)) continue;
                if (activeTab == 3 && s != nameTag.items) continue;

                float curX = (col == 0) ? col1X : col2X;
                float curY = (col == 0) ? currY1 : currY2;

                if (s instanceof BooleanSetting bool) {
                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, curX, curY, colW, 14f * scale)) {
                        bool.set(!bool.getValue());
                        syncDummyEquipment();
                        GuiSounds.toggle(bool.getValue());
                        return true;
                    }
                    if (col == 0) currY1 += 18f * scale; else currY2 += 18f * scale;
                } else if (s instanceof SliderSetting slider) {
                    if (MathUtil.isHovered((float) mouseX, (float) mouseY, curX, curY, colW, 18f * scale)) {
                        draggingSlider = slider;
                        sliderTrackX = curX;
                        sliderTrackW = colW;
                        updateSlider(mouseX, curX, colW, slider);
                        GuiSounds.sliderGrab();
                        return true;
                    }
                    if (col == 0) currY1 += 22f * scale; else currY2 += 22f * scale;
                } else if (s instanceof ModeSetting mode) {
                    if (mode.values != null) {
                        float chipsY = curY + 10f * scale;
                        float chipX = curX;
                        float chipH = 11.5f * scale;

                        for (String val : mode.values) {
                            float textW = Fonts.gt_regular.getWidth(val, 5.5f * scale);
                            float chipW = textW + 10f * scale;
                            if (chipX + chipW > curX + colW && chipX > curX) {
                                chipX = curX;
                                chipsY += chipH + 3f * scale;
                            }
                            if (MathUtil.isHovered((float) mouseX, (float) mouseY, chipX, chipsY, chipW, chipH)) {
                                mode.set(val);
                                syncDummyEquipment();
                                GuiSounds.button();
                                return true;
                            }
                            chipX += chipW + 4f * scale;
                        }
                    }
                    float hMode = renderModeChips(curX, curY, colW, mode, scale, 1f, (int) mouseX, (int) mouseY);
                    if (col == 0) currY1 += hMode; else currY2 += hMode;
                }

                col = (col == 0) ? 1 : 0;
            }
        }

        if (MathUtil.isHovered((float) mouseX, (float) mouseY, rightX, startY, rightW, totalH)) {
            draggingPlayer = true;
            lastDragMouseX = (float) mouseX;
            return true;
        }

        return super.mouseClicked(click, bl);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (draggingSlider != null) {
            draggingSlider = null;
            GuiSounds.sliderRelease();
        }
        draggingPlayer = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        double mouseX = click.x();

        if (draggingSlider != null) {
            updateSlider(mouseX, sliderTrackX, sliderTrackW, draggingSlider);
            return true;
        }
        if (draggingPlayer && dummyPlayer != null) {
            playerYaw += (float) deltaX * 1.5f;
            dummyPlayer.setYRot(playerYaw);
            dummyPlayer.setYBodyRot(playerYaw);
            dummyPlayer.setYHeadRot(playerYaw);
            return true;
        }

        return super.mouseDragged(click, deltaX, deltaY);
    }

    private void updateSlider(double mouseX, float barX, float barW, SliderSetting slider) {
        float pct = Mth.clamp((float) (mouseX - barX) / barW, 0f, 1f);
        float range = slider.max - slider.min;
        float val = slider.min + pct * range;
        float step = slider.increment;
        if (step > 0) {
            val = Math.round(val / step) * step;
        }
        slider.set(Mth.clamp(val, slider.min, slider.max));
        GuiSounds.sliderTick(pct);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (input.key() == InputCodes.KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
