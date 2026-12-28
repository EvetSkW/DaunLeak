/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  com.google.gson.JsonPrimitive
 */
package dev.pulse.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticKind;
import dev.pulse.cosmetics.ParsedCosmeticModel;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CosmeticModelLoader {
    private static final Map<Integer, ParsedCosmeticModel> CACHE = new HashMap<Integer, ParsedCosmeticModel>();

    public static ParsedCosmeticModel get(CosmeticEntry entry) {
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY || entry.modelResource() == null) {
            return null;
        }
        return CACHE.computeIfAbsent(entry.id(), id -> CosmeticModelLoader.load(entry));
    }

    /*
     * Enabled aggressive exception aggregation
     */
    private static ParsedCosmeticModel load(CosmeticEntry entry) {
        try (InputStream in = CosmeticModelLoader.class.getClassLoader().getResourceAsStream(entry.modelResource());){
            JsonArray geoms;
            if (in == null) {
                ParsedCosmeticModel parsedCosmeticModel = null;
                return parsedCosmeticModel;
            }
            JsonObject root = JsonParser.parseReader((Reader)new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            float globalScale = CosmeticModelLoader.f(root, "scale", 1.0f);
            ParsedCosmeticModel.Vec3 globalOffset = new ParsedCosmeticModel.Vec3(CosmeticModelLoader.f(root, "x", 0.0f), CosmeticModelLoader.f(root, "y", 0.0f), CosmeticModelLoader.f(root, "z", 0.0f));
            ParsedCosmeticModel.Vec3 globalRotation = new ParsedCosmeticModel.Vec3(CosmeticModelLoader.f(root, "pitch", 0.0f), CosmeticModelLoader.f(root, "yaw", 0.0f), CosmeticModelLoader.f(root, "roll", 0.0f));
            JsonObject modelObj = CosmeticModelLoader.obj(root, "model");
            JsonArray jsonArray = geoms = modelObj == null ? null : CosmeticModelLoader.arr(modelObj, "minecraft:geometry");
            if (geoms == null || geoms.size() == 0) {
                ParsedCosmeticModel parsedCosmeticModel = null;
                return parsedCosmeticModel;
            }
            JsonObject geom = geoms.get(0).getAsJsonObject();
            JsonObject description = CosmeticModelLoader.obj(geom, "description");
            float texW = description == null ? (float)Math.max(1, entry.textureWidth()) : CosmeticModelLoader.f(description, "texture_width", Math.max(1, entry.textureWidth()));
            float texH = description == null ? (float)Math.max(1, entry.textureHeight()) : CosmeticModelLoader.f(description, "texture_height", Math.max(1, entry.textureHeight()));
            Map<String, ParsedCosmeticModel.BoneStyle> styles = CosmeticModelLoader.parseStyles(root);
            LinkedHashMap<String, ParsedCosmeticModel.Bone> bones = new LinkedHashMap<String, ParsedCosmeticModel.Bone>();
            JsonArray boneArray = CosmeticModelLoader.arr(geom, "bones");
            if (boneArray != null) {
                for (JsonElement element : boneArray) {
                    if (!element.isJsonObject()) continue;
                    JsonObject b = element.getAsJsonObject();
                    String name = CosmeticModelLoader.s(b, "name", "bone_" + bones.size());
                    String parent = CosmeticModelLoader.s(b, "parent", "");
                    ParsedCosmeticModel.Vec3 pivot = CosmeticModelLoader.vec(b.get("pivot"), ParsedCosmeticModel.Vec3.ZERO);
                    ParsedCosmeticModel.Vec3 rotation = CosmeticModelLoader.vec(b.get("rotation"), ParsedCosmeticModel.Vec3.ZERO);
                    ArrayList<ParsedCosmeticModel.Cube> cubes = new ArrayList<ParsedCosmeticModel.Cube>();
                    JsonArray cubeArray = CosmeticModelLoader.arr(b, "cubes");
                    if (cubeArray != null) {
                        for (JsonElement ce : cubeArray) {
                            if (!ce.isJsonObject()) continue;
                            JsonObject c = ce.getAsJsonObject();
                            ParsedCosmeticModel.Vec3 origin = CosmeticModelLoader.vec(c.get("origin"), ParsedCosmeticModel.Vec3.ZERO);
                            ParsedCosmeticModel.Vec3 size = CosmeticModelLoader.vec(c.get("size"), ParsedCosmeticModel.Vec3.ZERO);
                            ParsedCosmeticModel.Vec3 cpivot = CosmeticModelLoader.vec(c.get("pivot"), pivot);
                            ParsedCosmeticModel.Vec3 crot = CosmeticModelLoader.vec(c.get("rotation"), ParsedCosmeticModel.Vec3.ZERO);
                            float inflate = CosmeticModelLoader.f(c, "inflate", 0.0f);
                            EnumMap<ParsedCosmeticModel.Side, ParsedCosmeticModel.Face> faces = CosmeticModelLoader.parseFaces(c.get("uv"), size);
                            cubes.add(new ParsedCosmeticModel.Cube(origin, size, cpivot, crot, inflate, faces));
                        }
                    }
                    bones.put(name, new ParsedCosmeticModel.Bone(name, parent, pivot, rotation, cubes, styles.getOrDefault(name, ParsedCosmeticModel.BoneStyle.DEFAULT)));
                }
            }
            Map<String, ParsedCosmeticModel.Animation> animations = CosmeticModelLoader.parseAnimations(root);
            ParsedCosmeticModel parsedCosmeticModel = new ParsedCosmeticModel(texW, texH, globalScale, globalOffset, globalRotation, bones, animations);
            return parsedCosmeticModel;
        }
        catch (Exception e) {
            System.err.println("[PulseCosmetics] Failed loading " + entry.name() + ": " + String.valueOf(e));
            return null;
        }
    }

    private static Map<String, ParsedCosmeticModel.BoneStyle> parseStyles(JsonObject root) {
        HashMap<String, ParsedCosmeticModel.BoneStyle> out = new HashMap<String, ParsedCosmeticModel.BoneStyle>();
        JsonArray models = CosmeticModelLoader.arr(root, "models");
        if (models == null) {
            return out;
        }
        for (JsonElement e : models) {
            JsonObject o;
            String name;
            if (!e.isJsonObject() || (name = CosmeticModelLoader.s(o = e.getAsJsonObject(), "name", "")).isBlank()) continue;
            boolean visible = !o.has("visible") || o.get("visible").getAsBoolean();
            float scale = CosmeticModelLoader.f(o, "scale", 1.0f);
            ParsedCosmeticModel.Vec3 offset = new ParsedCosmeticModel.Vec3(CosmeticModelLoader.f(o, "x", 0.0f), CosmeticModelLoader.f(o, "y", 0.0f), CosmeticModelLoader.f(o, "z", 0.0f));
            ParsedCosmeticModel.Vec3 rotation = new ParsedCosmeticModel.Vec3(CosmeticModelLoader.f(o, "pitch", 0.0f), CosmeticModelLoader.f(o, "yaw", 0.0f), CosmeticModelLoader.f(o, "roll", 0.0f));
            int color = o.has("color") ? o.get("color").getAsInt() : 0xFFFFFF;
            out.put(name, new ParsedCosmeticModel.BoneStyle(visible, scale, offset, rotation, color));
        }
        return out;
    }

    private static EnumMap<ParsedCosmeticModel.Side, ParsedCosmeticModel.Face> parseFaces(JsonElement uv, ParsedCosmeticModel.Vec3 size) {
        EnumMap<ParsedCosmeticModel.Side, ParsedCosmeticModel.Face> out = new EnumMap<ParsedCosmeticModel.Side, ParsedCosmeticModel.Face>(ParsedCosmeticModel.Side.class);
        if (uv == null || uv.isJsonNull()) {
            return out;
        }
        if (uv.isJsonObject()) {
            JsonObject o = uv.getAsJsonObject();
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.NORTH, o.get("north"));
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.SOUTH, o.get("south"));
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.EAST, o.get("east"));
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.WEST, o.get("west"));
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.UP, o.get("up"));
            CosmeticModelLoader.addFace(out, ParsedCosmeticModel.Side.DOWN, o.get("down"));
            return out;
        }
        if (uv.isJsonArray() && uv.getAsJsonArray().size() >= 2) {
            JsonArray a = uv.getAsJsonArray();
            float u = a.get(0).getAsFloat();
            float v = a.get(1).getAsFloat();
            float sx = Math.abs(size.x());
            float sy = Math.abs(size.y());
            float sz = Math.abs(size.z());
            out.put(ParsedCosmeticModel.Side.NORTH, new ParsedCosmeticModel.Face(u + sz, v + sz, sx, sy));
            out.put(ParsedCosmeticModel.Side.SOUTH, new ParsedCosmeticModel.Face(u + sz + sx + sz, v + sz, sx, sy));
            out.put(ParsedCosmeticModel.Side.WEST, new ParsedCosmeticModel.Face(u, v + sz, sz, sy));
            out.put(ParsedCosmeticModel.Side.EAST, new ParsedCosmeticModel.Face(u + sz + sx, v + sz, sz, sy));
            out.put(ParsedCosmeticModel.Side.UP, new ParsedCosmeticModel.Face(u + sz, v, sx, sz));
            out.put(ParsedCosmeticModel.Side.DOWN, new ParsedCosmeticModel.Face(u + sz + sx, v, sx, sz));
        }
        return out;
    }

    private static void addFace(EnumMap<ParsedCosmeticModel.Side, ParsedCosmeticModel.Face> out, ParsedCosmeticModel.Side side, JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject o = element.getAsJsonObject();
        ParsedCosmeticModel.Vec3 uv = CosmeticModelLoader.vec2(o.get("uv"));
        ParsedCosmeticModel.Vec3 sz = CosmeticModelLoader.vec2(o.get("uv_size"));
        out.put(side, new ParsedCosmeticModel.Face(uv.x(), uv.y(), sz.x(), sz.y()));
    }

    private static Map<String, ParsedCosmeticModel.Animation> parseAnimations(JsonObject root) {
        JsonObject animations;
        LinkedHashMap<String, ParsedCosmeticModel.Animation> out = new LinkedHashMap<String, ParsedCosmeticModel.Animation>();
        JsonObject animationRoot = CosmeticModelLoader.obj(root, "animation");
        JsonObject jsonObject = animations = animationRoot == null ? null : CosmeticModelLoader.obj(animationRoot, "animations");
        if (animations == null) {
            return out;
        }
        for (Map.Entry ae : animations.entrySet()) {
            if (!((JsonElement)ae.getValue()).isJsonObject()) continue;
            JsonObject a = ((JsonElement)ae.getValue()).getAsJsonObject();
            float length = CosmeticModelLoader.f(a, "animation_length", 1.0f);
            HashMap<String, ParsedCosmeticModel.AnimatedBone> boneMap = new HashMap<String, ParsedCosmeticModel.AnimatedBone>();
            JsonObject bones = CosmeticModelLoader.obj(a, "bones");
            if (bones != null) {
                for (Map.Entry be : bones.entrySet()) {
                    if (!((JsonElement)be.getValue()).isJsonObject()) continue;
                    JsonObject bo = ((JsonElement)be.getValue()).getAsJsonObject();
                    boneMap.put((String)be.getKey(), new ParsedCosmeticModel.AnimatedBone(CosmeticModelLoader.channel(bo.get("rotation"), ParsedCosmeticModel.Vec3.ZERO), CosmeticModelLoader.channel(bo.get("position"), ParsedCosmeticModel.Vec3.ZERO), CosmeticModelLoader.channel(bo.get("scale"), ParsedCosmeticModel.Vec3.ONE)));
                }
            }
            out.put((String)ae.getKey(), new ParsedCosmeticModel.Animation((String)ae.getKey(), length, boneMap));
        }
        return out;
    }

    private static ParsedCosmeticModel.Channel channel(JsonElement element, ParsedCosmeticModel.Vec3 defaultScalarBase) {
        ParsedCosmeticModel.Channel ch = new ParsedCosmeticModel.Channel();
        if (element == null || element.isJsonNull()) {
            return ch;
        }
        if (element.isJsonPrimitive()) {
            float v = CosmeticModelLoader.number(element, defaultScalarBase.x());
            ch.constant = new ParsedCosmeticModel.Vec3(v, v, v);
            return ch;
        }
        if (element.isJsonArray()) {
            ch.constant = CosmeticModelLoader.vec(element, defaultScalarBase);
            return ch;
        }
        if (!element.isJsonObject()) {
            return ch;
        }
        JsonObject o = element.getAsJsonObject();
        for (Map.Entry e : o.entrySet()) {
            try {
                float t = Float.parseFloat((String)e.getKey());
                ch.keys.put(Float.valueOf(t), CosmeticModelLoader.vecKey((JsonElement)e.getValue(), defaultScalarBase));
            }
            catch (NumberFormatException numberFormatException) {}
        }
        return ch;
    }

    private static ParsedCosmeticModel.Vec3 vecKey(JsonElement e, ParsedCosmeticModel.Vec3 fallback) {
        if (e != null && e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("post")) {
                return CosmeticModelLoader.vec(o.get("post"), fallback);
            }
            if (o.has("pre")) {
                return CosmeticModelLoader.vec(o.get("pre"), fallback);
            }
        }
        return CosmeticModelLoader.vec(e, fallback);
    }

    private static ParsedCosmeticModel.Vec3 vec(JsonElement e, ParsedCosmeticModel.Vec3 fallback) {
        if (e == null || e.isJsonNull()) {
            return fallback;
        }
        if (e.isJsonPrimitive()) {
            float n = CosmeticModelLoader.number(e, fallback.x());
            return new ParsedCosmeticModel.Vec3(n, n, n);
        }
        if (!e.isJsonArray()) {
            return fallback;
        }
        JsonArray a = e.getAsJsonArray();
        float x = a.size() > 0 ? CosmeticModelLoader.number(a.get(0), fallback.x()) : fallback.x();
        float y = a.size() > 1 ? CosmeticModelLoader.number(a.get(1), fallback.y()) : fallback.y();
        float z = a.size() > 2 ? CosmeticModelLoader.number(a.get(2), fallback.z()) : fallback.z();
        return new ParsedCosmeticModel.Vec3(x, y, z);
    }

    private static ParsedCosmeticModel.Vec3 vec2(JsonElement e) {
        if (e == null || !e.isJsonArray()) {
            return ParsedCosmeticModel.Vec3.ZERO;
        }
        JsonArray a = e.getAsJsonArray();
        return new ParsedCosmeticModel.Vec3(a.size() > 0 ? CosmeticModelLoader.number(a.get(0), 0.0f) : 0.0f, a.size() > 1 ? CosmeticModelLoader.number(a.get(1), 0.0f) : 0.0f, 0.0f);
    }

    private static float number(JsonElement e, float fallback) {
        try {
            if (e == null || e.isJsonNull()) {
                return fallback;
            }
            if (e.isJsonPrimitive()) {
                JsonPrimitive p = e.getAsJsonPrimitive();
                if (p.isNumber()) {
                    return p.getAsFloat();
                }
                if (p.isString()) {
                    return Float.parseFloat(p.getAsString());
                }
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        return fallback;
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    private static JsonArray arr(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : null;
    }

    private static float f(JsonObject o, String key, float fallback) {
        return o != null && o.has(key) ? CosmeticModelLoader.number(o.get(key), fallback) : fallback;
    }

    private static String s(JsonObject o, String key, String fallback) {
        try {
            return o != null && o.has(key) ? o.get(key).getAsString() : fallback;
        }
        catch (Exception e) {
            return fallback;
        }
    }

    private CosmeticModelLoader() {
    }
}

