package daunleak.base.maxdamage;

import com.google.gson.*;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class MaxDamageManager {
    private static final Path FILE = Path.of("C:/Exclusive/client1_21_11/maxdamage.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<String> items = new ArrayList<>();

    public void init() {
        load();
        Client.eventHandler().subscribe(this);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        load();
    }

    public boolean add(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String trimmed = name.trim();
        for (String item : items) {
            if (item.equalsIgnoreCase(trimmed)) {
                return false;
            }
        }
        boolean added = items.add(trimmed);
        if (added) save();
        return added;
    }

    public boolean remove(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String trimmed = name.trim();
        boolean removed = items.removeIf(item -> item.equalsIgnoreCase(trimmed));
        if (removed) save();
        return removed;
    }

    public void clear() {
        items.clear();
        save();
    }

    public boolean contains(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String trimmed = name.trim();
        for (String item : items) {
            if (item.equalsIgnoreCase(trimmed)) {
                return true;
            }
        }
        return false;
    }

    public List<String> getItems() {
        return Collections.unmodifiableList(items);
    }

    private void save() {
        JsonArray arr = new JsonArray();
        items.forEach(arr::add);
        try {
            if (FILE.getParent() != null) {
                Files.createDirectories(FILE.getParent());
            }
            try (Writer w = new OutputStreamWriter(new FileOutputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
                GSON.toJson(arr, w);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void load() {
        if (!Files.exists(FILE)) {

            if (items.isEmpty()) {
                items.add("Сфера Ареса");
                items.add("Талисман Карателя");
                save();
            }
            return;
        }
        try (Reader r = new InputStreamReader(new FileInputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
            items.clear();
            arr.forEach(el -> {
                String val = el.getAsString().trim();
                if (!val.isEmpty() && !items.contains(val)) {
                    items.add(val);
                }
            });
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
