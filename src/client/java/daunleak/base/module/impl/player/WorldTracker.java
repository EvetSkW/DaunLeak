package daunleak.base.module.impl.player;

import daunleak.base.module.impl.render.NameTag;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.UseCooldowns;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;

@ModuleInfo(
        name = "Use World Tracker",
        desc = "Отслеживание событий и сущностей в мире",
        category = Category.PLAYER
)
public class WorldTracker extends Module {

    private static final float FONT_SIZE = 6;
    private static final float PADDING = 3.5F;
    private static final float GAP = 4;
    private static final float ROW_H = 12;

    public static WorldTracker get() {
        return Instance.get(WorldTracker.class);
    }

    public final MultiBooleanSetting items = new MultiBooleanSetting(this, "Предметы",
            new BooleanSetting(UseCooldowns.Item.NOTCH.label, true),
            new BooleanSetting(UseCooldowns.Item.GAPPLE.label, true),
            new BooleanSetting(UseCooldowns.Item.HEAL.label, true),
            new BooleanSetting(UseCooldowns.Item.NAUSEA.label, true),
            new BooleanSetting(UseCooldowns.Item.CHORUS.label, true),
            new BooleanSetting(UseCooldowns.Item.KELP.label, false),
            new BooleanSetting(UseCooldowns.Item.SCRAP.label, false));

    public final BooleanSetting names = new BooleanSetting(this, "Названия", true);

    public final BooleanSetting background = new BooleanSetting(this, "Фон", true);

    public final BooleanSetting blur = new BooleanSetting(this, "Блюр фон", true)
            .setVisible(() -> background.getValue());

    public final BooleanSetting debug = new BooleanSetting(this, "Логи детекта", false)
            .onAction(() -> UseCooldowns.debug = WorldTracker.get().debug.getValue());

    @EventHandler
    public void onUpdate(EventUpdate event) {
        UseCooldowns.tick(event);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        UseCooldowns.clear();
    }

    @Override
    protected void onDisable() {
        UseCooldowns.debug = false;
    }

    @Override
    protected void onEnable() {
        UseCooldowns.debug = debug.getValue();
    }

    public void render(GuiGraphicsExtractor context, Player player, float centerX, float topY) {
        if (!isEnabled()) return;

        List<UseCooldowns.Item> active = new ArrayList<>();

        for (UseCooldowns.Item item : UseCooldowns.of(player.getUUID()).keySet()) {
            if (items.getValue(item.label)) active.add(item);
        }

        if (active.isEmpty()) return;

        Font font = Fonts.gt_regular;

        List<String> labels = new ArrayList<>();
        List<String> times = new ArrayList<>();

        float w = PADDING * 2 - GAP;

        for (UseCooldowns.Item item : active) {
            String label = names.getValue() ? item.label + " " : "";
            String time = UseCooldowns.format(UseCooldowns.remaining(player.getUUID(), item));

            labels.add(label);
            times.add(time);

            w += font.getWidth(label, FONT_SIZE) + font.getWidth(time, FONT_SIZE) + GAP;
        }

        float bgX = centerX - w / 2;
        float bgY = topY - ROW_H - 2;

        if (background.getValue() && blur.getValue()) {
            RenderUtil.Blur.blur(bgX, bgY, w, ROW_H, 1, 4, ColorUtil.multAlpha(ColorUtil.getColor(0), 0.2F));
        } else if (background.getValue()) {
            RenderUtil.Render2D.rect(bgX, bgY, w, ROW_H, ColorUtil.multAlpha(ColorUtil.getColor(0), 0.4F), 4);
        }

        Client.get().render2D().flushAll();

        float cx = bgX + PADDING;
        float textY = bgY + ROW_H / 2F - 3.65F;

        for (int i = 0; i < active.size(); i++) {
            String label = labels.get(i);
            String time = times.get(i);

            if (!label.isEmpty()) {
                font.draw(label, cx, textY, FONT_SIZE, ColorUtil.getColor(220));
                cx += font.getWidth(label, FONT_SIZE);
            }

            font.draw(time, cx, textY, FONT_SIZE, ColorUtil.client());

            cx += font.getWidth(time, FONT_SIZE) + GAP;
        }
    }
}
