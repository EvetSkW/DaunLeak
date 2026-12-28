/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.GsonBuilder
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.network.AbstractClientPlayerEntity
 *  net.minecraft.entity.Entity
 *  net.minecraft.util.math.BlockPos
 *  net.minecraft.util.math.Direction
 */
package dev.pulse.cosmetics;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pulse.cosmetics.CosmeticCatalog;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticDisplaySettings;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticSelection;
import dev.pulse.cosmetics.GraffitiManager;
import dev.pulse.cosmetics.SharedWorldKey;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class PulseOnlineCosmetics {
    private static final PulseOnlineCosmetics INSTANCE = new PulseOnlineCosmetics();
    private static final String DEFAULT_API = "https://phazeclient.ru";
    private static final String GAME_VERSION = FabricLoader.getInstance().getModContainer("minecraft").map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
    private static final long QUERY_FALLBACK_MS = 600000L;
    private static final long JOIN_NETWORK_DELAY_MS = 3000L;
    private static final int EVENT_READ_TIMEOUT_MS = 40000;
    private static final int MAX_QUERY_PLAYERS = 200;
    private static final String[] SYNC_CATEGORIES = new String[]{"WINGS", "CAPE", "HAT", "BODYWEAR", "PET"};
    private final ScheduledExecutorService io = Executors.newScheduledThreadPool(3, r -> {
        Thread thread = new Thread(r, "pulse-online-cosmetics");
        thread.setDaemon(true);
        return thread;
    });
    private final ExecutorService connectionCloser = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "pulse-online-connection-closer");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<UUID, RemoteSelection> remote = new ConcurrentHashMap<UUID, RemoteSelection>();
    private final AtomicBoolean queryInFlight = new AtomicBoolean();
    private final AtomicBoolean graffitiQueryInFlight = new AtomicBoolean();
    private final AtomicReference<GraffitiQuery> pendingGraffitiQuery = new AtomicReference();
    private final AtomicBoolean eventLoopStarted = new AtomicBoolean();
    private final AtomicLong eventContextRevision = new AtomicLong();
    private final String clientId = PulseOnlineCosmetics.loadClientId();
    private final String apiBase = System.getProperty("pulse.cosmetics.api", "https://phazeclient.ru").replaceAll("/+$", "");
    private UUID localUuid;
    private Object contextWorld;
    private String cachedServerKey;
    private String cachedDimension;
    private volatile String cachedServerHost;
    private long onlineStartAt;
    private String rosterFingerprint = "";
    private long lastRosterCheck;
    private long lastQuery;
    private long nextHeartbeat;
    private volatile String graffitiContext = "";
    private volatile String renderServerKey;
    private volatile String renderDimension;
    private long lastGraffitiQuery;
    private volatile long lastCosmeticRevision;
    private volatile long lastGraffitiRevision;
    private volatile boolean forceRefresh = true;
    private volatile boolean publishOnJoin = true;
    private volatile String eventServerKey;
    private volatile String eventDimension;
    private volatile HttpURLConnection activeEventConnection;
    private ScheduledFuture<?> pendingPublish;

    public static PulseOnlineCosmetics getInstance() {
        return INSTANCE;
    }

    public String renderServerKey() {
        return this.renderServerKey;
    }

    public String renderDimension() {
        return this.renderDimension;
    }

    public void start() {
        if (this.eventLoopStarted.compareAndSet(false, true)) {
            this.io.execute(this::eventLoop);
        }
    }

    public void tick(MinecraftClient client) {
        boolean rosterChanged;
        if (client == null || client.player == null || client.world == null) {
            this.localUuid = null;
            this.rosterFingerprint = "";
            this.remote.clear();
            this.graffitiContext = "";
            this.renderServerKey = null;
            this.renderDimension = null;
            this.publishOnJoin = true;
            this.onlineStartAt = 0L;
            this.contextWorld = null;
            this.cachedServerKey = null;
            this.cachedDimension = null;
            this.cachedServerHost = null;
            this.updateEventContext(null, null);
            return;
        }
        long now = System.currentTimeMillis();
        UUID current = client.player.getUuid();
        if (!current.equals(this.localUuid)) {
            this.localUuid = current;
            this.rosterFingerprint = "";
            this.publishOnJoin = true;
            this.forceRefresh = true;
            this.onlineStartAt = now + 3000L;
            this.nextHeartbeat = this.onlineStartAt + 2000L;
        }
        if (now < this.onlineStartAt) {
            return;
        }
        this.start();
        if (this.publishOnJoin) {
            this.publishOnJoin = false;
            this.publishLocalState();
        }
        if (now >= this.nextHeartbeat) {
            this.nextHeartbeat = now + ThreadLocalRandom.current().nextLong(75000L, 105001L);
            this.io.execute(this::postHeartbeat);
        }
        if (!this.forceRefresh && now - this.lastRosterCheck < 2000L) {
            return;
        }
        this.lastRosterCheck = now;
        List<UUID> players = this.loadedPlayerUuids(client);
        String fingerprint = players.toString();
        boolean bl = rosterChanged = !fingerprint.equals(this.rosterFingerprint);
        if (this.forceRefresh || rosterChanged || now - this.lastQuery >= 600000L) {
            this.forceRefresh = false;
            this.rosterFingerprint = fingerprint;
            this.query(players);
            if (rosterChanged) {
                this.io.schedule(() -> {
                    this.forceRefresh = true;
                    return true;
                }, 2L, TimeUnit.SECONDS);
            }
        }
        if (this.contextWorld != client.world) {
            this.contextWorld = client.world;
            this.cachedServerKey = SharedWorldKey.get(client);
            this.cachedDimension = SharedWorldKey.dimension(client);
            this.cachedServerHost = SharedWorldKey.serverAddress(client);
            this.nextHeartbeat = Math.min(this.nextHeartbeat, now + 1000L);
        }
        String serverKey = this.cachedServerKey;
        String dimension = this.cachedDimension;
        this.renderServerKey = serverKey;
        this.renderDimension = dimension;
        this.updateEventContext(serverKey, dimension);
        String context = String.valueOf(serverKey) + "|" + dimension;
        if (!(serverKey == null || dimension == null || context.equals(this.graffitiContext) && now - this.lastGraffitiQuery < 600000L)) {
            this.graffitiContext = context;
            this.queryGraffiti(serverKey, dimension);
        }
    }

    public synchronized void publishLocalState() {
        if (this.pendingPublish != null) {
            this.pendingPublish.cancel(false);
        }
        this.pendingPublish = this.io.schedule(this::postLocalState, 150L, TimeUnit.MILLISECONDS);
    }

    public static boolean isFriend(AbstractClientPlayerEntity player) {
        if (player == null) {
            return false;
        }
        try {
            daunleak.base.module.impl.render.Cosmetics mod = daunleak.base.module.impl.render.Cosmetics.getInstance();
            if (mod != null && !mod.pulseFriends.getValue()) {
                return false;
            }
            if (daunleak.base.Client.get() != null && daunleak.base.Client.get().friendManager() != null) {
                if (player.getName() != null && daunleak.base.Client.get().friendManager().isFriend(player.getName().getString())) {
                    return true;
                }
                if (player.getGameProfile() != null && player.getGameProfile().name() != null) {
                    if (daunleak.base.Client.get().friendManager().isFriend(player.getGameProfile().name())) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public CosmeticEntry entryForEntity(int entityId, CosmeticCategory category) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) {
            return null;
        }
        Entity entity = client.world.getEntityById(entityId);
        if (!(entity instanceof AbstractClientPlayerEntity)) {
            return null;
        }
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity)entity;
        if (player.isInvisible()) {
            return null;
        }
        if (player == client.player) {
            return CosmeticSelection.getEntry(category);
        }
        if (isFriend(player)) {
            return CosmeticSelection.getEntry(category);
        }
        return null;
    }

    public CosmeticEntry entryFor(UUID uuid, CosmeticCategory category) {
        if (uuid != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.world != null) {
                if (client.player != null && client.player.getUuid().equals(uuid)) {
                    return CosmeticSelection.getEntry(category);
                }
                Entity player = client.world.getPlayerByUuid(uuid);
                if (player instanceof AbstractClientPlayerEntity clientPlayer && isFriend(clientPlayer)) {
                    return CosmeticSelection.getEntry(category);
                }
            }
        }
        return null;
    }

    public void publishGraffiti(String action, String serverKey, String dimension, BlockPos pos, Direction face, int graffitiId) {
        if (serverKey == null || dimension == null || pos == null || face == null || this.localUuid == null) {
            return;
        }
        UUID playerUuid = this.localUuid;
        this.io.execute(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("clientId", this.clientId);
            body.addProperty("playerUuid", playerUuid.toString());
            body.addProperty("action", action);
            body.addProperty("serverKey", serverKey);
            body.addProperty("dimension", dimension);
            body.addProperty("x", (Number)pos.getX());
            body.addProperty("y", (Number)pos.getY());
            body.addProperty("z", (Number)pos.getZ());
            body.addProperty("face", face.asString());
            if ("upsert".equals(action)) {
                body.addProperty("graffitiId", (Number)graffitiId);
            }
            try {
                this.request("/api/graffiti/state", body);
            }
            catch (Throwable ignored) {
                this.lastGraffitiQuery = 0L;
                this.queryGraffiti(serverKey, dimension);
            }
        });
    }

    private void postHeartbeat() {
        MinecraftClient client = MinecraftClient.getInstance();
        JsonObject body = new JsonObject();
        body.addProperty("clientId", this.clientId);
        if (client != null && client.player != null) {
            body.addProperty("username", client.player.getName().getString());
        }
        body.addProperty("modVersion", "1.0.0");
        body.addProperty("gameVersion", GAME_VERSION);
        if (this.cachedServerHost != null) {
            body.addProperty("serverHost", this.cachedServerHost);
        }
        try {
            this.request("/api/pulse-cosmetics/heartbeat", body);
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private void postLocalState() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            this.publishOnJoin = true;
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("clientId", this.clientId);
        body.addProperty("playerUuid", client.player.getUuid().toString());
        body.addProperty("source", "pulse");
        body.addProperty("cosmetic", this.encodeLocal());
        body.addProperty("equipped", Boolean.valueOf(this.hasAnyLocalSelection()));
        try {
            this.request("/api/cosmetics/state", body);
        }
        catch (Throwable ignored) {
            this.publishOnJoin = true;
        }
    }

    private String encodeLocal() {
        return String.join((CharSequence)"|", Integer.toString(CosmeticSelection.get(CosmeticCategory.WINGS)), Integer.toString(CosmeticSelection.get(CosmeticCategory.CAPE)), Integer.toString(CosmeticSelection.get(CosmeticCategory.HAT)), Integer.toString(CosmeticSelection.get(CosmeticCategory.BODYWEAR)), Integer.toString(CosmeticSelection.get(CosmeticCategory.PET)));
    }

    private boolean hasAnyLocalSelection() {
        return CosmeticSelection.get(CosmeticCategory.WINGS) >= 0 || CosmeticSelection.get(CosmeticCategory.CAPE) >= 0 || CosmeticSelection.get(CosmeticCategory.HAT) >= 0 || CosmeticSelection.get(CosmeticCategory.BODYWEAR) >= 0 || CosmeticSelection.get(CosmeticCategory.PET) >= 0;
    }

    private void query(List<UUID> players) {
        if (players.isEmpty()) {
            this.remote.clear();
            return;
        }
        if (!this.queryInFlight.compareAndSet(false, true)) {
            return;
        }
        List<UUID> requested = List.copyOf(players);
        this.io.execute(() -> {
            try {
                JsonObject body = new JsonObject();
                JsonArray ids = new JsonArray();
                requested.forEach(uuid -> ids.add(uuid.toString()));
                body.add("playerUuids", (JsonElement)ids);
                JsonArray sources = new JsonArray();
                sources.add("pulse");
                body.add("sources", (JsonElement)sources);
                JsonArray states = this.request("/api/cosmetics/query", body).getAsJsonArray("states");
                HashSet<UUID> returned = new HashSet<UUID>();
                if (states != null) {
                    for (JsonElement element : states) {
                        JsonObject state;
                        if (!element.isJsonObject() || (state = element.getAsJsonObject()).has("source") && !"pulse".equals(state.get("source").getAsString())) continue;
                        UUID uuid2 = UUID.fromString(state.get("playerUuid").getAsString());
                        returned.add(uuid2);
                        this.putIfNewer(uuid2, PulseOnlineCosmetics.decode(state.get("cosmetic").getAsString(), state.get("equipped").getAsBoolean(), state.get("updatedAt").getAsLong()));
                    }
                }
                requested.stream().filter(uuid -> !returned.contains(uuid)).forEach(this.remote::remove);
                this.lastQuery = System.currentTimeMillis();
            }
            catch (Throwable throwable) {
            }
            finally {
                this.queryInFlight.set(false);
            }
        });
    }

    private void queryGraffiti(String serverKey, String dimension) {
        this.pendingGraffitiQuery.set(new GraffitiQuery(serverKey, dimension));
        this.startGraffitiQueryDrain();
    }

    private void startGraffitiQueryDrain() {
        if (!this.graffitiQueryInFlight.compareAndSet(false, true)) {
            return;
        }
        this.io.execute(() -> {
            try {
                GraffitiQuery query;
                while ((query = (GraffitiQuery)this.pendingGraffitiQuery.getAndSet(null)) != null) {
                    try {
                        GraffitiQuery currentQuery = query;
                        JsonObject body = new JsonObject();
                        body.addProperty("serverKey", currentQuery.serverKey());
                        body.addProperty("dimension", currentQuery.dimension());
                        JsonArray graffiti = this.request("/api/graffiti/query", body).getAsJsonArray("graffiti");
                        if (graffiti != null && graffiti.size() > 1000) {
                            JsonArray limited = new JsonArray();
                            for (int i = 0; i < 1000; ++i) {
                                limited.add(graffiti.get(i));
                            }
                            graffiti = limited;
                        }
                        JsonArray renderGraffiti = graffiti;
                        MinecraftClient client = MinecraftClient.getInstance();
                        if (client != null) {
                            client.execute(() -> GraffitiManager.replaceOnline(currentQuery.serverKey(), currentQuery.dimension(), renderGraffiti));
                        }
                        this.lastGraffitiQuery = System.currentTimeMillis();
                    }
                    catch (Throwable throwable) {}
                }
            }
            finally {
                this.graffitiQueryInFlight.set(false);
                if (this.pendingGraffitiQuery.get() != null) {
                    this.startGraffitiQueryDrain();
                }
            }
        });
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void eventLoop() {
        long retry = 2000L;
        while (!Thread.currentThread().isInterrupted()) {
            HttpURLConnection connection = null;
            long contextRevision = this.eventContextRevision.get();
            String subscribedServer = this.eventServerKey;
            String subscribedDimension = this.eventDimension;
            try {
                String path = "/api/events?clientId=" + URLEncoder.encode(this.clientId, StandardCharsets.UTF_8);
                if (subscribedServer != null && subscribedDimension != null) {
                    path = path + "&graffitiServerKey=" + URLEncoder.encode(subscribedServer, StandardCharsets.UTF_8) + "&graffitiDimension=" + URLEncoder.encode(subscribedDimension, StandardCharsets.UTF_8);
                }
                this.activeEventConnection = connection = this.open(path, "GET");
                if (contextRevision != this.eventContextRevision.get()) {
                    connection.disconnect();
                    continue;
                }
                connection.setReadTimeout(40000);
                if (connection.getResponseCode() != 200) {
                    throw new IOException("HTTP " + connection.getResponseCode());
                }
                retry = 2000L;
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));){
                    String line;
                    String event = null;
                    String data = null;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("event:")) {
                            event = line.substring(6).trim();
                            continue;
                        }
                        if (line.startsWith("data:")) {
                            data = line.substring(5).trim();
                            continue;
                        }
                        if (!line.isEmpty()) continue;
                        if ("pulse_cosmetic".equals(event) && data != null) {
                            JsonObject payload = JsonParser.parseString(data).getAsJsonObject();
                            this.noteRevision(payload, false);
                            this.acceptEvent(payload);
                        } else if ("pulse_graffiti".equals(event) && data != null) {
                            JsonObject payload = JsonParser.parseString(data).getAsJsonObject();
                            this.noteRevision(payload, true);
                            this.acceptGraffitiEvent(payload);
                        } else if ("hello".equals(event)) {
                            this.forceRefresh = true;
                            this.lastGraffitiQuery = 0L;
                        } else if ("ping".equals(event) && data != null) {
                            this.acceptCheckpoint(JsonParser.parseString(data).getAsJsonObject());
                        }
                        event = null;
                        data = null;
                    }
                }
            }
            catch (Throwable ignored) {
                if (contextRevision == this.eventContextRevision.get()) {
                    try {
                        Thread.sleep(retry + ThreadLocalRandom.current().nextLong(500L));
                    }
                    catch (InterruptedException stop) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    retry = Math.min(60000L, retry * 2L);
                    continue;
                }
                retry = 2000L;
            }
            finally {
                if (this.activeEventConnection == connection) {
                    this.activeEventConnection = null;
                }
                if (connection == null) continue;
                connection.disconnect();
            }
        }
    }

    private void updateEventContext(String serverKey, String dimension) {
        if (Objects.equals(this.eventServerKey, serverKey) && Objects.equals(this.eventDimension, dimension)) {
            return;
        }
        this.eventServerKey = serverKey;
        this.eventDimension = dimension;
        this.eventContextRevision.incrementAndGet();
        HttpURLConnection connection = this.activeEventConnection;
        if (connection != null) {
            this.activeEventConnection = null;
            this.connectionCloser.execute(() -> {
                try {
                    connection.disconnect();
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
            });
        }
    }

    private void acceptEvent(JsonObject state) {
        try {
            UUID uuid = UUID.fromString(state.get("playerUuid").getAsString());
            RemoteSelection decoded = PulseOnlineCosmetics.decode(state.get("cosmetic").getAsString(), state.get("equipped").getAsBoolean(), state.get("updatedAt").getAsLong());
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null) {
                client.execute(() -> this.putIfNewer(uuid, decoded));
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private void acceptGraffitiEvent(JsonObject event) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        client.execute(() -> {
            String eventContext = event.get("serverKey").getAsString() + "|" + event.get("dimension").getAsString();
            if (Objects.equals(this.graffitiContext, eventContext)) {
                GraffitiManager.acceptOnlineEvent(event);
                if (this.graffitiQueryInFlight.get()) {
                    this.queryGraffiti(event.get("serverKey").getAsString(), event.get("dimension").getAsString());
                }
            }
        });
    }

    private void noteRevision(JsonObject event, boolean graffiti) {
        if (!event.has("revision")) {
            return;
        }
        long revision = event.get("revision").getAsLong();
        if (graffiti) {
            this.lastGraffitiRevision = Math.max(this.lastGraffitiRevision, revision);
        } else {
            this.lastCosmeticRevision = Math.max(this.lastCosmeticRevision, revision);
        }
    }

    private void acceptCheckpoint(JsonObject payload) {
        try {
            JsonObject revisions = payload.getAsJsonObject("pulseRevisions");
            if (revisions == null) {
                return;
            }
            long cosmetic = revisions.get("cosmetic").getAsLong();
            long graffiti = revisions.get("graffiti").getAsLong();
            if (cosmetic > this.lastCosmeticRevision) {
                this.lastCosmeticRevision = cosmetic;
                this.forceRefresh = true;
            }
            if (this.eventServerKey == null && graffiti > this.lastGraffitiRevision) {
                this.lastGraffitiRevision = graffiti;
                this.lastGraffitiQuery = 0L;
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private JsonObject request(String path, JsonObject body) throws Exception {
        HttpURLConnection connection = this.open(path, "POST");
        connection.setDoOutput(true);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = connection.getOutputStream();){
            out.write(payload);
        }
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP " + status);
        }
        if (status == 204 || connection.getContentLengthLong() == 0L) {
            connection.disconnect();
            return new JsonObject();
        }
        try {
            JsonObject jsonObject;
            try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8);){
                JsonElement json = JsonParser.parseReader((Reader)reader);
                jsonObject = json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
            }
            return jsonObject;
        }
        finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String path, String method) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)URI.create(this.apiBase + path).toURL().openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", "application/json, text/event-stream");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 PulseCosmetics/1.0");
        return connection;
    }

    private List<UUID> loadedPlayerUuids(MinecraftClient client) {
        ArrayList<UUID> result = new ArrayList<UUID>();
        for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            result.add(player.getUuid());
            if (result.size() < 200) continue;
            break;
        }
        result.sort(Comparator.comparing(UUID::toString));
        return result;
    }

    private void putIfNewer(UUID uuid, RemoteSelection next) {
        if (this.localUuid != null && this.localUuid.equals(uuid)) {
            return;
        }
        this.remote.compute(uuid, (key, old) -> old == null || next.updatedAt >= old.updatedAt ? next : old);
    }

    private static RemoteSelection decode(String encoded, boolean equipped, long updatedAt) {
        String[] parts = encoded == null ? new String[]{} : encoded.split("\\|", -1);
        int[] ids = new int[]{-1, -1, -1, -1, -1};
        for (int i = 0; i < Math.min(ids.length, parts.length); ++i) {
            try {
                ids[i] = Integer.parseInt(parts[i]);
                continue;
            }
            catch (NumberFormatException numberFormatException) {
                // empty catch block
            }
        }
        return new RemoteSelection(ids, equipped, updatedAt);
    }

    private static String loadClientId() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("pulse_cosmetics_online.json");
        try {
            if (Files.isRegularFile(file, new LinkOption[0])) {
                JsonObject root = JsonParser.parseString((String)Files.readString(file)).getAsJsonObject();
                return UUID.fromString(root.get("clientId").getAsString()).toString();
            }
        }
        catch (Throwable root) {
            // empty catch block
        }
        String id = UUID.randomUUID().toString();
        try {
            Files.createDirectories(file.getParent(), new FileAttribute[0]);
            JsonObject root = new JsonObject();
            root.addProperty("clientId", id);
            Files.writeString(file, (CharSequence)new GsonBuilder().setPrettyPrinting().create().toJson((JsonElement)root), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return id;
    }

    private PulseOnlineCosmetics() {
    }

    private record RemoteSelection(int[] ids, boolean equipped, long updatedAt) {
        int id(CosmeticCategory category) {
            int index = switch (category) {
                case CosmeticCategory.WINGS -> 0;
                case CosmeticCategory.CAPE -> 1;
                case CosmeticCategory.HAT -> 2;
                case CosmeticCategory.BODYWEAR -> 3;
                case CosmeticCategory.PET -> 4;
                default -> -1;
            };
            return index < 0 ? -1 : this.ids[index];
        }
    }

    private record GraffitiQuery(String serverKey, String dimension) {
    }
}

