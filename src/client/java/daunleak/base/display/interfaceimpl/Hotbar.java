package daunleak.base.display.interfaceimpl;

import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

public class Hotbar implements IMinecraft {

    private final Animation selectedSlotAnim = new Animation();
    private final Animation offhandAnim = new Animation();
    private boolean initialized = false;

    public boolean onMouseClick(MousePressEvent event) {
        return false;
    }

    private void renderHotbarBackground(float x, float y, float w, float h, float totalAlpha, float blurStrength, float radius, float S) {
        int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalAlpha);
        RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.getColor(0, 0.18F * totalAlpha), radius, 12, 1);
        if (blurStrength > 0.01F) {
            RenderUtil.Blur.blur(x, y, w, h, blurStrength, radius, cardBg);
        }
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, radius);
        RenderUtil.Render2D.outline(x, y, w, h, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalAlpha), radius);
    }

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null || mc.world == null) return;

        // Исходный оригинальный масштаб хотбара
        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        float blurStrength = interFace.hotbarBlurValue;
        float alphaValue = interFace.hotbarAlphaValue;

        float SLOT_SIZE = 19.0F * S;
        float SLOT_GAP = 2.0F * S;
        float PAD_X = 3.0F * S;
        float PAD_Y = 3.0F * S;
        float RADIUS = 5.0F * S;
        float SLOT_RADIUS = 3.5F * S;

        float HOTBAR_W = PAD_X * 2.0F + 9 * SLOT_SIZE + 8 * SLOT_GAP;
        float HOTBAR_H = PAD_Y * 2.0F + SLOT_SIZE;

        float screenWidth = (float) mc.getWindow().getWidth() / 2.0F;
        float screenHeight = (float) mc.getWindow().getHeight() / 2.0F;

        float defaultX = (screenWidth - HOTBAR_W) / 2.0F;
        float defaultY = screenHeight - HOTBAR_H - 4.0F * S;

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        if (dragSetting.structure) {
            x = defaultX;
            y = defaultY;
            dragSetting.position.set(x, y);
            dragSetting.targetPosition.set(x, y);
        }

        dragSetting.size.set((int) HOTBAR_W, (int) HOTBAR_H);

        // 1. Draw Hotbar Main Background Panel
        renderHotbarBackground(x, y, HOTBAR_W, HOTBAR_H, alphaValue, blurStrength, RADIUS, S);

        // 2. Animate Selected Slot Position
        int selectedIndex = MathHelper.clamp(mc.player.getInventory().getSelectedSlot(), 0, 8);
        if (!initialized) {
            selectedSlotAnim.set(selectedIndex);
            initialized = true;
        }

        selectedSlotAnim.update();
        selectedSlotAnim.run(selectedIndex, 0.16, Easings.QUAD_OUT, true);
        float currentSlotIndex = selectedSlotAnim.get();

        // 3. Draw Slot Backgrounds
        for (int i = 0; i < 9; i++) {
            float slotX = x + PAD_X + i * (SLOT_SIZE + SLOT_GAP);
            float slotY = y + PAD_Y;
            RenderUtil.Render2D.rect(slotX, slotY, SLOT_SIZE, SLOT_SIZE, ColorUtil.getColor(255, 255, 255, (int) (10 * alphaValue)), SLOT_RADIUS);
            RenderUtil.Render2D.outline(slotX, slotY, SLOT_SIZE, SLOT_SIZE, 0.5F * S, ThemeColor.getHudOutline(0.18F * alphaValue), SLOT_RADIUS);
        }

        // 4. Draw Animated Selected Slot Indicator
        float selectSlotX = x + PAD_X + currentSlotIndex * (SLOT_SIZE + SLOT_GAP);
        float selectSlotY = y + PAD_Y;
        int accentColor = ThemeColor.getHudColor();

        RenderUtil.Render2D.glow(selectSlotX, selectSlotY, SLOT_SIZE, SLOT_SIZE, ColorUtil.replAlpha(accentColor, 0.30F * alphaValue), SLOT_RADIUS, 8, 1);
        RenderUtil.Render2D.rect(selectSlotX, selectSlotY, SLOT_SIZE, SLOT_SIZE, ColorUtil.replAlpha(accentColor, 0.20F * alphaValue), SLOT_RADIUS);
        RenderUtil.Render2D.outline(selectSlotX, selectSlotY, SLOT_SIZE, SLOT_SIZE, 0.75F * S, ColorUtil.replAlpha(accentColor, 0.85F * alphaValue), SLOT_RADIUS);

        // 5. Draw Items and Stack Info in Slots
        Font countFont = Fonts.sf_bold;
        float countSize = 5.2F * S;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack == null || stack.isEmpty()) continue;

            float slotX = x + PAD_X + i * (SLOT_SIZE + SLOT_GAP);
            float slotY = y + PAD_Y;
            float centerX = slotX + SLOT_SIZE / 2.0F;
            float centerY = slotY + SLOT_SIZE / 2.0F;

            // Item render
            ItemRender.drawItemCenteredWithContext(eventDisplay.getDrawContext(), stack, centerX, centerY, 14.5F * S, alphaValue);

            // Stack count
            if (stack.getCount() > 1) {
                String countStr = String.valueOf(stack.getCount());
                float countW = countFont.getWidth(countStr, countSize);
                float countX = slotX + SLOT_SIZE - countW - 1.5F * S;
                float countY = slotY + SLOT_SIZE - countSize - 0.5F * S;
                countFont.draw(countStr, countX + 0.5F * S, countY + 0.5F * S, countSize, ColorUtil.getColor(0, 0, 0, (int) (200 * alphaValue)));
                countFont.draw(countStr, countX, countY, countSize, ThemeColor.getHudText(alphaValue));
            }

            // Durability Bar
            if (stack.isDamageable()) {
                float maxDamage = stack.getMaxDamage();
                float currentDamage = stack.getDamage();
                float durabilityProg = Math.max(0f, Math.min(1f, (maxDamage - currentDamage) / maxDamage));

                float barW = (SLOT_SIZE - 4.0F * S);
                float barH = 1.3F * S;
                float barX = slotX + 2.0F * S;
                float barY = slotY + SLOT_SIZE - 2.0F * S;

                int barBg = ColorUtil.getColor(0, 0, 0, (int) (160 * alphaValue));
                RenderUtil.Render2D.rect(barX, barY, barW, barH, barBg, barH / 2F);

                int duraColor = ColorUtil.interpolateColor(ColorUtil.getColor(255, 60, 60), ColorUtil.getColor(80, 255, 80), durabilityProg);
                RenderUtil.Render2D.rect(barX, barY, barW * durabilityProg, barH, ColorUtil.replAlpha(duraColor, (int) (240 * alphaValue)), barH / 2F);
            }

            // Item Cooldown Overlay
            if (mc.player.getItemCooldownManager().isCoolingDown(stack)) {
                float cooldownProg = mc.player.getItemCooldownManager().getCooldownProgress(stack, eventDisplay.getPartialTicks());
                if (cooldownProg > 0.01F) {
                    float cdH = SLOT_SIZE * cooldownProg;
                    float cdY = slotY + SLOT_SIZE - cdH;
                    RenderUtil.Render2D.rect(slotX, cdY, SLOT_SIZE, cdH, ColorUtil.getColor(255, 255, 255, (int) (110 * alphaValue)), SLOT_RADIUS);
                }
            }
        }

        // 6. Offhand Slot Pill
        ItemStack offhandStack = mc.player.getOffHandStack();
        boolean hasOffhand = offhandStack != null && !offhandStack.isEmpty();
        boolean isChat = mc.currentScreen instanceof ChatScreen;

        offhandAnim.update();
        offhandAnim.run((hasOffhand || isChat) ? 1.0f : 0.0f, 0.22, Easings.QUAD_OUT, true);
        float offProg = offhandAnim.get();

        if (offProg > 0.01F) {
            float offBoxW = PAD_X * 2.0F + SLOT_SIZE;
            float offX = x - offBoxW - 3.0F * S;
            float offY = y;
            float offTotalAlpha = alphaValue * offProg;

            renderHotbarBackground(offX, offY, offBoxW, HOTBAR_H, offTotalAlpha, blurStrength, RADIUS, S);

            float offSlotX = offX + PAD_X;
            float offSlotY = offY + PAD_Y;
            RenderUtil.Render2D.rect(offSlotX, offSlotY, SLOT_SIZE, SLOT_SIZE, ColorUtil.getColor(255, 255, 255, (int) (12 * offTotalAlpha)), SLOT_RADIUS);
            RenderUtil.Render2D.outline(offSlotX, offSlotY, SLOT_SIZE, SLOT_SIZE, 0.5F * S, ThemeColor.getHudOutline(0.18F * offTotalAlpha), SLOT_RADIUS);

            if (hasOffhand) {
                float centerX = offSlotX + SLOT_SIZE / 2.0F;
                float centerY = offSlotY + SLOT_SIZE / 2.0F;
                ItemRender.drawItemCenteredWithContext(eventDisplay.getDrawContext(), offhandStack, centerX, centerY, 14.5F * S, offTotalAlpha);

                if (offhandStack.getCount() > 1) {
                    String countStr = String.valueOf(offhandStack.getCount());
                    float countW = countFont.getWidth(countStr, countSize);
                    float countX = offSlotX + SLOT_SIZE - countW - 1.5F * S;
                    float countY = offSlotY + SLOT_SIZE - countSize - 0.5F * S;
                    countFont.draw(countStr, countX + 0.5F * S, countY + 0.5F * S, countSize, ColorUtil.getColor(0, 0, 0, (int) (200 * offTotalAlpha)));
                    countFont.draw(countStr, countX, countY, countSize, ThemeColor.getHudText(offTotalAlpha));
                }

                if (offhandStack.isDamageable()) {
                    float maxDamage = offhandStack.getMaxDamage();
                    float currentDamage = offhandStack.getDamage();
                    float durabilityProg = Math.max(0f, Math.min(1f, (maxDamage - currentDamage) / maxDamage));

                    float barW = (SLOT_SIZE - 4.0F * S);
                    float barH = 1.3F * S;
                    float barX = offSlotX + 2.0F * S;
                    float barY = offSlotY + SLOT_SIZE - 2.0F * S;

                    int barBg = ColorUtil.getColor(0, 0, 0, (int) (160 * offTotalAlpha));
                    RenderUtil.Render2D.rect(barX, barY, barW, barH, barBg, barH / 2F);

                    int duraColor = ColorUtil.interpolateColor(ColorUtil.getColor(255, 60, 60), ColorUtil.getColor(80, 255, 80), durabilityProg);
                    RenderUtil.Render2D.rect(barX, barY, barW * durabilityProg, barH, ColorUtil.replAlpha(duraColor, (int) (240 * offTotalAlpha)), barH / 2F);
                }
            }
        }
    }
}
