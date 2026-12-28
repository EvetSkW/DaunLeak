package daunleak.base.module.impl.utils;

import daunleak.base.Client;
import daunleak.base.command.impl.GpsCommand;
import daunleak.base.command.impl.WayCommand;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.other.Instance;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "ChatHelper",
        desc = "Помощник чата: авто-очистка и быстрые команды",
        category = Category.OTHER,
        autoEnabled = true
)
public class ChatHelper extends Module {

    public final BooleanSetting messageWidth = new BooleanSetting(this, "Ширина под сообщение", false);
    public final BooleanSetting autoEventDelay = new BooleanSetting(this, "Автоматическое /event delay", false);
    public final BooleanSetting autoEventWay = new BooleanSetting(this, "Автоматический команды на ивент", true);
    public final ModeSetting eventCommandType = new ModeSetting(this, "Тип команды для ивентов", "Way", "Way", "GPS")
            .setVisible(() -> autoEventWay.getValue());

    private int lastAnarchy = -1;
    private String lastDetectedEvent = null;
    private long lastEventDetectTime = 0;

    public static ChatHelper get() {
        return Instance.get(ChatHelper.class);
    }

    public ChatHelper() {}

    @EventHandler
    public void onTick(EventTick event) {
        if (!isEnabled() || mc.player == null || mc.level == null) return;

        if (autoEventDelay.getValue()) {
            int currentAnarchy = ServerUtil.getAnarchy();
            if (currentAnarchy == -1) {
                lastAnarchy = 0;
                return;
            }

            if (lastAnarchy == -1) {
                lastAnarchy = currentAnarchy;
            } else if (currentAnarchy != lastAnarchy && mc.player.tickCount >= 5) {
                if (mc.player.connection != null) {
                    mc.player.connection.sendCommand("event delay");
                }
                lastAnarchy = currentAnarchy;
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled() || !autoEventWay.getValue()) return;

        if (event.getPacket() instanceof ClientboundSystemChatPacket packet) {
            handleRawChat(packet.content().getString());
        } else if (event.getPacket() instanceof ClientboundDisguisedChatPacket packet) {
            handleRawChat(packet.message().getString());
        } else if (event.getPacket() instanceof ClientboundPlayerChatPacket packet) {
            handleRawChat(packet.body().content());
        }
    }

    private void handleRawChat(String rawMessage) {
        if (rawMessage == null || rawMessage.isEmpty()) return;

        String[] lines = rawMessage.split("\\r?\\n");
        for (String line : lines) {
            processChatLine(line);
        }
    }

    private void processChatLine(String rawLine) {
        if (rawLine == null || rawLine.isEmpty()) return;

        String clean = rawLine.replaceAll("(?i)§[0-9a-fk-or]", "").trim();
        if (clean.isEmpty()) return;

        String norm = clean.replace('−', '-').replace('–', '-').replace('—', '-');
        String normLower = norm.toLowerCase();

        Pattern headerPattern = Pattern.compile("^\\[\\d+\\]\\s*([^:]+):?$");
        Matcher headerMatcher = headerPattern.matcher(norm);
        if (headerMatcher.find()) {
            String event = headerMatcher.group(1).trim();
            if (!event.isEmpty() && !normLower.contains("до следующего ивента") && !normLower.contains("ивенты")) {
                lastDetectedEvent = event;
                lastEventDetectTime = System.currentTimeMillis();
            }
        }

        String inlineEvent = detectEventName(normLower);
        if (inlineEvent != null) {
            lastDetectedEvent = inlineEvent;
            lastEventDetectTime = System.currentTimeMillis();
        }

        Vec3 coords = extractCoordinates(norm);
        if (coords != null) {
            String targetEvent = null;
            if (inlineEvent != null) {
                targetEvent = inlineEvent;
            } else if (lastDetectedEvent != null && System.currentTimeMillis() - lastEventDetectTime < 6000) {
                targetEvent = lastDetectedEvent;
            }

            if (targetEvent == null || targetEvent.isEmpty()) {
                targetEvent = "Ивент";
            }

            if (eventCommandType.getValue().equals("GPS")) {

                GpsCommand gpsCmd = Client.get().commandManager().get(GpsCommand.class);
                if (gpsCmd != null) {
                    gpsCmd.execute(new String[]{String.valueOf((int) coords.x), String.valueOf((int) coords.z)});
                }
            } else {

                WayCommand.addWaypoint(targetEvent, coords);
            }

            lastDetectedEvent = null;
        }
    }

    private String detectEventName(String cleanLower) {
        if (cleanLower.contains("аир-дроп") || cleanLower.contains("аирдроп") || cleanLower.contains("air-drop") || cleanLower.contains("airdrop")) {
            return "Аир-дроп";
        } else if (cleanLower.contains("маяк убийца") || cleanLower.contains("маяк-убийца")) {
            return "Маяк убийца";
        } else if (cleanLower.contains("мистический сундук") || cleanLower.contains("мистик")) {
            return "Мистический сундук";
        } else if (cleanLower.contains("сундук мертвеца")) {
            return "Сундук мертвеца";
        } else if (cleanLower.contains("заброшенный склад")) {
            return "Заброшенный склад";
        } else if (cleanLower.contains("дьявольский поглотитель") || cleanLower.contains("поглотитель")) {
            return "Дьявольский поглотитель";
        } else if (cleanLower.contains("кровавая луна")) {
            return "Кровавая луна";
        } else if (cleanLower.contains("адская резня")) {
            return "Адская резня";
        } else if (cleanLower.contains("воздушный груз")) {
            return "Воздушный груз";
        } else if (cleanLower.contains("каменоломня")) {
            return "Каменоломня";
        } else if (cleanLower.contains("метеорит")) {
            return "Метеорит";
        } else if (cleanLower.contains("тайник")) {
            return "Тайник";
        } else if (cleanLower.contains("вулкан")) {
            return "Вулкан";
        } else if (cleanLower.contains("алтарь")) {
            return "Алтарь";
        } else if (cleanLower.contains("босс") || cleanLower.contains("гигант")) {
            return "Босс";
        } else if (cleanLower.contains("маяк") && !cleanLower.contains("до следующего")) {
            return "Маяк";
        }
        return null;
    }

    private Vec3 extractCoordinates(String norm) {

        Pattern p1 = Pattern.compile("(?i)(?:координаты\\s*[:=»>]*\\s*)?\\[\\s*(-?\\d+)[,\\s]+(-?\\d+)[,\\s]+(-?\\d+)\\s*\\]");
        Matcher m1 = p1.matcher(norm);
        if (m1.find()) {
            try {
                double x = Double.parseDouble(m1.group(1));
                double y = Double.parseDouble(m1.group(2));
                double z = Double.parseDouble(m1.group(3));
                return new Vec3(x, y, z);
            } catch (Exception ignored) {}
        }

        Pattern p2 = Pattern.compile("(?i)(?:координаты\\s*[:=»>]*\\s*)?\\[\\s*(-?\\d+)[,\\s]+(-?\\d+)\\s*\\]");
        Matcher m2 = p2.matcher(norm);
        if (m2.find()) {
            try {
                double x = Double.parseDouble(m2.group(1));
                double z = Double.parseDouble(m2.group(2));
                return new Vec3(x, 64, z);
            } catch (Exception ignored) {}
        }

        Pattern p3 = Pattern.compile("(?i)x\\s*[:=]?\\s*(-?\\d+)[^\\d-]+?(?:y\\s*[:=]?\\s*(-?\\d+)[^\\d-]+?)?z\\s*[:=]?\\s*(-?\\d+)");
        Matcher m3 = p3.matcher(norm);
        if (m3.find()) {
            try {
                double x = Double.parseDouble(m3.group(1));
                double y = 64;
                String yGroup = m3.group(2);
                if (yGroup != null && !yGroup.isEmpty()) {
                    y = Double.parseDouble(yGroup);
                }
                double z = Double.parseDouble(m3.group(3));
                return new Vec3(x, y, z);
            } catch (Exception ignored) {}
        }

        Pattern p4 = Pattern.compile("(?i)координаты\\s*[:=»>]*\\s*(-?\\d+)[,\\s]+(?:(-?\\d+)[,\\s]+)?(-?\\d+)");
        Matcher m4 = p4.matcher(norm);
        if (m4.find()) {
            try {
                double x = Double.parseDouble(m4.group(1));
                String mid = m4.group(2);
                String last = m4.group(3);
                double y = 64;
                double z;
                if (mid != null && !mid.isEmpty()) {
                    y = Double.parseDouble(mid);
                    z = Double.parseDouble(last);
                } else {
                    z = Double.parseDouble(last);
                }
                return new Vec3(x, y, z);
            } catch (Exception ignored) {}
        }

        return null;
    }

    @Override
    public void onDisable() {
        lastAnarchy = -1;
        lastDetectedEvent = null;
        super.onDisable();
    }
}
