package daunleak.base.inventorypreset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.utils.math.ChatUtils;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public final class InventoryPresetManager {
    private static final Path DIRECTORY = Path.of("C:/Exclusive/client1_21_11/inventory-presets");
    private static final Path CURRENT_FILE = DIRECTORY.resolve("current.txt");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Pattern DECORATIVE_BRACKETS =
            Pattern.compile("^\\s*[\\[({<【〖].*?[\\])}>】〗]\\s*");
    private static final Pattern EDGE_DECORATION =
            Pattern.compile("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$");

    private final Minecraft mc = Minecraft.getInstance();
    private final Map<String, InventoryPreset> presets = new LinkedHashMap<>();
    private final ArrayDeque<ClickStep> clickSteps = new ArrayDeque<>();
    private final Random random = new Random();
    private String activeName;
    private boolean arranging;
    private int arrangeSyncId = -1;
    private int recoverySlot = -1;
    private int missingScroll;
    private int noMovePasses;
    private long nextClickAt;

    public void init() {
        loadAll();
        Client.eventHandler().subscribe(this);
    }

    public List<InventoryPreset> presets() {
        return presets.values().stream()
                .sorted(Comparator.comparingLong(InventoryPreset::createdAt).reversed())
                .toList();
    }

    public Optional<InventoryPreset> activePreset() {
        return Optional.ofNullable(activeName == null ? null : presets.get(key(activeName)));
    }

    public String activeName() {
        return activeName;
    }

    public boolean isArranging() {
        return arranging;
    }

    public int missingScroll(int total, int visible) {
        missingScroll = Math.max(0, Math.min(missingScroll, Math.max(0, total - visible)));
        return missingScroll;
    }

    public void scrollMissing(int direction, int total, int visible) {
        missingScroll = Math.max(0, Math.min(Math.max(0, total - visible), missingScroll + direction));
    }

    public InventoryPreset saveCurrent(String requestedName) {
        if (mc.player == null) return null;
        String name = normalizeName(requestedName);
        if (name.isBlank()) return null;

        List<InventoryPreset.Entry> slots = new ArrayList<>(InventoryPreset.SLOT_COUNT);
        for (int i = 0; i < InventoryPreset.INVENTORY_SLOTS; i++) {
            slots.add(InventoryPreset.Entry.fromStack(mc.player.getInventory().getItem(i)));
        }
        for (EquipmentSlot equipmentSlot : ARMOR) {
            slots.add(InventoryPreset.Entry.fromStack(mc.player.getItemBySlot(equipmentSlot)));
        }
        slots.add(InventoryPreset.Entry.fromStack(mc.player.getOffhandItem()));

        InventoryPreset preset = new InventoryPreset(name, System.currentTimeMillis(), slots);
        presets.put(key(name), preset);
        save(preset);
        return preset;
    }

    public void activate(InventoryPreset preset) {
        if (preset == null) return;
        cancelArrange(false);
        activeName = preset.name();
        missingScroll = 0;
        saveCurrentName();
    }

    public void deactivate() {
        cancelArrange(false);
        activeName = null;
        missingScroll = 0;
        saveCurrentName();
    }

    public void delete(InventoryPreset preset) {
        if (preset == null) return;
        presets.remove(key(preset.name()));
        if (activeName != null && activeName.equalsIgnoreCase(preset.name())) deactivate();
        try {
            Files.deleteIfExists(fileFor(preset.name()));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public ItemStack currentStack(int logicalSlot) {
        if (mc.player == null) return ItemStack.EMPTY;
        if (logicalSlot >= 0 && logicalSlot < 36) {
            return mc.player.getInventory().getItem(logicalSlot);
        }
        if (logicalSlot >= 36 && logicalSlot < 40) {
            return mc.player.getItemBySlot(ARMOR[logicalSlot - 36]);
        }
        return logicalSlot == InventoryPreset.OFFHAND_SLOT ? mc.player.getOffhandItem() : ItemStack.EMPTY;
    }

    public SlotState stateFor(int logicalSlot) {
        InventoryPreset preset = activePreset().orElse(null);
        if (preset == null) return SlotState.NONE;
        InventoryPreset.Entry expected = preset.slot(logicalSlot);
        if (expected.isEmpty()) return SlotState.CORRECT;
        if (expected.matches(currentStack(logicalSlot))) return SlotState.CORRECT;
        return missingCounts(preset).containsKey(expected.matchKey()) ? SlotState.MISSING : SlotState.WRONG_SLOT;
    }

    public Map<String, MissingItem> missingItems() {
        InventoryPreset preset = activePreset().orElse(null);
        if (preset == null) return Map.of();
        Map<String, Integer> counts = missingCounts(preset);
        Map<String, MissingItem> result = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            InventoryPreset.Entry source = preset.slots().stream()
                    .filter(slot -> slot.matchKey().equals(entry.getKey()))
                    .findFirst().orElse(InventoryPreset.Entry.EMPTY);
            result.put(entry.getKey(), new MissingItem(source, entry.getValue()));
        }
        return result;
    }

    public boolean isComplete() {
        InventoryPreset preset = activePreset().orElse(null);
        if (preset == null || mc.player == null) return false;
        for (int i = 0; i < InventoryPreset.SLOT_COUNT; i++) {
            InventoryPreset.Entry expected = preset.slot(i);
            if (!expected.isEmpty() && !expected.matches(currentStack(i))) return false;
        }
        return true;
    }

    public boolean startArrange() {
        if (activePreset().isEmpty() || mc.player == null || !(mc.gui.screen() instanceof InventoryScreen)) {
            return false;
        }
        if (!mc.player.containerMenu.getCarried().isEmpty()) {

            return false;
        }
        clickSteps.clear();
        arranging = true;
        arrangeSyncId = mc.player.containerMenu.containerId;
        recoverySlot = -1;
        noMovePasses = 0;
        nextClickAt = 0L;
        return true;
    }

    public void cancelArrange(boolean notify) {
        if (arranging && notify)
        recoverCursor();
        arranging = false;
        clickSteps.clear();
        arrangeSyncId = -1;
        recoverySlot = -1;
        noMovePasses = 0;
        nextClickAt = 0L;
    }

    public void searchAuction(MissingItem missing) {
        if (mc.player == null || missing == null) return;
        String query = cleanSearchName(missing.entry().displayName());
        if (query.isBlank()) {
            ItemStack fallback = missing.entry().toStack();
            query = fallback.isEmpty() ? missing.entry().itemId() : fallback.getHoverName().getString();
        }
        query = cleanSearchName(query);
        if (!query.isBlank()) mc.player.connection.sendCommand("ah search " + query);
    }

    public static String cleanSearchName(String source) {
        if (source == null) return "";
        String value = ChatFormatting.stripFormatting(source);
        if (value == null) return "";
        value = DECORATIVE_BRACKETS.matcher(value).replaceFirst("");
        value = value.replaceAll("\\s+", " ").trim();
        String[] words = value.split(" ");
        if (words.length >= 3 && words[0].equalsIgnoreCase(words[words.length - 1])) {
            value = String.join(" ", java.util.Arrays.copyOfRange(words, 1, words.length - 1));
        }
        value = EDGE_DECORATION.matcher(value.trim()).replaceAll("").trim();
        return value.replaceAll("\\s+", " ");
    }

    public static int logicalToScreenSlot(int logical) {
        if (logical >= 0 && logical < 9) return 36 + logical;
        if (logical >= 9 && logical < 36) return logical;
        if (logical >= 36 && logical < 40) return 5 + (logical - 36);
        return logical == InventoryPreset.OFFHAND_SLOT ? 45 : -1;
    }

    public static int screenToLogicalSlot(int screenSlot) {
        if (screenSlot >= 36 && screenSlot <= 44) return screenSlot - 36;
        if (screenSlot >= 9 && screenSlot <= 35) return screenSlot;
        if (screenSlot >= 5 && screenSlot <= 8) return 36 + (screenSlot - 5);
        return screenSlot == 45 ? InventoryPreset.OFFHAND_SLOT : -1;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (activePreset().isPresent() && !arranging && mc.player != null
                && mc.player.containerMenu.getCarried().isEmpty() && isComplete()) {
            activeName = null;
            saveCurrentName();
        }
        if (!arranging) return;
        if (mc.player == null || mc.gameMode == null || !(mc.gui.screen() instanceof InventoryScreen)
                || mc.player.containerMenu.containerId != arrangeSyncId) {
            cancelArrange(true);
            return;
        }
        if (System.currentTimeMillis() < nextClickAt) return;

        if (clickSteps.isEmpty() && !mc.player.containerMenu.getCarried().isEmpty()) {
            if (!queueCursorRecovery()) {
                nextClickAt = System.currentTimeMillis() + 150L;
            }
            return;
        }

        if (clickSteps.isEmpty() && !planNextMove()) {
            if (isComplete()) {
                arranging = false;

                deactivate();
                return;
            }
            if (++noMovePasses >= 20) {
                arranging = false;

            } else {
                nextClickAt = System.currentTimeMillis() + 100L;
            }
            return;
        }

        ClickStep step = clickSteps.peekFirst();
        if (step == null) return;
        if (step.slot() < 0 || step.slot() >= mc.player.containerMenu.slots.size()) {
            clickSteps.clear();
            nextClickAt = System.currentTimeMillis() + 150L;
            return;
        }
        if (!step.matches(mc.player.containerMenu.getCarried(),
                mc.player.containerMenu.getSlot(step.slot()).getItem(),
                step.actionType() == ContainerInput.SWAP
                        ? mc.player.containerMenu.getSlot(logicalToScreenSlot(step.button())).getItem()
                        : ItemStack.EMPTY)) {
            clickSteps.clear();
            if (!mc.player.containerMenu.getCarried().isEmpty()) queueCursorRecovery();
            nextClickAt = System.currentTimeMillis() + 150L;
            return;
        }
        clickSteps.pollFirst();
        mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, step.slot(), step.button(),
                step.actionType(), mc.player);
        noMovePasses = 0;
        long baseDelay = step.actionType() == ContainerInput.SWAP || step.button() == 1 ? 35L : 65L;
        nextClickAt = System.currentTimeMillis() + baseDelay + random.nextInt(31);
        if (clickSteps.isEmpty() && mc.player.containerMenu.getCarried().isEmpty()) recoverySlot = -1;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        cancelArrange(false);
    }

    private boolean planNextMove() {
        InventoryPreset preset = activePreset().orElse(null);
        if (preset == null) return false;

        for (int target = 36; target < 40; target++) {
            if (planTargetIfNeeded(preset, target)) return true;
        }
        if (planTargetIfNeeded(preset, InventoryPreset.OFFHAND_SLOT)) return true;
        for (int target = 0; target < 9; target++) {
            if (planTargetIfNeeded(preset, target)) return true;
        }
        for (int target = 9; target < 36; target++) {
            if (planTargetIfNeeded(preset, target)) return true;
        }
        return false;
    }

    private boolean planTargetIfNeeded(InventoryPreset preset, int target) {
        InventoryPreset.Entry wanted = preset.slot(target);
        ItemStack targetStack = currentStack(target);
        return !wanted.isEmpty()
                && !wanted.matches(targetStack)
                && planTargetMove(preset, wanted, target, targetStack);
    }

    private boolean planTargetMove(InventoryPreset preset, InventoryPreset.Entry wanted,
                                   int target, ItemStack targetStack) {
        int targetScreen = logicalToScreenSlot(target);
        if (targetScreen < 0) return false;

        if (wanted.sameItem(targetStack)) {
            int source = findSource(preset, wanted, target, false);
            if (source < 0) return false;
            ItemStack sourceStack = currentStack(source);
            int sourceScreen = logicalToScreenSlot(source);
            if (sourceScreen < 0) return false;
            if (!ItemStack.isSameItemSameComponents(sourceStack, targetStack)) {
                return queueWholeMove(source, target, sourceStack, targetStack);
            }
            int needed = wanted.count() - targetStack.getCount();
            if (sourceStack.getCount() > needed) {
                return queuePartialMove(sourceScreen, targetScreen, sourceStack, targetStack, needed);
            }
            recoverySlot = sourceScreen;
            StackSnapshot sourceSnapshot = StackSnapshot.of(sourceStack);
            StackSnapshot targetSnapshot = StackSnapshot.of(targetStack);
            addPickup(sourceScreen, StackSnapshot.EMPTY, sourceSnapshot);
            addPickup(targetScreen, sourceSnapshot, targetSnapshot);
            int remainder = Math.max(0,
                    sourceStack.getCount() + targetStack.getCount() - targetStack.getMaxStackSize());
            if (remainder > 0) {
                addPickup(sourceScreen, sourceSnapshot.withCount(remainder), StackSnapshot.EMPTY);
            }
            return true;
        }

        int source = findSource(preset, wanted, target, true);
        if (source < 0) source = findSource(preset, wanted, target, false);
        if (source < 0) return false;
        int sourceScreen = logicalToScreenSlot(source);
        if (sourceScreen < 0) return false;
        ItemStack sourceStack = currentStack(source);
        if (targetStack.isEmpty() && sourceStack.getCount() > wanted.count()) {
            return queuePartialMove(sourceScreen, targetScreen, sourceStack, targetStack, wanted.count());
        }
        return queueWholeMove(source, target, sourceStack, targetStack);
    }

    private boolean queueWholeMove(int source, int target, ItemStack sourceStack,
                                   ItemStack targetStack) {
        int sourceScreen = logicalToScreenSlot(source);
        int targetScreen = logicalToScreenSlot(target);
        if (sourceScreen < 0 || targetScreen < 0) return false;

        recoverySlot = -1;
        StackSnapshot sourceSnapshot = StackSnapshot.of(sourceStack);
        StackSnapshot targetSnapshot = StackSnapshot.of(targetStack);
        if (target >= 0 && target < 9) {
            addSwap(sourceScreen, target, sourceSnapshot, targetSnapshot);
            return true;
        }
        if (source >= 0 && source < 9) {
            addSwap(targetScreen, source, targetSnapshot, sourceSnapshot);
            return true;
        }

        int buffer = chooseHotbarBuffer();
        if (buffer < 0) return false;
        int bufferScreen = logicalToScreenSlot(buffer);
        StackSnapshot bufferSnapshot = StackSnapshot.of(currentStack(buffer));
        addSwap(sourceScreen, buffer, sourceSnapshot, bufferSnapshot);
        addSwap(targetScreen, buffer, targetSnapshot, sourceSnapshot);
        addSwap(sourceScreen, buffer, bufferSnapshot, targetSnapshot);
        return true;
    }

    private int chooseHotbarBuffer() {
        for (int logical = 0; logical < 9; logical++) {
            if (currentStack(logical).isEmpty()) return logical;
        }
        return 0;
    }

    private boolean queuePartialMove(int sourceScreen, int targetScreen, ItemStack sourceStack,
                                     ItemStack targetStack, int amount) {
        if (amount <= 0 || sourceStack.isEmpty() || sourceStack.getCount() <= amount) return false;
        if (!targetStack.isEmpty() && !ItemStack.isSameItemSameComponents(sourceStack, targetStack)) return false;
        if (targetStack.getCount() + amount > sourceStack.getMaxStackSize()) return false;

        recoverySlot = sourceScreen;
        StackSnapshot source = StackSnapshot.of(sourceStack);
        addPickup(sourceScreen, StackSnapshot.EMPTY, source);
        for (int moved = 0; moved < amount; moved++) {
            StackSnapshot cursorBefore = source.withCount(sourceStack.getCount() - moved);
            int targetCount = targetStack.getCount() + moved;
            StackSnapshot targetBefore = targetCount == 0
                    ? StackSnapshot.EMPTY
                    : source.withCount(targetCount);
            addPickup(targetScreen, 1, cursorBefore, targetBefore);
        }
        int remainder = sourceStack.getCount() - amount;
        if (remainder > 0) {
            addPickup(sourceScreen, source.withCount(remainder), StackSnapshot.EMPTY);
        }
        return true;
    }

    private int findSource(InventoryPreset preset, InventoryPreset.Entry wanted,
                           int target, boolean requireEnoughCount) {
        for (int logical = 0; logical < InventoryPreset.SLOT_COUNT; logical++) {
            if (logical == target) continue;
            ItemStack stack = currentStack(logical);
            if (!wanted.sameItem(stack)) continue;
            if (requireEnoughCount && stack.getCount() < wanted.count()) continue;
            InventoryPreset.Entry expectedHere = preset.slot(logical);
            if (!expectedHere.isEmpty() && expectedHere.matches(stack)) continue;
            return logical;
        }
        return -1;
    }

    private void addPickup(int slot, StackSnapshot expectedCursor, StackSnapshot expectedSlot) {
        addPickup(slot, 0, expectedCursor, expectedSlot);
    }

    private void addPickup(int slot, int button, StackSnapshot expectedCursor, StackSnapshot expectedSlot) {
        clickSteps.add(new ClickStep(slot, button, ContainerInput.PICKUP,
                expectedCursor, expectedSlot, StackSnapshot.EMPTY));
    }

    private void addSwap(int slot, int hotbarSlot, StackSnapshot expectedSlot, StackSnapshot expectedHotbar) {
        clickSteps.add(new ClickStep(slot, hotbarSlot, ContainerInput.SWAP,
                StackSnapshot.EMPTY, expectedSlot, expectedHotbar));
    }

    private void recoverCursor() {
        if (mc.player == null || mc.gameMode == null || !(mc.gui.screen() instanceof InventoryScreen)
                || mc.player.containerMenu.getCarried().isEmpty()) return;
        int destination = findCursorDestination(mc.player.containerMenu.getCarried());
        if (destination >= 0) {
            mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, destination, 0,
                    ContainerInput.PICKUP, mc.player);
        }
    }

    private boolean queueCursorRecovery() {
        if (mc.player == null || mc.player.containerMenu.getCarried().isEmpty()) return true;
        ItemStack cursor = mc.player.containerMenu.getCarried();
        int destination = findCursorDestination(cursor);
        if (destination < 0) return false;
        clickSteps.add(new ClickStep(destination, 0, ContainerInput.PICKUP, StackSnapshot.of(cursor),
                StackSnapshot.of(mc.player.containerMenu.getSlot(destination).getItem()),
                StackSnapshot.EMPTY));
        recoverySlot = -1;
        return true;
    }

    private int findCursorDestination(ItemStack cursor) {
        if (recoverySlot >= 0 && recoverySlot < mc.player.containerMenu.slots.size()
                && canPlaceCursor(recoverySlot, cursor)) {
            return recoverySlot;
        }
        for (int logical = 0; logical < 36; logical++) {
            int screenSlot = logicalToScreenSlot(logical);
            if (canPlaceCursor(screenSlot, cursor)) return screenSlot;
        }
        int offhand = logicalToScreenSlot(InventoryPreset.OFFHAND_SLOT);
        return canPlaceCursor(offhand, cursor) ? offhand : -1;
    }

    private boolean canPlaceCursor(int screenSlot, ItemStack cursor) {
        if (screenSlot < 0 || screenSlot >= mc.player.containerMenu.slots.size()) return false;
        var slot = mc.player.containerMenu.getSlot(screenSlot);
        if (!slot.mayPlace(cursor)) return false;
        ItemStack existing = slot.getItem();
        return existing.isEmpty()
                || ItemStack.isSameItemSameComponents(existing, cursor)
                && existing.getCount() + cursor.getCount() <= existing.getMaxStackSize();
    }

    private Map<String, Integer> missingCounts(InventoryPreset preset) {
        Map<String, Integer> required = new LinkedHashMap<>();
        Map<String, Integer> available = new HashMap<>();
        List<InventoryPreset.Entry> variants = new ArrayList<>();
        for (InventoryPreset.Entry entry : preset.slots()) {
            if (!entry.isEmpty()) {
                required.merge(entry.matchKey(), entry.count(), Integer::sum);
                if (variants.stream().noneMatch(existing -> existing.matchKey().equals(entry.matchKey()))) {
                    variants.add(entry);
                }
            }
        }
        for (int i = 0; i < InventoryPreset.SLOT_COUNT; i++) {
            ItemStack stack = currentStack(i);
            if (!stack.isEmpty()) {
                variants.stream()
                        .filter(variant -> variant.sameItem(stack))
                        .findFirst()
                        .ifPresent(variant -> available.merge(variant.matchKey(), stack.getCount(), Integer::sum));
            }
        }
        if (mc.player != null) {
            ItemStack cursor = mc.player.containerMenu.getCarried();
            if (!cursor.isEmpty()) {
                variants.stream()
                        .filter(variant -> variant.sameItem(cursor))
                        .findFirst()
                        .ifPresent(variant -> available.merge(variant.matchKey(), cursor.getCount(), Integer::sum));
            }
        }
        Map<String, Integer> missing = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            int deficit = entry.getValue() - available.getOrDefault(entry.getKey(), 0);
            if (deficit > 0) missing.put(entry.getKey(), deficit);
        }
        return missing;
    }

    private void loadAll() {
        presets.clear();
        try {
            Files.createDirectories(DIRECTORY);
            try (var files = Files.list(DIRECTORY)) {
                files.filter(path -> path.getFileName().toString().endsWith(".json"))
                        .forEach(this::load);
            }
            if (Files.exists(CURRENT_FILE)) {
                String selected = Files.readString(CURRENT_FILE, StandardCharsets.UTF_8).trim();
                if (presets.containsKey(key(selected))) activeName = presets.get(key(selected)).name();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void load(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            String name = root.has("name") ? root.get("name").getAsString() : path.getFileName().toString();
            long created = root.has("createdAt") ? root.get("createdAt").getAsLong() : 0L;
            List<InventoryPreset.Entry> slots = new ArrayList<>();
            JsonArray array = root.getAsJsonArray("slots");
            if (array != null) {
                for (JsonElement element : array) {
                    JsonObject object = element.getAsJsonObject();
                    String item = object.has("item") ? object.get("item").getAsString() : "";
                    int count = object.has("count") ? object.get("count").getAsInt() : 0;
                    String displayName = object.has("displayName") ? object.get("displayName").getAsString() : "";
                    String potionSignature = object.has("potionSignature")
                            ? object.get("potionSignature").getAsString() : "";
                    if (potionSignature.isBlank() && InventoryPreset.Entry.canHavePotionContents(item)
                            && !displayName.isBlank()) {
                        potionSignature = InventoryPreset.Entry.LEGACY_NAME_PREFIX + displayName;
                    }
                    String potionData = object.has("potionData")
                            ? object.get("potionData").toString() : "";

                    Identifier id = Identifier.tryParse(item);
                    slots.add(id != null && BuiltInRegistries.ITEM.containsKey(id)
                            ? new InventoryPreset.Entry(item, count, displayName, potionSignature, potionData)
                            : InventoryPreset.Entry.EMPTY);
                }
            }
            InventoryPreset preset = new InventoryPreset(name, created, slots);
            presets.put(key(name), preset);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void save(InventoryPreset preset) {
        JsonObject root = new JsonObject();
        root.addProperty("name", preset.name());
        root.addProperty("createdAt", preset.createdAt());
        JsonArray slots = new JsonArray();
        for (InventoryPreset.Entry entry : preset.slots()) {
            JsonObject object = new JsonObject();
            object.addProperty("item", entry.itemId());
            object.addProperty("count", entry.count());
            if (!entry.displayName().isBlank()) object.addProperty("displayName", entry.displayName());
            if (!entry.potionSignature().isBlank()) object.addProperty("potionSignature", entry.potionSignature());

            if (!entry.potionData().isBlank()) object.add("potionData", JsonParser.parseString(entry.potionData()));
            slots.add(object);
        }
        root.add("slots", slots);
        try {
            Files.createDirectories(DIRECTORY);
            try (Writer writer = Files.newBufferedWriter(fileFor(preset.name()), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void saveCurrentName() {
        try {
            Files.createDirectories(DIRECTORY);
            Files.writeString(CURRENT_FILE, activeName == null ? "" : activeName, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private Path fileFor(String name) {
        return DIRECTORY.resolve(normalizeName(name).toLowerCase(Locale.ROOT).replace(' ', '_') + ".json");
    }

    private static String normalizeName(String value) {
        if (value == null) return "";
        String result = value.replaceAll("[\\\\/:*?\"<>|]", "").replaceAll("\\s+", " ").trim();
        return result.length() > 32 ? result.substring(0, 32).trim() : result;
    }

    private static String key(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }

    public enum SlotState {
        NONE, CORRECT, WRONG_SLOT, MISSING
    }

    public record MissingItem(InventoryPreset.Entry entry, int count) {
        public ItemStack stack() {
            return entry.toStack();
        }
    }

    private record ClickStep(int slot, int button, ContainerInput actionType,
                             StackSnapshot expectedCursor, StackSnapshot expectedSlot,
                             StackSnapshot expectedHotbar) {
        private boolean matches(ItemStack cursor, ItemStack slotStack, ItemStack hotbarStack) {
            return expectedCursor.matches(cursor)
                    && expectedSlot.matches(slotStack)
                    && (actionType != ContainerInput.SWAP || expectedHotbar.matches(hotbarStack));
        }
    }

    private record StackSnapshot(String itemId, int count, String components, boolean empty) {
        private static final StackSnapshot EMPTY = new StackSnapshot("", 0, "", true);

        private static StackSnapshot of(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return EMPTY;
            return new StackSnapshot(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                    stack.getCount(), stack.getComponents().toString(), false);
        }

        private StackSnapshot withCount(int newCount) {
            return empty || newCount <= 0 ? EMPTY : new StackSnapshot(itemId, newCount, components, false);
        }

        private boolean matches(ItemStack stack) {
            if (empty) return stack == null || stack.isEmpty();
            if (stack == null || stack.isEmpty() || stack.getCount() != count) return false;
            return itemId.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                    && components.equals(stack.getComponents().toString());
        }
    }
}
