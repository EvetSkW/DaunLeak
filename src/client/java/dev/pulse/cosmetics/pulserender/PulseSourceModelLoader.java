/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 */
package dev.pulse.cosmetics.pulserender;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticKind;
import dev.pulse.cosmetics.pulserender.PulseSourceModel;
import dev.pulse.cosmetics.pulserender.geo.GeoModel;
import dev.pulse.cosmetics.pulserender.geo.GeoModelParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PulseSourceModelLoader {
    private static final Map<Integer, PulseSourceModel> CACHE = new ConcurrentHashMap<Integer, PulseSourceModel>();

    static PulseSourceModel get(CosmeticEntry entry) {
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY || entry.modelResource() == null) {
            return null;
        }
        return CACHE.computeIfAbsent(entry.id(), ignored -> PulseSourceModelLoader.load(entry));
    }

    public static void preload(CosmeticEntry entry) {
        PulseSourceModelLoader.get(entry);
    }

    public static Placement placement(CosmeticEntry entry) {
        PulseSourceModel model = PulseSourceModelLoader.get(entry);
        return model == null ? null : new Placement(model.x, model.y, model.z);
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    private static PulseSourceModel load(CosmeticEntry entry) {
        try (InputStream in = PulseSourceModelLoader.class.getClassLoader().getResourceAsStream(entry.modelResource());){
            if (in == null) {
                PulseSourceModel pulseSourceModel = null;
                return pulseSourceModel;
            }
            JsonObject root = JsonParser.parseReader((Reader)new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject modelObject = PulseSourceModelLoader.object(root, "model");
            if (modelObject == null) {
                PulseSourceModel pulseSourceModel = null;
                return pulseSourceModel;
            }
            GeoModel geo = GeoModelParser.parse(modelObject.toString());
            if (geo == null) {
                PulseSourceModel pulseSourceModel = null;
                return pulseSourceModel;
            }
            PulseSourceModel pulseSourceModel = new PulseSourceModel(entry.id(), PulseSourceModelLoader.string(root, "name", entry.name()), PulseSourceModelLoader.integer(root, "pos", 1), PulseSourceModelLoader.number(root, "scale", 1.0f), PulseSourceModelLoader.number(root, "x", 0.0f), PulseSourceModelLoader.number(root, "y", 0.0f), PulseSourceModelLoader.number(root, "z", 0.0f), PulseSourceModelLoader.number(root, "yaw", 0.0f), PulseSourceModelLoader.number(root, "pitch", 0.0f), PulseSourceModelLoader.number(root, "roll", 0.0f), geo, PulseSourceModelLoader.parseAnimations(root));
            return pulseSourceModel;
        }
        catch (Exception e) {
            System.err.println("[PulseCosmetics] Pulse renderer failed to load " + entry.name() + ": " + String.valueOf(e));
            return null;
        }
    }

    private static Map<String, PulseSourceModel.AnimationData> parseAnimations(JsonObject root) {
        JsonObject animations;
        LinkedHashMap<String, PulseSourceModel.AnimationData> result = new LinkedHashMap<String, PulseSourceModel.AnimationData>();
        JsonObject animationRoot = PulseSourceModelLoader.object(root, "animation");
        JsonObject jsonObject = animations = animationRoot == null ? null : PulseSourceModelLoader.object(animationRoot, "animations");
        if (animations == null) {
            return result;
        }
        for (Map.Entry animEntry : animations.entrySet()) {
            if (!((JsonElement)animEntry.getValue()).isJsonObject()) continue;
            JsonObject animation = ((JsonElement)animEntry.getValue()).getAsJsonObject();
            boolean loop = PulseSourceModelLoader.bool(animation, "loop", true);
            float length = PulseSourceModelLoader.number(animation, "animation_length", 1.0f);
            LinkedHashMap<String, PulseSourceModel.BoneAnimationData> bones = new LinkedHashMap<String, PulseSourceModel.BoneAnimationData>();
            JsonObject boneObject = PulseSourceModelLoader.object(animation, "bones");
            if (boneObject != null) {
                for (Map.Entry boneEntry : boneObject.entrySet()) {
                    if (!((JsonElement)boneEntry.getValue()).isJsonObject()) continue;
                    JsonObject b = ((JsonElement)boneEntry.getValue()).getAsJsonObject();
                    bones.put((String)boneEntry.getKey(), new PulseSourceModel.BoneAnimationData(PulseSourceModelLoader.parseChannel(b.get("rotation"), new float[]{0.0f, 0.0f, 0.0f}), PulseSourceModelLoader.parseChannel(b.get("position"), new float[]{0.0f, 0.0f, 0.0f}), PulseSourceModelLoader.parseChannel(b.get("scale"), new float[]{1.0f, 1.0f, 1.0f})));
                }
            }
            result.put((String)animEntry.getKey(), new PulseSourceModel.AnimationData((String)animEntry.getKey(), loop, length, bones));
        }
        return result;
    }

    private static PulseSourceModel.Channel parseChannel(JsonElement element, float[] fallback) {
        PulseSourceModel.Channel channel = new PulseSourceModel.Channel();
        if (element == null || element.isJsonNull()) {
            return channel;
        }
        if (element.isJsonArray() || element.isJsonPrimitive()) {
            channel.constant = PulseSourceModelLoader.vector(element, fallback);
            return channel;
        }
        if (!element.isJsonObject()) {
            return channel;
        }
        JsonObject object = element.getAsJsonObject();
        for (Map.Entry entry : object.entrySet()) {
            try {
                float t = Float.parseFloat((String)entry.getKey());
                channel.keys.put(Float.valueOf(t), PulseSourceModelLoader.keyVector((JsonElement)entry.getValue(), fallback));
            }
            catch (NumberFormatException numberFormatException) {}
        }
        return channel;
    }

    private static float[] keyVector(JsonElement value, float[] fallback) {
        if (value != null && value.isJsonObject()) {
            JsonObject o = value.getAsJsonObject();
            if (o.has("post")) {
                return PulseSourceModelLoader.vector(o.get("post"), fallback);
            }
            if (o.has("pre")) {
                return PulseSourceModelLoader.vector(o.get("pre"), fallback);
            }
            if (o.has("vector")) {
                return PulseSourceModelLoader.vector(o.get("vector"), fallback);
            }
        }
        return PulseSourceModelLoader.vector(value, fallback);
    }

    private static float[] vector(JsonElement element, float[] fallback) {
        if (element == null || element.isJsonNull()) {
            return (float[])fallback.clone();
        }
        if (element.isJsonPrimitive()) {
            float n;
            try {
                n = element.getAsFloat();
            }
            catch (Exception e) {
                return (float[])fallback.clone();
            }
            return new float[]{n, n, n};
        }
        if (!element.isJsonArray()) {
            return (float[])fallback.clone();
        }
        JsonArray a = element.getAsJsonArray();
        float[] result = (float[])fallback.clone();
        for (int i = 0; i < Math.min(3, a.size()); ++i) {
            try {
                result[i] = a.get(i).getAsFloat();
                continue;
            }
            catch (Exception exception) {
                // empty catch block
            }
        }
        return result;
    }

    private static JsonObject object(JsonObject root, String key) {
        return root != null && root.has(key) && root.get(key).isJsonObject() ? root.getAsJsonObject(key) : null;
    }

    private static float number(JsonObject root, String key, float fallback) {
        try {
            return root.has(key) ? root.get(key).getAsFloat() : fallback;
        }
        catch (Exception e) {
            return fallback;
        }
    }

    private static int integer(JsonObject root, String key, int fallback) {
        try {
            return root.has(key) ? root.get(key).getAsInt() : fallback;
        }
        catch (Exception e) {
            return fallback;
        }
    }

    private static boolean bool(JsonObject root, String key, boolean fallback) {
        try {
            return root.has(key) ? root.get(key).getAsBoolean() : fallback;
        }
        catch (Exception e) {
            return fallback;
        }
    }

    private static String string(JsonObject root, String key, String fallback) {
        try {
            return root.has(key) ? root.get(key).getAsString() : fallback;
        }
        catch (Exception e) {
            return fallback;
        }
    }

    private PulseSourceModelLoader() {
    }

    public record Placement(float x, float y, float z) {
    }
}

