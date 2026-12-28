package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "TNT Timer",
        category = Category.RENDER,
        desc = "Отображает время до взрыва динамита"
)
public class TNTTimer extends Module {

    public static TNTTimer get() {
        return Instance.get(TNTTimer.class);
    }

    public final ModeSetting colorMode = new ModeSetting(this, "Цвет", "Динамический", "Динамический", "Клиент", "Свой");
    public final ColorSetting customColor = new ColorSetting(this, "Свой цвет", 0xFFFF4444).setVisible(() -> colorMode.is("Свой"));
    public final BooleanSetting showIcon = new BooleanSetting(this, "Иконка", true);
    public final BooleanSetting showBackground = new BooleanSetting(this, "Фон", true);
    public final BooleanSetting showGlow = new BooleanSetting(this, "Свечение", true);
    public final SliderSetting fontSize = new SliderSetting(this, "Размер текста", 7.5f, 5.0f, 12.0f, 0.5f);
    public final SliderSetting heightOffset = new SliderSetting(this, "Смещение по Y", 0.5f, 0.0f, 1.5f, 0.1f);

    public TNTTimer() {}

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || mc.level == null) return;

        GuiGraphicsExtractor context = event.getDrawContext();
        float fontSz = fontSize.getValue();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PrimedTnt tnt) {
                float fuseSeconds = tnt.getFuse() / 20.0f;
                if (fuseSeconds < 0.0f) continue;

                Vec3 pos = Projection.interpolate(tnt, event.getPartialTicks());
                Vec3 screenPos = Projection.worldSpaceToScreenSpace(
                        new Vec3(pos.x, pos.y + tnt.getBbHeight() + heightOffset.getValue(), pos.z)
                );

                if (screenPos == null || screenPos.z <= 0.0 || screenPos.z >= 1.0) {
                    continue;
                }

                float x = (float) screenPos.x;
                float y = (float) screenPos.y;

                String timeText = String.format(Locale.ROOT, "%.1f сек", fuseSeconds);
                float textWidth = Fonts.sf_medium.getWidth(timeText, fontSz);
                float textHeight = Fonts.sf_medium.getHeight(fontSz);

                boolean iconEnabled = showIcon.getValue();
                float iconSize = iconEnabled ? 10.0f : 0.0f;
                float gap = iconEnabled ? 4.0f : 0.0f;
                float padding = 3.0f;
                float totalHeight = Math.max(iconSize, textHeight) + padding * 2.0f;
                float totalWidth = (iconEnabled ? (iconSize + gap) : 0.0f) + textWidth + padding * 2.0f;

                float startX = x - totalWidth / 2.0f;
                float startY = y - totalHeight / 2.0f;

                int textColor;
                if (colorMode.is("Динамический")) {
                    if (fuseSeconds > 2.5f) {
                        textColor = ColorUtil.getColor(80, 255, 80, 255);
                    } else if (fuseSeconds > 1.0f) {
                        textColor = ColorUtil.getColor(255, 215, 60, 255);
                    } else {
                        textColor = ColorUtil.getColor(255, 65, 65, 255);
                    }
                } else if (colorMode.is("Клиент")) {
                    textColor = ColorUtil.getClientColor1(1);
                } else {
                    textColor = customColor.getValue();
                }

                if (showBackground.getValue()) {
                    int bgColor = ColorUtil.getColor(15, 15, 16, 175);
                    if (showGlow.getValue()) {
                        RenderUtil.Render2D.glow(startX, startY, totalWidth, totalHeight, ColorUtil.getColor(0, 0.2f), 3.0f, 6, 1);
                    }
                    Draw.rect(startX, startY, totalWidth, totalHeight, bgColor, 3.0f);
                }

                float currentX = startX + padding;

                if (iconEnabled) {
                    ItemStack tntStack = Items.TNT.getDefaultInstance();
                    ItemRender.drawItemCenteredWithContext(
                            context,
                            tntStack,
                            currentX + iconSize / 2.0f,
                            startY + totalHeight / 2.0f,
                            iconSize,
                            1.0f
                    );
                    currentX += iconSize + gap;
                }

                float textY = startY + (totalHeight - textHeight) / 2.0f;
                Fonts.sf_medium.draw(timeText, currentX, textY, fontSz, textColor);
            }
        }
    }
}
