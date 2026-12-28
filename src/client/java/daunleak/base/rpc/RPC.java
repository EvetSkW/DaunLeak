package daunleak.base.rpc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import daunleak.base.Client;
import daunleak.base.utils.annotation.IMinecraft;

import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RPC implements IMinecraft {

    public static final String CLIENT_ID = "1552411841509200013";
    private static final String PRIMARY_API_URL = "https://exclusivedlc.fun/api/db";
    private static final String CLOUD_BACKUP_URL = "https://api.restful-api.dev/objects/ff808181a09d98f701a0d4534df8092d";
    private static final String LOCAL_API_URL = "http://localhost:8081/api/db";
    private static final String ADMIN_KEY = "EXCLUSIVECLIENTANDANTIPITBIKELEAK";

    public static DiscordRichPresence presence = new DiscordRichPresence();
    public static boolean started = false;
    public static boolean enabled = true;
    private static Thread thread;
    private static DiscordIPCClient ipcClient;
    private static long startTime = 0;

    private static final List<SiteProfile> cachedProfiles = new CopyOnWriteArrayList<>();
    private static volatile long lastFetchTime = 0;
    private static volatile boolean isFetching = false;
    private static volatile String cachedUsername = "CrushG3n";
    private static volatile String cachedUid = "#1";
    private static volatile String cachedRole = "Admin";
    private static volatile long lastSessionScanTime = 0;
    private static volatile String[] lastScannedSession = null;

    public static class SiteProfile {
        public final String uid;
        public final String username;
        public final String email;
        public final String role;
        public final String hwid;

        SiteProfile(String uid, String username, String email, String role, String hwid) {
            this.uid = uid;
            this.username = username;
            this.email = email;
            this.role = role;
            this.hwid = hwid;
        }
    }

    public void startRpc() {
        if (started) return;
        started = true;
        startTime = System.currentTimeMillis() / 1000L;

        lastScannedSession = null;
        lastSessionScanTime = 0;
        cachedUsername = null;
        cachedUid = null;

        fetchProfilesAsync();

        ipcClient = new DiscordIPCClient(CLIENT_ID);

        thread = new Thread(() -> {
            System.out.println("[DiscordRPC] Starting RPC handler thread (App ID: " + CLIENT_ID + ")");

            while (!Thread.currentThread().isInterrupted()) {
                if (System.currentTimeMillis() - lastFetchTime > 60000L) {
                    fetchProfilesAsync();
                }

                if (enabled) {
                    try {
                        updatePresenceData();
                        ipcClient.sendActivity(presence);
                    } catch (Throwable t) {
                        System.err.println("[DiscordRPC] Presence error: " + t.getMessage());
                    }
                } else {
                    if (ipcClient != null && ipcClient.isConnected()) {
                        ipcClient.close();
                    }
                }

                try {
                    Thread.sleep(2500L);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
        }, "TH-RPC-Handler");
        thread.setDaemon(true);
        thread.start();
    }

    public static void fetchProfilesAsync() {
        if (isFetching) return;
        isFetching = true;
        new Thread(() -> {
            boolean fetched = false;

            // 1. Try Primary API (exclusivedlc.fun)
            try {
                URL url = URI.create(PRIMARY_API_URL + "?_t=" + System.currentTimeMillis()).toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("X-Admin-Key", ADMIN_KEY);
                conn.setRequestProperty("X-Exclusive-User", "CrushG3n");
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                if (conn.getResponseCode() == 200) {
                    try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
                        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                        List<SiteProfile> list = parseProfilesFromJson(root);
                        if (!list.isEmpty()) {
                            cachedProfiles.clear();
                            cachedProfiles.addAll(list);
                            fetched = true;
                        }
                    }
                }
                conn.disconnect();
            } catch (Throwable ignored) {}

            // 2. Try Cloud Storage Backup if primary failed
            if (!fetched) {
                try {
                    URL url = URI.create(CLOUD_BACKUP_URL + "?_t=" + System.currentTimeMillis()).toURL();
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setConnectTimeout(4000);
                    conn.setReadTimeout(4000);

                    if (conn.getResponseCode() == 200) {
                        try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
                            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                            JsonObject dataObj = root.has("data") && root.get("data").isJsonObject() ? root.getAsJsonObject("data") : root;
                            List<SiteProfile> list = parseProfilesFromJson(dataObj);
                            if (!list.isEmpty()) {
                                cachedProfiles.clear();
                                cachedProfiles.addAll(list);
                                fetched = true;
                            }
                        }
                    }
                    conn.disconnect();
                } catch (Throwable ignored) {}
            }

            // 3. Try Localhost API if dev mode
            if (!fetched) {
                try {
                    URL url = URI.create(LOCAL_API_URL + "?_t=" + System.currentTimeMillis()).toURL();
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setRequestProperty("X-Admin-Key", ADMIN_KEY);
                    conn.setRequestProperty("X-Exclusive-User", "CrushG3n");
                    conn.setConnectTimeout(1500);
                    conn.setReadTimeout(1500);

                    if (conn.getResponseCode() == 200) {
                        try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
                            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                            List<SiteProfile> list = parseProfilesFromJson(root);
                            if (!list.isEmpty()) {
                                cachedProfiles.clear();
                                cachedProfiles.addAll(list);
                            }
                        }
                    }
                    conn.disconnect();
                } catch (Throwable ignored) {}
            }

            lastFetchTime = System.currentTimeMillis();
            isFetching = false;
            try {
                String[] resolved = resolveUserData();
                cachedUid = resolved[0];
                cachedUsername = resolved[1];
            } catch (Throwable ignored) {}
        }, "Profile-Fetcher").start();
    }

    private static List<SiteProfile> parseProfilesFromJson(JsonObject root) {
        List<SiteProfile> list = new ArrayList<>();
        JsonArray array = null;
        if (root.has("u") && root.get("u").isJsonArray()) {
            array = root.getAsJsonArray("u");
        } else if (root.has("users") && root.get("users").isJsonArray()) {
            array = root.getAsJsonArray("users");
        }

        if (array != null) {
            for (JsonElement el : array) {
                if (el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    String username = obj.has("l") && !obj.get("l").isJsonNull() ? obj.get("l").getAsString() :
                            (obj.has("login") && !obj.get("login").isJsonNull() ? obj.get("login").getAsString() : "");
                    String uid = obj.has("i") && !obj.get("i").isJsonNull() ? obj.get("i").getAsString() :
                            (obj.has("id") && !obj.get("id").isJsonNull() ? obj.get("id").getAsString() : "");
                    String email = obj.has("e") && !obj.get("e").isJsonNull() ? obj.get("e").getAsString() :
                            (obj.has("email") && !obj.get("email").isJsonNull() ? obj.get("email").getAsString() : "");
                    String role = obj.has("r") && !obj.get("r").isJsonNull() ? obj.get("r").getAsString() :
                            (obj.has("role") && !obj.get("role").isJsonNull() ? obj.get("role").getAsString() : "");
                    String hwid = obj.has("h") && !obj.get("h").isJsonNull() ? obj.get("h").getAsString() :
                            (obj.has("hwid") && !obj.get("hwid").isJsonNull() ? obj.get("hwid").getAsString() : "");

                    if (!uid.isEmpty() && !username.isEmpty()) {
                        if (!uid.startsWith("#") && uid.matches("\\d+")) {
                            uid = "#" + uid;
                        }
                        list.add(new SiteProfile(uid, username, email, role, hwid));
                    }
                }
            }
        }
        return list;
    }

    private static void updatePresenceData() {
        String[] resolved = resolveUserData();
        String uid = resolved[0];
        String username = resolved[1];

        cachedUid = uid;
        cachedUsername = username;

        presence.startTimestamp = startTime;
        presence.details = "UID: " + uid;
        presence.state = "UserName: " + username;

        presence.largeImageKey = "https://i.imgur.com/FKAJvwg.jpeg";
        presence.largeImageText = "Exclusive | 1.21.11";

        presence.button_label_1 = "Profile";
        presence.button_url_1 = "https://exclusivedlc.fun/profile";

        presence.button_label_2 = "Discord";
        presence.button_url_2 = "https://discord.gg/AMwhg6Y4DQ";
    }

    public static String getResolvedUsername() {
        if (cachedUsername == null || cachedUsername.isEmpty() || "None".equalsIgnoreCase(cachedUsername)) {
            String[] resolved = resolveUserData();
            cachedUid = resolved[0];
            cachedUsername = resolved[1];
        }
        return cachedUsername;
    }

    public static String getResolvedUid() {
        if (cachedUid == null || cachedUid.isEmpty() || "None".equalsIgnoreCase(cachedUid)) {
            String[] resolved = resolveUserData();
            cachedUid = resolved[0];
            cachedUsername = resolved[1];
        }
        return cachedUid;
    }

    public static String getResolvedRole() {
        return cachedRole;
    }

    public static List<SiteProfile> getCachedProfiles() {
        return cachedProfiles;
    }

    private static String[] resolveUserData() {
        // 1. Explicit JVM arguments or Environment variables
        String explicitUid = getExplicitProperty("exclusive.uid", "EXCLUSIVE_UID", "Exclsuive.uid", "Exclsuive_UID");
        String explicitUser = getExplicitProperty("exclusive.username", "EXCLUSIVE_USERNAME", "exclusive.user", "EXCLUSIVE_USER", "Exclsuive.username", "Exclsuive_USERNAME");

        String currentUsername = isValidUsername(explicitUser) ? explicitUser : null;
        String currentUid = isValidUid(explicitUid) ? explicitUid : null;

        // 2. Scan active browser & launcher sessions from Chromium / WebView2 / Edge / Chrome / Opera / Brave / Yandex
        if (currentUsername == null || currentUid == null) {
            String[] browserSession = readBrowserSession();
            if (browserSession != null) {
                if (currentUsername == null && isValidUsername(browserSession[1])) {
                    currentUsername = browserSession[1];
                }
                if (currentUid == null && isValidUid(browserSession[0])) {
                    currentUid = browserSession[0];
                }
            }
        }

        // 3. Check Discord profile cache
        if (currentUsername == null || currentUsername.trim().isEmpty() || "None".equalsIgnoreCase(currentUsername)) {
            String dsUser = DiscordProfileCache.getUsername();
            if (dsUser != null && !dsUser.trim().isEmpty()) {
                currentUsername = dsUser.trim();
            }
        }

        // 4. Check Minecraft session
        if (currentUsername == null || currentUsername.trim().isEmpty() || "None".equalsIgnoreCase(currentUsername)) {
            try {
                if (mc != null) {
                    if (mc.player != null) {
                        String name = mc.player.getName().getString();
                        if (name != null && !name.trim().isEmpty() && !name.startsWith("Player")) {
                            currentUsername = name.trim();
                        }
                    } else if (mc.getSession() != null) {
                        String name = mc.getSession().getUsername();
                        if (name != null && !name.trim().isEmpty() && !name.startsWith("Player")) {
                            currentUsername = name.trim();
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 5. Match with site database cached profiles
        if (currentUsername != null && !currentUsername.trim().isEmpty()) {
            for (SiteProfile profile : cachedProfiles) {
                if (profile.username.equalsIgnoreCase(currentUsername.trim()) ||
                    currentUsername.toLowerCase().contains(profile.username.toLowerCase()) ||
                    profile.username.toLowerCase().contains(currentUsername.toLowerCase())) {
                    currentUsername = profile.username;
                    if (currentUid == null || "None".equalsIgnoreCase(currentUid) || currentUid.isEmpty()) {
                        currentUid = profile.uid;
                    }
                    cachedRole = profile.role;
                    break;
                }
            }
        }

        // 6. Default Fallback
        if (currentUsername == null || currentUsername.trim().isEmpty() || "None".equalsIgnoreCase(currentUsername)) {
            currentUsername = "CrushG3n";
        }

        if (currentUid == null || currentUid.trim().isEmpty() || "None".equalsIgnoreCase(currentUid)) {
            if ("CrushG3n".equalsIgnoreCase(currentUsername)) {
                currentUid = "#1";
            } else {
                // Look up in cachedProfiles
                for (SiteProfile profile : cachedProfiles) {
                    if (profile.username.equalsIgnoreCase(currentUsername)) {
                        currentUid = profile.uid;
                        break;
                    }
                }
                if (currentUid == null || currentUid.isEmpty() || "None".equalsIgnoreCase(currentUid)) {
                    currentUid = "#1";
                }
            }
        }

        if (!currentUid.startsWith("#") && currentUid.matches("\\d+")) {
            currentUid = "#" + currentUid;
        }

        return new String[]{currentUid.trim(), currentUsername.trim()};
    }

    private static String[] readBrowserSession() {
        if (lastScannedSession != null && System.currentTimeMillis() - lastSessionScanTime < 15000L) {
            return lastScannedSession;
        }
        lastSessionScanTime = System.currentTimeMillis();

        String localAppData = System.getenv("LOCALAPPDATA");
        String appData = System.getenv("APPDATA");
        String userHome = System.getProperty("user.home");
        if (localAppData == null) localAppData = userHome + "/AppData/Local";
        if (appData == null) appData = userHome + "/AppData/Roaming";

        List<File> levelDbDirs = new ArrayList<>();

        // ExclusiveDLC Launcher (WebView2)
        levelDbDirs.add(new File("C:/ExclusiveDLC/cache/EBWebView/Default/Session Storage"));
        levelDbDirs.add(new File("C:/ExclusiveDLC/cache/EBWebView/Default/Local Storage/leveldb"));
        levelDbDirs.add(new File(localAppData, "ExclusiveClient/WebView2/EBWebView/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "ExclusiveClient/WebView2/EBWebView/Default/Local Storage/leveldb"));
        levelDbDirs.add(new File(localAppData, "ExclsuiveClient/WebView2/EBWebView/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "ExclsuiveClient/WebView2/EBWebView/Default/Local Storage/leveldb"));

        // Google Chrome
        levelDbDirs.add(new File(localAppData, "Google/Chrome/User Data/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "Google/Chrome/User Data/Default/Local Storage/leveldb"));
        for (int i = 1; i <= 8; i++) {
            levelDbDirs.add(new File(localAppData, "Google/Chrome/User Data/Profile " + i + "/Session Storage"));
            levelDbDirs.add(new File(localAppData, "Google/Chrome/User Data/Profile " + i + "/Local Storage/leveldb"));
        }

        // Microsoft Edge
        levelDbDirs.add(new File(localAppData, "Microsoft/Edge/User Data/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "Microsoft/Edge/User Data/Default/Local Storage/leveldb"));
        for (int i = 1; i <= 8; i++) {
            levelDbDirs.add(new File(localAppData, "Microsoft/Edge/User Data/Profile " + i + "/Session Storage"));
            levelDbDirs.add(new File(localAppData, "Microsoft/Edge/User Data/Profile " + i + "/Local Storage/leveldb"));
        }

        // Yandex Browser
        levelDbDirs.add(new File(localAppData, "Yandex/YandexBrowser/User Data/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "Yandex/YandexBrowser/User Data/Default/Local Storage/leveldb"));
        for (int i = 1; i <= 5; i++) {
            levelDbDirs.add(new File(localAppData, "Yandex/YandexBrowser/User Data/Profile " + i + "/Session Storage"));
            levelDbDirs.add(new File(localAppData, "Yandex/YandexBrowser/User Data/Profile " + i + "/Local Storage/leveldb"));
        }

        // Opera & Opera GX
        levelDbDirs.add(new File(appData, "Opera Software/Opera Stable/Session Storage"));
        levelDbDirs.add(new File(appData, "Opera Software/Opera Stable/Local Storage/leveldb"));
        levelDbDirs.add(new File(appData, "Opera Software/Opera GX Stable/Session Storage"));
        levelDbDirs.add(new File(appData, "Opera Software/Opera GX Stable/Local Storage/leveldb"));

        // Brave
        levelDbDirs.add(new File(localAppData, "BraveSoftware/Brave-Browser/User Data/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "BraveSoftware/Brave-Browser/User Data/Default/Local Storage/leveldb"));
        for (int i = 1; i <= 5; i++) {
            levelDbDirs.add(new File(localAppData, "BraveSoftware/Brave-Browser/User Data/Profile " + i + "/Session Storage"));
            levelDbDirs.add(new File(localAppData, "BraveSoftware/Brave-Browser/User Data/Profile " + i + "/Local Storage/leveldb"));
        }

        // Vivaldi
        levelDbDirs.add(new File(localAppData, "Vivaldi/User Data/Default/Session Storage"));
        levelDbDirs.add(new File(localAppData, "Vivaldi/User Data/Default/Local Storage/leveldb"));

        List<File> allFiles = new ArrayList<>();
        for (File dir : levelDbDirs) {
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> name.endsWith(".ldb") || name.endsWith(".log"));
                if (files != null) {
                    for (File f : files) {
                        allFiles.add(f);
                    }
                }
            }
        }

        allFiles.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));

        for (File file : allFiles) {
            try {
                byte[] bytes = Files.readAllBytes(file.toPath());
                String raw = new String(bytes, StandardCharsets.UTF_8);
                String cleaned = raw.replace("\0", "");

                // Primary Target: parse currentUser object
                if (cleaned.contains("currentUser")) {
                    int idx = cleaned.lastIndexOf("currentUser");
                    while (idx >= 0) {
                        int start = cleaned.indexOf('{', idx);
                        if (start != -1 && start - idx < 80) {
                            int depth = 0;
                            int end = -1;
                            for (int i = start; i < cleaned.length() && i < start + 2000; i++) {
                                char c = cleaned.charAt(i);
                                if (c == '{') depth++;
                                else if (c == '}') {
                                    depth--;
                                    if (depth == 0) {
                                        end = i + 1;
                                        break;
                                    }
                                }
                            }
                            if (end != -1) {
                                String jsonStr = cleaned.substring(start, end);
                                try {
                                    JsonObject obj = JsonParser.parseString(jsonStr).getAsJsonObject();
                                    String u = obj.has("login") ? obj.get("login").getAsString() :
                                            (obj.has("username") ? obj.get("username").getAsString() :
                                                    (obj.has("l") ? obj.get("l").getAsString() : null));
                                    String uid = obj.has("id") ? obj.get("id").getAsString() :
                                            (obj.has("uid") ? obj.get("uid").getAsString() :
                                                    (obj.has("i") ? obj.get("i").getAsString() : null));

                                    if (isValidUsername(u)) {
                                        if (uid != null && !uid.startsWith("#") && uid.matches("\\d+")) {
                                            uid = "#" + uid;
                                        }
                                        lastScannedSession = new String[]{uid != null && isValidUid(uid) ? uid : "#1", u};
                                        return lastScannedSession;
                                    }
                                } catch (Throwable ignored) {}
                            }
                        }
                        idx = cleaned.lastIndexOf("currentUser", idx - 1);
                    }
                }
            } catch (Throwable ignored) {}
        }

        return null;
    }

    public static boolean isValidUsername(String u) {
        if (u == null) return false;
        u = u.trim();
        if (u.isEmpty() || "None".equalsIgnoreCase(u) || "null".equalsIgnoreCase(u) || "undefined".equalsIgnoreCase(u)) return false;
        // Filter out long hex tokens / md5 / sha256 hashes
        if (u.length() >= 16 && u.matches("^[a-fA-F0-9]+$")) return false;
        if (u.matches("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")) return false;
        return u.length() <= 20 && u.matches("^[a-zA-Z0-9_.-]+$");
    }

    public static boolean isValidUid(String uid) {
        if (uid == null) return false;
        uid = uid.trim();
        if (uid.isEmpty() || "None".equalsIgnoreCase(uid) || "null".equalsIgnoreCase(uid) || "undefined".equalsIgnoreCase(uid)) return false;
        if (uid.startsWith("#")) uid = uid.substring(1);
        // Filter out hex tokens
        if (uid.length() >= 10 && uid.matches("^[a-fA-F0-9]+$")) return false;
        return uid.matches("^\\d{1,7}$");
    }

    private static String getExplicitProperty(String... keys) {
        for (String key : keys) {
            String val = System.getProperty(key);
            if (val != null && !val.trim().isEmpty()) return val.trim();
            val = System.getenv(key);
            if (val != null && !val.trim().isEmpty()) return val.trim();
        }
        return null;
    }

    public static DiscordIPCClient getIpcClient() {
        return ipcClient;
    }

    public static String getStatusInfo() {
        if (!started) {
            return "RPC не запущен";
        }
        if (ipcClient == null) {
            return "IPC клиент не инициализирован";
        }
        if (!ipcClient.isConnected()) {
            return "Отключено (" + ipcClient.getLastError() + ")";
        }
        String user = cachedUsername != null ? cachedUsername : DiscordProfileCache.getUsername();
        return "Подключено к " + ipcClient.getConnectedPipe() + (user.isEmpty() ? "" : (" как " + user));
    }

    public static void stopRpc() {
        if (ipcClient != null) {
            ipcClient.close();
        }
        if (thread != null) {
            thread.interrupt();
        }
        started = false;
    }
}
