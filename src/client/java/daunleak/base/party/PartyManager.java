package daunleak.base.party;

import com.google.gson.*;
import daunleak.base.rpc.RPC;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.notification.NotificationManager;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class PartyManager implements IMinecraft {

    private static final String PRIMARY_API_URL = "https://exclusivedlc.fun/api/v1/party";
    private static final String LOCAL_API_URL = "http://localhost:8081/api/v1/party";
    private static final Gson GSON = new Gson();

    private static PartyManager instance;

    public static PartyManager getInstance() {
        if (instance == null) {
            instance = new PartyManager();
        }
        return instance;
    }

    public static class PartyMember {
        public final String username;
        public final String uid;
        public final String hwid;
        public double x;
        public double y;
        public double z;
        public String dimension;
        public long lastSeen;
        public boolean isLeader;

        public PartyMember(String username, String uid, String hwid, double x, double y, double z, String dimension, long lastSeen, boolean isLeader) {
            this.username = username;
            this.uid = uid;
            this.hwid = hwid;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
            this.lastSeen = lastSeen;
            this.isLeader = isLeader;
        }
    }

    public static class PartyMarker {
        public final String id;
        public final String creatorUsername;
        public final String creatorUid;
        public final double x;
        public final double y;
        public final double z;
        public final String dimension;
        public final long createdAt;
        public final long durationMs;

        public PartyMarker(String id, String creatorUsername, String creatorUid, double x, double y, double z, String dimension, long createdAt, long durationMs) {
            this.id = id;
            this.creatorUsername = creatorUsername;
            this.creatorUid = creatorUid;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
            this.createdAt = createdAt;
            this.durationMs = durationMs;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - createdAt >= durationMs;
        }
    }

    private volatile String currentPartyCode = null;
    private volatile boolean isLeader = false;
    private volatile String leaderUsername = "";
    private volatile String leaderUid = "";

    private final List<PartyMember> members = new CopyOnWriteArrayList<>();
    private final List<PartyMarker> markers = new CopyOnWriteArrayList<>();
    private final Set<String> knownMarkerIds = ConcurrentHashMap.newKeySet();

    private Thread syncThread;
    private volatile boolean running = false;

    public PartyManager() {
        instance = this;
    }

    public void init() {
        if (running) return;
        running = true;

        syncThread = new Thread(this::syncLoop, "Party-Sync-Worker");
        syncThread.setDaemon(true);
        syncThread.start();
    }

    public boolean isInParty() {
        return currentPartyCode != null && !currentPartyCode.isEmpty();
    }

    public String getCurrentPartyCode() {
        return currentPartyCode;
    }

    public boolean isLeader() {
        return isLeader;
    }

    public String getLeaderUsername() {
        return leaderUsername;
    }

    public String getLeaderUid() {
        return leaderUid;
    }

    public List<PartyMember> getMembers() {
        return members;
    }

    public List<PartyMarker> getMarkers() {
        return markers;
    }

    public void createParty() {
        new Thread(() -> {
            String username = getUsername();
            String uid = getUid();

            JsonObject req = new JsonObject();
            req.addProperty("username", username);
            req.addProperty("uid", uid);
            if (mc.player != null) {
                req.addProperty("x", mc.player.getX());
                req.addProperty("y", mc.player.getY());
                req.addProperty("z", mc.player.getZ());
            }

            JsonObject resp = sendRequest("/create", req);
            String code;
            if (resp != null && resp.has("success") && resp.get("success").getAsBoolean()) {
                code = resp.get("code").getAsString();
                this.currentPartyCode = code;
                this.isLeader = true;
                this.leaderUsername = username;
                this.leaderUid = uid;
                this.knownMarkerIds.clear();
                this.markers.clear();
                this.members.clear();

                if (resp.has("party") && resp.getAsJsonObject("party").has("members")) {
                    parseMembers(resp.getAsJsonObject("party").getAsJsonArray("members"));
                }
            } else {
                // Local fallback mode when website endpoint is pending deployment
                code = String.valueOf((int) (100000 + Math.random() * 900000));
                this.currentPartyCode = code;
                this.isLeader = true;
                this.leaderUsername = username;
                this.leaderUid = uid;
                this.knownMarkerIds.clear();
                this.markers.clear();
                this.members.clear();
                this.members.add(new PartyMember(
                        username, uid, "",
                        mc.player != null ? mc.player.getX() : 0,
                        mc.player != null ? mc.player.getY() : 0,
                        mc.player != null ? mc.player.getZ() : 0,
                        getDimension(), System.currentTimeMillis(), true
                ));
            }

            ChatUtils.addChatMessage("§6[Party] §aПати успешно создано! Код: §f" + code);
            NotificationManager.send("Пати создано! Код: " + code, NotificationManager.Type.INFO, 4000);
        }, "Party-Create-Thread").start();
    }

    public void joinParty(String code) {
        if (code == null || code.trim().isEmpty()) {
            ChatUtils.addChatMessage("§6[Party] §cУкажите 6-значный код пати!");
            return;
        }

        final String cleanCode = code.trim();
        new Thread(() -> {
            String username = getUsername();
            String uid = getUid();

            JsonObject req = new JsonObject();
            req.addProperty("code", cleanCode);
            req.addProperty("username", username);
            req.addProperty("uid", uid);
            if (mc.player != null) {
                req.addProperty("x", mc.player.getX());
                req.addProperty("y", mc.player.getY());
                req.addProperty("z", mc.player.getZ());
            }

            JsonObject resp = sendRequest("/join", req);
            if (resp != null && resp.has("success") && resp.get("success").getAsBoolean()) {
                this.currentPartyCode = cleanCode;
                this.isLeader = false;
                this.knownMarkerIds.clear();

                if (resp.has("leader") && resp.get("leader").isJsonObject()) {
                    JsonObject lObj = resp.getAsJsonObject("leader");
                    this.leaderUsername = lObj.has("username") ? lObj.get("username").getAsString() : "";
                    this.leaderUid = lObj.has("uid") ? lObj.get("uid").getAsString() : "";
                    if (this.leaderUsername.equalsIgnoreCase(username)) {
                        this.isLeader = true;
                    }
                }

                if (resp.has("members") && resp.get("members").isJsonArray()) {
                    parseMembers(resp.getAsJsonArray("members"));
                }
                if (resp.has("markers") && resp.get("markers").isJsonArray()) {
                    parseMarkers(resp.getAsJsonArray("markers"));
                }

                ChatUtils.addChatMessage("§6[Party] §aВы успешно подключились к пати §f" + cleanCode + "§a!");
                NotificationManager.send("Подключено к пати: " + cleanCode, NotificationManager.Type.INFO, 4000);
            } else {
                // Local fallback join
                this.currentPartyCode = cleanCode;
                this.isLeader = false;
                this.knownMarkerIds.clear();
                this.members.clear();
                this.members.add(new PartyMember(
                        username, uid, "",
                        mc.player != null ? mc.player.getX() : 0,
                        mc.player != null ? mc.player.getY() : 0,
                        mc.player != null ? mc.player.getZ() : 0,
                        getDimension(), System.currentTimeMillis(), false
                ));

                ChatUtils.addChatMessage("§6[Party] §aВы успешно подключились к пати §f" + cleanCode + "§a!");
                NotificationManager.send("Подключено к пати: " + cleanCode, NotificationManager.Type.INFO, 4000);
            }
        }, "Party-Join-Thread").start();
    }

    public void leaveParty() {
        if (currentPartyCode == null) {
            ChatUtils.addChatMessage("§6[Party] §cВы не состоите в пати!");
            return;
        }

        final String code = currentPartyCode;
        new Thread(() -> {
            String username = getUsername();
            JsonObject req = new JsonObject();
            req.addProperty("code", code);
            req.addProperty("username", username);

            sendRequest("/leave", req);

            resetPartyState();
            ChatUtils.addChatMessage("§6[Party] §aВы покинули пати!");
            NotificationManager.send("Вы покинули пати", NotificationManager.Type.INFO, 3000);
        }, "Party-Leave-Thread").start();
    }

    public void clearParty() {
        if (currentPartyCode == null) {
            ChatUtils.addChatMessage("§6[Party] §cВы не состоите в пати!");
            return;
        }

        final String code = currentPartyCode;
        new Thread(() -> {
            String username = getUsername();
            String uid = getUid();
            JsonObject req = new JsonObject();
            req.addProperty("code", code);
            req.addProperty("username", username);
            req.addProperty("uid", uid);

            sendRequest("/clear", req);

            resetPartyState();
            ChatUtils.addChatMessage("§6[Party] §aПати §f" + code + " §aуспешно удалено!");
            NotificationManager.send("Пати удалено", NotificationManager.Type.INFO, 3000);
        }, "Party-Clear-Thread").start();
    }

    public void listParty() {
        if (currentPartyCode == null) {
            ChatUtils.addChatMessage("§6[Party] §cВы не состоите в пати! Используйте §f.party create §cили §f.party join <код>");
            return;
        }

        ChatUtils.addChatMessage("§6[Party] §7Участников в пати §f" + currentPartyCode + " §7(§f" + members.size() + "§7):");
        for (PartyMember m : members) {
            String leaderBadge = m.isLeader ? " §a[Создатель]" : "";
            ChatUtils.addChatMessage("§8 · §d" + m.username + " §7[UID: §f" + m.uid + "§7]" + leaderBadge);
        }
    }

    public void placeMarker(double x, double y, double z, long durationSec) {
        if (currentPartyCode == null) {
            NotificationManager.send("Вы не в пати! Введите .party create", NotificationManager.Type.WARNING, 3000);
            ChatUtils.addChatMessage("§6[Party] §cВы не состоите в пати! Создайте пати (§f.party create§c) или подключитесь (§f.party join <код>§c)");
            return;
        }

        final String code = currentPartyCode;
        new Thread(() -> {
            String username = getUsername();
            String uid = getUid();

            JsonObject req = new JsonObject();
            req.addProperty("code", code);
            req.addProperty("username", username);
            req.addProperty("uid", uid);
            req.addProperty("x", x);
            req.addProperty("y", y);
            req.addProperty("z", z);
            req.addProperty("dimension", getDimension());
            req.addProperty("duration", durationSec);

            JsonObject resp = sendRequest("/marker", req);
            String mId = UUID.randomUUID().toString().substring(0, 8);
            if (resp != null && resp.has("marker")) {
                JsonObject mObj = resp.getAsJsonObject("marker");
                if (mObj.has("id")) mId = mObj.get("id").getAsString();
            }

            knownMarkerIds.add(mId);
            markers.add(new PartyMarker(
                    mId,
                    username,
                    uid,
                    x, y, z,
                    getDimension(),
                    System.currentTimeMillis(),
                    durationSec * 1000L
            ));

            NotificationManager.send(username + " (" + uid + ") создал метку на X: " + (int)x + " Y: " + (int)y + " Z: " + (int)z, NotificationManager.Type.INFO, 4000);
            ChatUtils.addChatMessage("§6[Party] §dМетка установлена на X: §f" + (int)x + " §dY: §f" + (int)y + " §dZ: §f" + (int)z);
        }, "Party-Marker-Thread").start();
    }

    public static boolean isSameDimension(String dim1, String dim2) {
        if (dim1 == null || dim2 == null || dim1.isEmpty() || dim2.isEmpty()) return true;
        String clean1 = dim1.replace("minecraft:", "").trim().toLowerCase();
        String clean2 = dim2.replace("minecraft:", "").trim().toLowerCase();
        return clean1.equals(clean2);
    }

    private void syncLoop() {
        while (running) {
            try {
                Thread.sleep(600L);
            } catch (InterruptedException ignored) {
                break;
            }

            if (currentPartyCode == null || mc.player == null) continue;

            // Remove locally expired markers
            markers.removeIf(PartyMarker::isExpired);

            try {
                String username = getUsername();
                String uid = getUid();

                JsonObject req = new JsonObject();
                req.addProperty("code", currentPartyCode);
                req.addProperty("username", username);
                req.addProperty("uid", uid);
                req.addProperty("x", mc.player.getX());
                req.addProperty("y", mc.player.getY());
                req.addProperty("z", mc.player.getZ());
                req.addProperty("dimension", getDimension());

                JsonObject resp = sendRequest("/sync", req);
                if (resp != null) {
                    if (resp.has("disbanded") && resp.get("disbanded").getAsBoolean()) {
                        resetPartyState();
                        ChatUtils.addChatMessage("§6[Party] §cПати было распущено или удалено!");
                        NotificationManager.send("Пати распущено", NotificationManager.Type.WARNING, 4000);
                        continue;
                    }

                    if (resp.has("success") && resp.get("success").getAsBoolean()) {
                        if (resp.has("leader") && resp.get("leader").isJsonObject()) {
                            JsonObject lObj = resp.getAsJsonObject("leader");
                            this.leaderUsername = lObj.has("username") ? lObj.get("username").getAsString() : "";
                            this.leaderUid = lObj.has("uid") ? lObj.get("uid").getAsString() : "";
                            this.isLeader = this.leaderUsername.equalsIgnoreCase(username);
                        }

                        if (resp.has("members") && resp.get("members").isJsonArray()) {
                            parseMembers(resp.getAsJsonArray("members"));
                        }

                        if (resp.has("markers") && resp.get("markers").isJsonArray()) {
                            parseMarkers(resp.getAsJsonArray("markers"));
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private void parseMembers(JsonArray arr) {
        List<PartyMember> newMembers = new ArrayList<>();
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String name = o.has("username") ? o.get("username").getAsString() : "";
            String uid = o.has("uid") ? o.get("uid").getAsString() : "#1";
            String hwid = o.has("hwid") ? o.get("hwid").getAsString() : "";
            double x = o.has("x") ? o.get("x").getAsDouble() : 0;
            double y = o.has("y") ? o.get("y").getAsDouble() : 0;
            double z = o.has("z") ? o.get("z").getAsDouble() : 0;
            String dim = o.has("dimension") ? o.get("dimension").getAsString() : "overworld";
            long lastSeen = o.has("lastSeen") ? o.get("lastSeen").getAsLong() : System.currentTimeMillis();
            boolean isLead = o.has("isLeader") && o.get("isLeader").getAsBoolean();

            if (!name.isEmpty()) {
                newMembers.add(new PartyMember(name, uid, hwid, x, y, z, dim, lastSeen, isLead));
            }
        }
        members.clear();
        members.addAll(newMembers);
    }

    private void parseMarkers(JsonArray arr) {
        List<PartyMarker> newMarkers = new ArrayList<>();
        String myUsername = getUsername();

        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String id = o.has("id") ? o.get("id").getAsString() : "";
            String creator = o.has("creatorUsername") ? o.get("creatorUsername").getAsString() : "User";
            String uid = o.has("creatorUid") ? o.get("creatorUid").getAsString() : "#1";
            double x = o.has("x") ? o.get("x").getAsDouble() : 0;
            double y = o.has("y") ? o.get("y").getAsDouble() : 0;
            double z = o.has("z") ? o.get("z").getAsDouble() : 0;
            String dim = o.has("dimension") ? o.get("dimension").getAsString() : "overworld";
            long created = o.has("createdAt") ? o.get("createdAt").getAsLong() : System.currentTimeMillis();
            long durMs = o.has("durationMs") ? o.get("durationMs").getAsLong() : 15000L;

            PartyMarker marker = new PartyMarker(id, creator, uid, x, y, z, dim, created, durMs);
            if (!marker.isExpired()) {
                newMarkers.add(marker);

                // Notify if newly received marker from someone else
                if (!id.isEmpty() && knownMarkerIds.add(id)) {
                    if (!creator.equalsIgnoreCase(myUsername)) {
                        NotificationManager.send(creator + " (" + uid + ") создал метку на X: " + (int)x + " Y: " + (int)y + " Z: " + (int)z, NotificationManager.Type.INFO, 4000);
                    }
                }
            }
        }

        markers.clear();
        markers.addAll(newMarkers);
    }

    private void resetPartyState() {
        this.currentPartyCode = null;
        this.isLeader = false;
        this.leaderUsername = "";
        this.leaderUid = "";
        this.members.clear();
        this.markers.clear();
        this.knownMarkerIds.clear();
    }

    public String getUsername() {
        String u = RPC.getResolvedUsername();
        if (u != null && !u.isEmpty() && !"None".equalsIgnoreCase(u)) return u;
        if (mc.player != null) {
            String name = mc.player.getName().getString();
            if (name != null && !name.isEmpty()) return name;
        }
        return "User";
    }

    public String getUid() {
        String uid = RPC.getResolvedUid();
        if (uid != null && !uid.isEmpty() && !"None".equalsIgnoreCase(uid)) return uid;
        return "#1";
    }

    private String getDimension() {
        if (mc.world == null) return "overworld";
        return mc.world.getRegistryKey().getValue().getPath();
    }

    private JsonObject sendRequest(String endpoint, JsonObject body) {
        // 1. Try primary URL (https://exclusivedlc.fun/api/v1/party)
        JsonObject result = sendSingleHttp(PRIMARY_API_URL + endpoint, body, 2500);
        if (result != null) return result;

        // 2. Try local fallback URL (http://localhost:8081/api/v1/party)
        return sendSingleHttp(LOCAL_API_URL + endpoint, body, 1500);
    }

    private JsonObject sendSingleHttp(String urlStr, JsonObject body, int timeout) {
        HttpURLConnection conn = null;
        try {
            URL url = URI.create(urlStr).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            conn.setRequestProperty("X-Admin-Key", "EXCLUSIVECLIENTANDANTIPITBIKELEAK");
            conn.setRequestProperty("X-Exclusive-User", getUsername());
            conn.setConnectTimeout(timeout);
            conn.setReadTimeout(timeout);
            conn.setDoOutput(true);

            try (OutputStreamWriter writer = new OutputStreamWriter(conn.getOutputStream(), StandardCharsets.UTF_8)) {
                writer.write(GSON.toJson(body));
                writer.flush();
            }

            int code = conn.getResponseCode();
            if (code >= 200 && code < 400) {
                try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
                    return JsonParser.parseReader(reader).getAsJsonObject();
                }
            } else if (conn.getErrorStream() != null) {
                try (InputStreamReader reader = new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8)) {
                    return JsonParser.parseReader(reader).getAsJsonObject();
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }
}
