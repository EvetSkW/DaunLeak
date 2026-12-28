package daunleak.base.utils.math;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.taskript.StopWatch;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.scoreboard.*;
import net.minecraft.util.math.MathHelper;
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
            case WorldTimeUpdateS2CPacket time -> {
                long nanoTime = System.nanoTime();

                float maxTPS = 20;
                float rawTPS = maxTPS * (1e9f / (nanoTime - timestamp));

                TPS = MathHelper.clamp(rawTPS, 0, maxTPS);
                timestamp = nanoTime;
            }
            default -> {}
        }
    }
    public boolean nullCheck() {return mc.player == null || mc.world == null;}

    public String getIp() {
        if (mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address != null) {
            return mc.getCurrentServerEntry().address.toLowerCase();
        }
        if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null && mc.getNetworkHandler().getServerInfo().address != null) {
            return mc.getNetworkHandler().getServerInfo().address.toLowerCase();
        }
        return "";
    }

    public String getBrand() {
        if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getBrand() != null) {
            return mc.getNetworkHandler().getBrand().toLowerCase();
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
        if (nullCheck() || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null || mc.getNetworkHandler().getBrand() == null) return "Vanilla";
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
        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        switch (server) {
            case "FunTime" -> {
                if (objective != null) {
                    String[] string = objective.getDisplayName().getString().split("-");
                    if (string.length > 1) return Integer.parseInt(string[1]);
                }
            }
            case "HolyWorld" -> {
                for (ScoreboardEntry scoreboardEntry : scoreboard.getScoreboardEntries(objective)) {
                    String text = Team.decorateName(scoreboard.getScoreHolderTeam(scoreboardEntry.owner()), scoreboardEntry.name()).getString();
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
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase()).anyMatch(s -> s.contains("pvp") || s.contains("пвп"));
    }

    private boolean inPvpEnd() {
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase())
                .anyMatch(s -> (s.contains("pvp") || s.contains("пвп")) && (s.contains("0") || s.contains("1")));
    }

    public String getWorldType() {
        return mc.world.getRegistryKey().getValue().getPath();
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

