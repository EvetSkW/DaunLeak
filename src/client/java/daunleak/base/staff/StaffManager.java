package daunleak.base.staff;

import com.google.gson.*;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class StaffManager {
    private static final Path FILE = Path.of("C:/Exclusive/client1_21_11/staffs.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Set<String> staffs = new HashSet<>();

    public void init() {
        load();
        Client.eventHandler().subscribe(this);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        load();
    }

    public boolean add(String name) {
        boolean added = staffs.add(name.toLowerCase());
        if (added) save();
        return added;
    }

    public boolean remove(String name) {
        boolean removed = staffs.remove(name.toLowerCase());
        if (removed) save();
        return removed;
    }

    public boolean isStaff(String name) {
        return staffs.contains(name.toLowerCase());
    }

    public Set<String> getStaffs() {
        return Collections.unmodifiableSet(staffs);
    }

    public void clear() {
        staffs.clear();
        save();
    }

    public boolean isEmpty() {
        return staffs.isEmpty();
    }

    private void save() {
        JsonArray arr = new JsonArray();
        staffs.forEach(arr::add);
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = new OutputStreamWriter(new FileOutputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
                GSON.toJson(arr, w);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        try (Reader r = new InputStreamReader(new FileInputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
            staffs.clear();
            arr.forEach(el -> staffs.add(el.getAsString().toLowerCase()));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
