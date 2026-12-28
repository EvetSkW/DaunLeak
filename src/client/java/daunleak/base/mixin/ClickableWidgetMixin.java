package daunleak.base.mixin;

import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.IGameRenderer;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageWidget;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
public abstract class ClickableWidgetMixin {

    @Shadow
    public int width;

    @Shadow
    public int height;

    @Shadow
    public boolean active;

    @Shadow
    public boolean visible;

    @Shadow
    protected boolean isHovered;

    @Shadow
    public abstract int getX();

    @Shadow
    public abstract int getY();

    @Shadow
    public abstract Component getMessage();

    @Shadow
    public abstract boolean isHovered();

    @Shadow
    public abstract boolean isFocused();

    @Unique
    private final Animation Exclusive$hoverAnim = new Animation();

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void renderCustomWidget(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!this.visible) {
            return;
        }

        Object self = this;

        if (self instanceof EditBox
                || self instanceof MultiLineEditBox
                || self instanceof Checkbox
                || self instanceof AbstractSelectionList
                || self instanceof AbstractScrollArea
                || self instanceof StringWidget
                || self instanceof MultiLineTextWidget
                || self instanceof ImageWidget
                || self instanceof SpacerElement
                || self instanceof TabButton) {
            return;
        }

        if (!(self instanceof AbstractButton || self instanceof AbstractSliderButton)) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;

        if (this.width <= 0 || this.height <= 0) {
            ci.cancel();
            return;
        }

        this.isHovered = mouseX >= this.getX() && mouseY >= this.getY()
                && mouseX < this.getX() + this.width && mouseY < this.getY() + this.height;

        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix = 2.0F / currentScale;

        float x = this.getX() / scaleFix;
        float y = this.getY() / scaleFix;
        float w = this.width / scaleFix;
        float h = this.height / scaleFix;

        boolean isHover = (this.isHovered || this.isFocused()) && this.active;
        this.Exclusive$hoverAnim.update();
        this.Exclusive$hoverAnim.run(isHover ? 1.0 : 0.0, 0.18, Easings.QUAD_OUT);
        float hp = (float) this.Exclusive$hoverAnim.get();

        if (mc.gameRenderer instanceof IGameRenderer gr) {
            gr.daunleak$flushGui();
        }

        float radius = Math.min(5.0F, h / 2.0F);

        int bg;
        if (!this.active) {
            bg = ColorUtil.getColor(18, 18, 24, 0.40F);
        } else {
            bg = ColorUtil.getColor(20, 20, 26, 0.55F + hp * 0.15F);
        }
        Draw.rect(x, y, w, h, bg, radius);

        if (self instanceof AbstractSliderButton slider) {
            double value = slider.value;
            float progress = (float) Math.max(0.0, Math.min(1.0, value));
            if (this.active) {
                float knobW = 4.0F;
                float knobPad = 3.0F;
                float knobX = x + knobPad + (w - knobPad * 2.0F - knobW) * progress;
                float knobY = y + 2.5F;
                float knobH = h - 5.0F;
                float knobRadius = knobW / 2.0F;
                int knobColor = ColorUtil.getColor(255, 255, 255, 0.85F + 0.15F * hp);
                Draw.rect(knobX, knobY, knobW, knobH, knobColor, knobRadius);
            }
        }

        int outlineColor;
        if (!this.active) {
            outlineColor = ColorUtil.getColor(255, 255, 255, 0.05F);
        } else {
            outlineColor = ColorUtil.getColor(255, 255, 255, 0.08F + 0.14F * hp);
        }
        Draw.outline(x, y, w, h, 0.5F, outlineColor, radius);

        Component msg = this.getMessage();
        if (msg != null) {
            String rawText = msg.getString();
            if (rawText != null && !rawText.isEmpty()) {
                String text = rawText.replaceAll("(?i)\\u00a7[0-9a-fk-or]", "");
                float fontSize = 6.8F;

                float textWidth = Fonts.gt_regular.getWidth(text, fontSize);
                float maxTextW = w - (self instanceof AbstractSliderButton ? 16.0F : 10.0F);
                if (textWidth > maxTextW && textWidth > 0.0F) {
                    fontSize = Math.max(4.8F, fontSize * (maxTextW / textWidth));
                }

                float fontY = y + h / 2.0F - fontSize * 0.52F;
                int textColor = this.active ? -1 : ColorUtil.getColor(185, 185, 200, 180);

                Fonts.gt_regular.drawCentered(text, x + w / 2.0F, fontY, fontSize, textColor);
            }
        }

        Draw.flush();
        ci.cancel();
    }
}
