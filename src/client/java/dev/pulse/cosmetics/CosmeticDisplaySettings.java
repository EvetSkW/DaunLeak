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
import dev.pulse.cosmetics.CosmeticCategory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import net.fabricmc.loader.api.FabricLoader;

public final class CosmeticDisplaySettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pulse_cosmetics_display.json");
    private static boolean showOtherWings = true;
    private static boolean showOtherCapes = true;
    private static boolean showOtherHats = true;
    private static boolean showOtherBodywear = true;
    private static boolean showOtherPets = true;
    private static boolean showOtherGraffiti = true;
    private static boolean showOwnPetFirstPerson = false;

    public static boolean showOwnPetFirstPerson() {
        return showOwnPetFirstPerson;
    }

    public static void toggleOwnPetFirstPerson() {
        showOwnPetFirstPerson = !showOwnPetFirstPerson;
        CosmeticDisplaySettings.save();
    }

    public static boolean showOther(CosmeticCategory category) {
        return switch (category) {
            default -> throw new MatchException(null, null);
            case CosmeticCategory.WINGS -> showOtherWings;
            case CosmeticCategory.CAPE -> showOtherCapes;
            case CosmeticCategory.HAT -> showOtherHats;
            case CosmeticCategory.BODYWEAR -> showOtherBodywear;
            case CosmeticCategory.PET -> showOtherPets;
            case CosmeticCategory.GRAFFITI -> showOtherGraffiti;
        };
    }

    public static void toggleOther(CosmeticCategory category) {
        switch (category) {
            case WINGS: {
                showOtherWings = !showOtherWings;
                break;
            }
            case CAPE: {
                showOtherCapes = !showOtherCapes;
                break;
            }
            case HAT: {
                showOtherHats = !showOtherHats;
                break;
            }
            case BODYWEAR: {
                showOtherBodywear = !showOtherBodywear;
                break;
            }
            case PET: {
                showOtherPets = !showOtherPets;
                break;
            }
            case GRAFFITI: {
                showOtherGraffiti = !showOtherGraffiti;
            }
        }
        CosmeticDisplaySettings.save();
    }

    private static void load() {
        if (!Files.isRegularFile(FILE, new LinkOption[0])) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString((String)Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("showOtherWings")) {
                showOtherWings = root.get("showOtherWings").getAsBoolean();
            }
            if (root.has("showOtherCapes")) {
                showOtherCapes = root.get("showOtherCapes").getAsBoolean();
            }
            if (root.has("showOtherHats")) {
                showOtherHats = root.get("showOtherHats").getAsBoolean();
            }
            if (root.has("showOtherBodywear")) {
                showOtherBodywear = root.get("showOtherBodywear").getAsBoolean();
            }
            if (root.has("showOtherPets")) {
                showOtherPets = root.get("showOtherPets").getAsBoolean();
            }
            if (root.has("showOtherGraffiti")) {
                showOtherGraffiti = root.get("showOtherGraffiti").getAsBoolean();
            }
            if (root.has("showOwnPetFirstPerson")) {
                showOwnPetFirstPerson = root.get("showOwnPetFirstPerson").getAsBoolean();
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent(), new FileAttribute[0]);
            JsonObject root = new JsonObject();
            root.addProperty("showOtherWings", Boolean.valueOf(showOtherWings));
            root.addProperty("showOtherCapes", Boolean.valueOf(showOtherCapes));
            root.addProperty("showOtherHats", Boolean.valueOf(showOtherHats));
            root.addProperty("showOtherBodywear", Boolean.valueOf(showOtherBodywear));
            root.addProperty("showOtherPets", Boolean.valueOf(showOtherPets));
            root.addProperty("showOtherGraffiti", Boolean.valueOf(showOtherGraffiti));
            root.addProperty("showOwnPetFirstPerson", Boolean.valueOf(showOwnPetFirstPerson));
            Files.writeString(FILE, (CharSequence)GSON.toJson((JsonElement)root), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        }
        catch (IOException iOException) {
            // empty catch block
        }
    }

    private CosmeticDisplaySettings() {
    }

    static {
        CosmeticDisplaySettings.load();
    }
}

