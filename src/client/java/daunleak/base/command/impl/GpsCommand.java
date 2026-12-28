package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.render.font.Fonts;
import org.joml.Vector2f;

import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;

public class GpsCommand extends Command implements IMinecraft {

    private static final Identifier ARROW_TEX = Identifier.fromNamespaceAndPath("client", "textures/arrow.png");

    private static final float SIZE   = 20F;
    private static final float RADIUS = 40F;

    private Vector2f target = null;

    public GpsCommand() {
        super("gps", ".gps <x> <z> | .gps remove", "Стрелка на экране ведущая к координатам");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) { showHelp(); return; }

        if (args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("clear") || args[0].equalsIgnoreCase("reset")) {
            if (target != null) {
                target = null;
                ChatUtils.addChatMessage("§aGPS маркер успешно удален!");
            } else {
                ChatUtils.addChatMessage("§cGPS маркер не был установлен!");
            }
            return;
        }

        if (args.length < 2) {
            showHelp();
            return;
        }

        try {
            int x = Integer.parseInt(args[0]);
            int z = Integer.parseInt(args[1]);
            target = new Vector2f(x, z);
            ChatUtils.addChatMessage("§aGPS маркер установлен на координаты §fX: " + x + " Z: " + z);
        } catch (NumberFormatException ex) {
            ChatUtils.addChatMessage("§cКоординаты должны быть целыми числами!");
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        return List.of("remove").stream()
                .filter(s -> s.startsWith(subPrefix.toLowerCase()))
                .toList();
    }

    @EventHandler(priority = -500)
    public void onDisplay(EventDisplay e) {
        if (mc.player == null || mc.level == null) return;
        if (target == null) return;
        if (mc.gui.hud.isHidden()) return;
        if (!mc.options.getCameraType().equals(CameraType.FIRST_PERSON)) return;

        double dx = (target.x + 0.5) - mc.player.getX();
        double dz = (target.y + 0.5) - mc.player.getZ();
        int dst = (int) Math.sqrt(dx * dx + dz * dz);

        float targetScale  = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix     = targetScale / currentScale;

        int screenWidth  = (int) (mc.getWindow().getGuiScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);
        float middleW = screenWidth  / 2f;
        float middleH = screenHeight / 2f - 90;

        float angleToTarget = (float) -(Math.atan2(dx, dz) * (180.0 / Math.PI));
        float realYaw       = angleToTarget - mc.gameRenderer.mainCamera().yRot();
        float rad           = (float) Math.toRadians(realYaw);

        float posY   = middleH - RADIUS;
        float offset = posY + SIZE / 2f - middleH;
        float cx     = middleW - offset * (float) Math.sin(rad);
        float cy     = middleH + offset * (float) Math.cos(rad);

        int color = ColorUtil.fade(1);

        Client.get().render2D().getTexturePipeline().drawGlowTexture(
                ARROW_TEX,
                cx - SIZE / 2f, cy - SIZE / 2f, SIZE, SIZE,
                0f, 0f, 1f, 1f,
                new int[]{ color, color, color, color },
                new float[]{ 0f, 0f, 0f, 0f },
                1f,
                realYaw
        );

        Fonts.gt_regular.drawCentered(
                dst + "м",
                cx,
                cy + SIZE / 2f + 4f,
                6f,
                ColorUtil.getColor(255, 0.85f)
        );
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .gps:");
        ChatUtils.addChatMessage("§7.gps <x> <z> §8- §fУстановить GPS стрелку на координаты");
        ChatUtils.addChatMessage("§7.gps remove §8- §fУдалить GPS стрелку");
    }
}
