package daunleak.base.display;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;

@ModuleInfo(name = "Arrows",
        desc = "Стрелки на игроков", category = Category.RENDER)
public class Arrows extends Module {

    public BooleanSetting onlyArmored = new BooleanSetting(this, "Игнорировать голых", false);
    public SliderSetting size = new SliderSetting(this,"Размер",30,12,80,1);
    public SliderSetting radius = new SliderSetting(this,"Радиус от прицела",50,20,80,1);

    private final Animation animation = new Animation();
    private static final Identifier ARROW_TEX = Identifier.fromNamespaceAndPath("client", "textures/arrow.png");

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player != null) {
            animation.run(mc.player.isSprinting() ? 1 : mc.gui.screen() == null ? 0 : 6 , 0.1f, Easings.SINE_OUT);
        }

    }

    @EventHandler(priority = -500)
    public void onDisplay(EventDisplay e) {
        if (mc.player == null || mc.level == null) return;
        if (mc.gui.hud.isHidden() || !mc.options.getCameraType().equals(CameraType.FIRST_PERSON)) return;

        List<AbstractClientPlayer> players = mc.level.players().stream()
                .filter(p -> p != mc.player)
                .filter(p -> !onlyArmored.getValue() || hasArmor(p))
                .toList();

        if (players.isEmpty()) return;

        animation.update();

        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix = targetScale / currentScale;

        int screenWidth  = (int) (mc.getWindow().getGuiScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        float partialTicks = e.getPartialTicks();
        float middleW = screenWidth / 2f;
        float middleH = screenHeight / 2f;
        float size = this.size.getValue() / 4;
        float posY = middleH - radius.getValue() - (radius.getValue() / 4) * animation.get();
        float offset = posY + size / 2f - middleH;

        for (AbstractClientPlayer player : players) {
            int color;
            if (AttackAura.target == player) {
                color = ColorUtil.RED;
            } else if (Client.get().friendManager().isFriend(player.getName().getString())) {
                color = ColorUtil.GREEN;
            } else {
                color = ColorUtil.fade(1);
            }

            float realYaw = getAngle(player, partialTicks) - mc.gameRenderer.mainCamera().yRot();
            float rad = (float) Math.toRadians(realYaw);
            float cx = middleW - offset * (float) Math.sin(rad);
            float cy = middleH + offset * (float) Math.cos(rad);

            Client.get().render2D().getTexturePipeline().drawGlowTexture(
                    ARROW_TEX,
                    cx - size / 2f, cy - size / 2f, size, size,
                    0f, 0f, 1f, 1f,
                    new int[]{color, color, color, color},
                    new float[]{0f, 0f, 0f, 0f},
                    1f,
                    realYaw
            );
        }
    }

    private static boolean hasArmor(AbstractClientPlayer player) {
        return !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            || !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            || !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            || !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    private static float getAngle(Entity entity, float partialTicks) {
        double x = MathUtil.interpolate(entity.xOld, entity.getX(), partialTicks)
                 - MathUtil.interpolate(mc.player.xOld, mc.player.getX(), partialTicks);
        double z = MathUtil.interpolate(entity.zOld, entity.getZ(), partialTicks)
                 - MathUtil.interpolate(mc.player.zOld, mc.player.getZ(), partialTicks);
        return (float) -(Math.atan2(x, z) * (180.0 / Math.PI));
    }
}
