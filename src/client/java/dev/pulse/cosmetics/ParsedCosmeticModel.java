/*
 * Decompiled with CFR 0.152.
 */
package dev.pulse.cosmetics;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

final class ParsedCosmeticModel {
    final float textureWidth;
    final float textureHeight;
    final float globalScale;
    final Vec3 globalOffset;
    final Vec3 globalRotation;
    final LinkedHashMap<String, Bone> bones;
    final Map<String, Animation> animations;
    final List<String> roots;
    final Vec3 minBounds;
    final Vec3 maxBounds;

    ParsedCosmeticModel(float textureWidth, float textureHeight, float globalScale, Vec3 globalOffset, Vec3 globalRotation, LinkedHashMap<String, Bone> bones, Map<String, Animation> animations) {
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.globalScale = globalScale;
        this.globalOffset = globalOffset;
        this.globalRotation = globalRotation;
        this.bones = bones;
        this.animations = animations;
        ArrayList<String> r = new ArrayList<String>();
        for (Bone bone : bones.values()) {
            if (bone.parent != null && !bone.parent.isBlank() && bones.containsKey(bone.parent)) continue;
            r.add(bone.name);
        }
        this.roots = List.copyOf(r);
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (Bone bone : bones.values()) {
            for (Cube cube : bone.cubes) {
                float x0 = Math.min(cube.origin.x(), cube.origin.x() + cube.size.x()) - cube.inflate;
                float y0 = Math.min(cube.origin.y(), cube.origin.y() + cube.size.y()) - cube.inflate;
                float z0 = Math.min(cube.origin.z(), cube.origin.z() + cube.size.z()) - cube.inflate;
                float x1 = Math.max(cube.origin.x(), cube.origin.x() + cube.size.x()) + cube.inflate;
                float y1 = Math.max(cube.origin.y(), cube.origin.y() + cube.size.y()) + cube.inflate;
                float z1 = Math.max(cube.origin.z(), cube.origin.z() + cube.size.z()) + cube.inflate;
                minX = Math.min(minX, x0);
                minY = Math.min(minY, y0);
                minZ = Math.min(minZ, z0);
                maxX = Math.max(maxX, x1);
                maxY = Math.max(maxY, y1);
                maxZ = Math.max(maxZ, z1);
            }
        }
        if (!Float.isFinite(minX)) {
            maxZ = 0.0f;
            maxY = 0.0f;
            maxX = 0.0f;
            minZ = 0.0f;
            minY = 0.0f;
            minX = 0.0f;
        }
        this.minBounds = new Vec3(minX, minY, minZ);
        this.maxBounds = new Vec3(maxX, maxY, maxZ);
    }

    Vec3 firstRootPivot() {
        if (this.roots.isEmpty()) {
            return Vec3.ZERO;
        }
        Bone root = this.bones.get(this.roots.get(0));
        return root == null ? Vec3.ZERO : root.pivot;
    }

    String chooseAnimation(boolean gliding, boolean swimming, boolean sneaking, boolean moving) {
        String s;
        if (this.animations.isEmpty()) {
            return null;
        }
        if (gliding && (s = this.findAnimation("elytra", "flying", "fly")) != null) {
            return s;
        }
        if (swimming && (s = this.findAnimation("swimming", "swim", "water")) != null) {
            return s;
        }
        if (sneaking && (s = this.findAnimation("sneak", "crouch")) != null) {
            return s;
        }
        if (moving && (s = this.findAnimation("walking", "walk", "moving", "move", "run")) != null) {
            return s;
        }
        String idle = this.findAnimation("idle", "afk");
        if (idle != null) {
            return idle;
        }
        return this.animations.keySet().iterator().next();
    }

