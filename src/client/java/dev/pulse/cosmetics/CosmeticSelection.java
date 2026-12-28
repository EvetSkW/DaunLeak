/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.Gson
 *  com.google.gson.GsonBuilder
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  net.fabricmc.loader.api.FabricLoader
 */
package dev.pulse.cosmetics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pulse.cosmetics.CosmeticCatalog;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticWarmup;
import dev.pulse.cosmetics.GraffitiManager;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class CosmeticSelection {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pulse_cosmetics.json");
    private static final Map<CosmeticCategory, Integer> SELECTED = new EnumMap<CosmeticCategory, Integer>(CosmeticCategory.class);

    public static int get(CosmeticCategory category) {
        return SELECTED.getOrDefault((Object)category, -1);
    }

    public static CosmeticEntry getEntry(CosmeticCategory category) {
        return CosmeticCatalog.byId(CosmeticSelection.get(category));
    }

    public static boolean isSelected(CosmeticEntry entry) {
        return entry != null && CosmeticSelection.get(entry.category()) == entry.id();
    }

    public static void toggle(CosmeticEntry entry) {
        if (entry == null) {
            return;
        }
        boolean wasSelected = CosmeticSelection.isSelected(entry);
        if (wasSelected) {
            SELECTED.remove((Object)entry.category());
        } else {
            SELECTED.put(entry.category(), entry.id());
            CosmeticWarmup.warm(entry);
        }
        CosmeticSelection.save();
        PulseOnlineCosmetics.getInstance().publishLocalState();
        if (entry.category() == CosmeticCategory.GRAFFITI) {
            GraffitiManager.beginPlacement(entry.id());
        }
    }

    public static void clear(CosmeticCategory category) {
        SELECTED.remove((Object)category);
        CosmeticSelection.save();
        PulseOnlineCosmetics.getInstance().publishLocalState();
    }

    private static void load() {
        SELECTED.clear();
        if (!Files.exists(FILE, new LinkOption[0])) {
            SELECTED.put(CosmeticCategory.WINGS, 136);
            return;
        }
        try {
            JsonObject root = JsonParser.parseString((String)Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            for (CosmeticCategory category : CosmeticCategory.values()) {
                int id;
                CosmeticEntry entry;
                String key = category.name().toLowerCase();
                if (!root.has(key) || !root.get(key).isJsonPrimitive() || (entry = CosmeticCatalog.byId(id = root.get(key).getAsInt())) == null || entry.category() != category) continue;
                SELECTED.put(category, id);
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent(), new FileAttribute[0]);
            JsonObject root = new JsonObject();
            for (Map.Entry<CosmeticCategory, Integer> e : SELECTED.entrySet()) {
                root.addProperty(e.getKey().name().toLowerCase(), (Number)e.getValue());
            }
            Files.writeString(FILE, (CharSequence)GSON.toJson((JsonElement)root), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        }
        catch (IOException iOException) {
            // empty catch block
        }
    }

    private CosmeticSelection() {
    }

    static {
        CosmeticSelection.load();
    }
}

