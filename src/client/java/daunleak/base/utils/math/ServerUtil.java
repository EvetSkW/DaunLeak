package daunleak.base.utils.math;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.taskript.StopWatch;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.world.scores.*;
import net.minecraft.util.Mth;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.apache.commons.lang3.StringUtils;

@Getter
@UtilityClass
public class ServerUtil implements IMinecraft {
    private final StopWatch pvpWatch = new StopWatch();
    public String server = "Local   ";
    public float TPS = 20;
    public long timestamp;
    @Getter
    public int anarchy;
    @Getter
    public boolean pvpEnd;

    public void tick() {
        anarchy = getAnarchyMode();
        server = getServer();
        pvpEnd = inPvpEnd();
        if (inPvp()) pvpWatch.reset();
    }

    public void packet(EventPacket e) {
        switch (e.getPacket()) {
            case ClientboundSetTimePacket time -> {
                long nanoTime = System.nanoTime();

                float maxTPS = 20;
                float rawTPS = maxTPS * (1e9f / (nanoTime - timestamp));

                TPS = Mth.clamp(rawTPS, 0, maxTPS);
                timestamp = nanoTime;
            }
            default -> {}
        }
    }
    public boolean nullCheck() {return mc.player == null || mc.level == null;}

    public String getIp() {
        if (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
            return mc.getCurrentServer().ip.toLowerCase();
        }
        if (mc.getConnection() != null && mc.getConnection().getServerData() != null && mc.getConnection().getServerData().ip != null) {
            return mc.getConnection().getServerData().ip.toLowerCase();
        }
        return "";
    }

    public String getBrand() {
        if (mc.getConnection() != null && mc.getConnection().serverBrand() != null) {
            return mc.getConnection().serverBrand().toLowerCase();
        }
        return "";
    }

    public String getSmartBypass() {
        String ip = getIp();
        String brand = getBrand();

        if (ip.contains("skytime") || ip.contains("space-times") || ip.contains("spacetimes") || ip.contains("space-time") || ip.contains("spacetime") || ip.contains("funsky")) {
            return "Grim+";
        }
        if (ip.contains("spookytime") || ip.contains("spooky-time") || ip.contains("spooky") || brand.contains("spooky")) {
            return "SpookyTime";
        }
        if (ip.contains("funtime") || ip.contains("fun-time") || brand.contains("botfilter")) {
            return "FunTime";
        }
        return "Grim+";
    }

    private String getServer() {
        if (nullCheck() || mc.getConnection() == null || mc.getConnection().getServerData() == null || mc.getConnection().serverBrand() == null) return "Vanilla";
        String serverIp = getIp();
        String brand = getBrand();

        if (serverIp.contains("skytime") || serverIp.contains("space-times") || serverIp.contains("spacetimes") || serverIp.contains("funsky")) return "Grim+";
        else if (brand.contains("botfilter") || serverIp.contains("funtime")) return "FunTime";
        else if (brand.contains("§6spooky§ccore") || serverIp.contains("spookytime")) return "SpookyTime";
        else if (brand.contains("holyworld") || brand.contains("vk.com/idwok")) return "HolyWorld";
        else if (serverIp.contains("reallyworld")) return "ReallyWorld";
        return serverIp.isEmpty() ? "Vanilla" : serverIp;
    }

    private int getAnarchyMode() {
        Scoreboard scoreboard = mc.level.getScoreboard();
        Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        switch (server) {
            case "FunTime" -> {
                if (objective != null) {
                    String[] string = objective.getDisplayName().getString().split("-");
                    if (string.length > 1) return Integer.parseInt(string[1]);
                }
            }
            case "HolyWorld" -> {
                for (PlayerScoreEntry scoreboardEntry : scoreboard.listPlayerScores(objective)) {
                    String text = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(scoreboardEntry.owner()), scoreboardEntry.ownerName()).getString();
                    if (!text.isEmpty()) {
                        String string = StringUtils.substringBetween(text, "#", " -◆-");
                        if (string != null && !string.isEmpty()) return Integer.parseInt(string.replace(" 1.20", ""));
                    }
                }
            }
        }
        return -1;
    }

    public boolean isPvp() {
        return !pvpWatch.finished(500);
    }

    private boolean inPvp() {
        return mc.gui.hud.getBossOverlay().events.values().stream().map(c -> c.getName().getString().toLowerCase()).anyMatch(s -> s.contains("pvp") || s.contains("пвп"));
    }

    private boolean inPvpEnd() {
        return mc.gui.hud.getBossOverlay().events.values().stream().map(c -> c.getName().getString().toLowerCase())
                .anyMatch(s -> (s.contains("pvp") || s.contains("пвп")) && (s.contains("0") || s.contains("1")));
    }

    public String getWorldType() {
        return mc.level.dimension().identifier().getPath();
    }

    public boolean isConnectedToServer(String serverName) {
        if (serverName == null) return false;
        String lower = serverName.toLowerCase();
        return getIp().contains(lower) || server.toLowerCase().contains(lower);
    }

    public boolean isCopyTime() {return  server.equals("SpookyTime");}
    public boolean isFunTime() {return server.equals("FunTime");}
    public boolean isReallyWorld() {return server.equals("ReallyWorld");}
    public boolean isHolyWorld() {return server.equals("HolyWorld");}
    public boolean isVanilla() {return server.equals("Vanilla");}
}