    private String findAnimation(String ... needles) {
        for (String name : this.animations.keySet()) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (String needle : needles) {
                if (!lower.contains(needle)) continue;
                return name;
            }
        }
        return null;
    }

    record Vec3(float x, float y, float z) {
        static final Vec3 ZERO = new Vec3(0.0f, 0.0f, 0.0f);
        static final Vec3 ONE = new Vec3(1.0f, 1.0f, 1.0f);

        Vec3 add(Vec3 other) {
            return new Vec3(this.x + other.x, this.y + other.y, this.z + other.z);
        }

        Vec3 mul(Vec3 other) {
            return new Vec3(this.x * other.x, this.y * other.y, this.z * other.z);
        }
    }

    static final class Bone {
        final String name;
        final String parent;
        final Vec3 pivot;
        final Vec3 rotation;
        final List<Cube> cubes;
        final BoneStyle style;

        Bone(String name, String parent, Vec3 pivot, Vec3 rotation, List<Cube> cubes, BoneStyle style) {
            this.name = name;
            this.parent = parent;
            this.pivot = pivot;
            this.rotation = rotation;
            this.cubes = cubes;
            this.style = style;
        }
    }

    static final class Cube {
        final Vec3 origin;
        final Vec3 size;
        final Vec3 pivot;
        final Vec3 rotation;
        final float inflate;
        final EnumMap<Side, Face> faces;

        Cube(Vec3 origin, Vec3 size, Vec3 pivot, Vec3 rotation, float inflate, EnumMap<Side, Face> faces) {
            this.origin = origin;
            this.size = size;
            this.pivot = pivot;
            this.rotation = rotation;
            this.inflate = inflate;
            this.faces = faces;
        }
    }

    static final class Channel {
        final NavigableMap<Float, Vec3> keys = new TreeMap<Float, Vec3>();
        Vec3 constant;

        Channel() {
        }

        boolean isEmpty() {
            return this.constant == null && this.keys.isEmpty();
        }

        Vec3 sample(float t, Vec3 fallback) {
            if (this.constant != null) {
                return this.constant;
            }
            if (this.keys.isEmpty()) {
                return fallback;
            }
            if (this.keys.size() == 1) {
                return this.keys.firstEntry().getValue();
            }
            Map.Entry<Float, Vec3> first = this.keys.firstEntry();
            Map.Entry<Float, Vec3> last = this.keys.lastEntry();
            if (t <= first.getKey().floatValue()) {
                return first.getValue();
            }
            if (t >= last.getKey().floatValue()) {
                return last.getValue();
            }
            Map.Entry<Float, Vec3> a = this.keys.floorEntry(Float.valueOf(t));
            Map.Entry<Float, Vec3> b = this.keys.ceilingEntry(Float.valueOf(t));
            if (a == null) {
                return first.getValue();
            }
            if (b == null) {
                return last.getValue();
            }
            if (Objects.equals(a.getKey(), b.getKey())) {
                return a.getValue();
            }
            float q = (t - a.getKey().floatValue()) / (b.getKey().floatValue() - a.getKey().floatValue());
            q = Math.max(0.0f, Math.min(1.0f, q));
            q = q * q * (3.0f - 2.0f * q);
            Vec3 av = a.getValue();
            Vec3 bv = b.getValue();
            return new Vec3(av.x() + (bv.x() - av.x()) * q, av.y() + (bv.y() - av.y()) * q, av.z() + (bv.z() - av.z()) * q);
        }
    }

    record AnimatedBone(Channel rotation, Channel position, Channel scale) {
    }

    static final class Animation {
        final String name;
        final float length;
        final Map<String, AnimatedBone> bones;

        Animation(String name, float length, Map<String, AnimatedBone> bones) {
            this.name = name;
            this.length = Math.max(length, 0.001f);
            this.bones = bones;
        }
    }

    static enum Side {
        NORTH,
        SOUTH,
        EAST,
        WEST,
        UP,
        DOWN;

    }

    record Face(float u, float v, float width, float height) {
    }

    record BoneStyle(boolean visible, float scale, Vec3 offset, Vec3 rotation, int color) {
        static final BoneStyle DEFAULT = new BoneStyle(true, 1.0f, Vec3.ZERO, Vec3.ZERO, 0xFFFFFF);
    }
}

