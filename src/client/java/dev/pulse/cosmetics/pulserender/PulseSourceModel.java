/*
 * Decompiled with CFR 0.152.
 */
package dev.pulse.cosmetics.pulserender;

import dev.pulse.cosmetics.pulserender.geo.GeoBone;
import dev.pulse.cosmetics.pulserender.geo.GeoModel;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

final class PulseSourceModel {
    final int id;
    final String name;
    final int position;
    final float scale;
    final float x;
    final float y;
    final float z;
    final float yaw;
    final float pitch;
    final float roll;
    final GeoModel model;
    final Map<String, AnimationData> animations;
    final Map<String, float[]> initialBoneTransforms = new HashMap<String, float[]>();

    PulseSourceModel(int id, String name, int position, float scale, float x, float y, float z, float yaw, float pitch, float roll, GeoModel model, Map<String, AnimationData> animations) {
        this.id = id;
        this.name = name;
        this.position = position;
        this.scale = scale;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.roll = roll;
        this.model = model;
        this.animations = animations;
        for (GeoBone bone : model.topLevelBones) {
            this.saveBoneRecursive(bone);
        }
    }

    private void saveBoneRecursive(GeoBone bone) {
        this.initialBoneTransforms.put(bone.name, new float[]{bone.getRotationX(), bone.getRotationY(), bone.getRotationZ(), bone.getPositionX(), bone.getPositionY(), bone.getPositionZ(), bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()});
        for (GeoBone child : bone.childBones) {
            this.saveBoneRecursive(child);
        }
    }

    void resetBones() {
        for (GeoBone bone : this.model.topLevelBones) {
            this.resetBoneRecursive(bone);
        }
    }

    private void resetBoneRecursive(GeoBone bone) {
        float[] base = this.initialBoneTransforms.get(bone.name);
        if (base != null) {
            bone.setRotationX(base[0]);
            bone.setRotationY(base[1]);
            bone.setRotationZ(base[2]);
            bone.setPositionX(base[3]);
            bone.setPositionY(base[4]);
            bone.setPositionZ(base[5]);
            bone.setScaleX(base[6]);
            bone.setScaleY(base[7]);
            bone.setScaleZ(base[8]);
        }
        for (GeoBone child : bone.childBones) {
            this.resetBoneRecursive(child);
        }
    }

    GeoBone findBone(String name) {
        return this.model.getBone(name).orElse(null);
    }

    String chooseAnimation(boolean gliding, boolean swimming, boolean sneaking, boolean moving) {
        String s;
        if (this.animations.isEmpty()) {
            return null;
        }
        if (gliding && (s = this.find("elytra", "flying", "fly")) != null) {
            return s;
        }
        if (swimming) {
            if (moving && (s = this.findAll("moving", "water")) != null) {
                return s;
            }
            s = this.find("swimming", "swim");
            if (s != null) {
                return s;
            }
            s = this.findAll("idle", "water");
            if (s != null) {
                return s;
            }
            s = this.findAll("main", "water");
            if (s != null) {
                return s;
            }
        }
        if (sneaking) {
            if (moving && (s = this.findAll("moving", "sneak")) != null) {
                return s;
            }
            s = this.findAll("idle", "sneak");
            if (s != null) {
                return s;
            }
            s = this.findAll("main", "sneak");
            if (s != null) {
                return s;
            }
            s = this.find("sneak", "crouch");
            if (s != null) {
                return s;
            }
        }
        if (moving && (s = this.find("walking", "walk", "moving", "move", "run")) != null && !PulseSourceModel.lower(s).contains("water") && !PulseSourceModel.lower(s).contains("sneak")) {
            return s;
        }
        String idle = this.findExactOrContains("idle");
        if (idle != null && !PulseSourceModel.lower(idle).contains("water") && !PulseSourceModel.lower(idle).contains("sneak")) {
            return idle;
        }
        String main = this.findExactOrContains("main");
        if (main != null && !PulseSourceModel.lower(main).contains("water") && !PulseSourceModel.lower(main).contains("sneak")) {
            return main;
        }
        for (String name : this.animations.keySet()) {
            String l = PulseSourceModel.lower(name);
            if (l.contains("gui") || l.contains("preview")) continue;
            return name;
        }
        return this.animations.keySet().iterator().next();
    }

    private String find(String ... needles) {
        for (String name : this.animations.keySet()) {
            String l = PulseSourceModel.lower(name);
            for (String needle : needles) {
                if (!l.contains(needle)) continue;
                return name;
            }
        }
        return null;
    }

    private String findAll(String ... needles) {
        for (String name : this.animations.keySet()) {
            String l = PulseSourceModel.lower(name);
            boolean ok = true;
            for (String needle : needles) {
                ok &= l.contains(needle);
            }
            if (!ok) continue;
            return name;
        }
        return null;
    }

    private String findExactOrContains(String needle) {
        for (String name : this.animations.keySet()) {
            if (!PulseSourceModel.lower(name).equals(needle)) continue;
            return name;
        }
        return this.find(needle);
    }

    private static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    static final class Channel {
        final NavigableMap<Float, float[]> keys = new TreeMap<Float, float[]>();
        float[] constant;

        Channel() {
        }

        boolean isEmpty() {
            return this.constant == null && this.keys.isEmpty();
        }

        float[] sample(float time, float[] fallback) {
            if (this.constant != null) {
                return this.constant;
            }
            if (this.keys.isEmpty()) {
                return fallback;
            }
            if (this.keys.size() == 1) {
                return this.keys.firstEntry().getValue();
            }
            Map.Entry<Float, float[]> first = this.keys.firstEntry();
            Map.Entry<Float, float[]> last = this.keys.lastEntry();
            if (time <= first.getKey().floatValue()) {
                return first.getValue();
            }
            if (time >= last.getKey().floatValue()) {
                return last.getValue();
            }
            Map.Entry<Float, float[]> a = this.keys.floorEntry(Float.valueOf(time));
            Map.Entry<Float, float[]> b = this.keys.ceilingEntry(Float.valueOf(time));
            if (a == null) {
                return first.getValue();
            }
            if (b == null) {
                return last.getValue();
            }
            if (Objects.equals(a.getKey(), b.getKey())) {
                return a.getValue();
            }
            float q = (time - a.getKey().floatValue()) / (b.getKey().floatValue() - a.getKey().floatValue());
            q = Math.max(0.0f, Math.min(1.0f, q));
            float[] av = a.getValue();
            float[] bv = b.getValue();
            return new float[]{av[0] + q * (bv[0] - av[0]), av[1] + q * (bv[1] - av[1]), av[2] + q * (bv[2] - av[2])};
        }
    }

    static final class BoneAnimationData {
        final Channel rotation;
        final Channel position;
        final Channel scale;

        BoneAnimationData(Channel rotation, Channel position, Channel scale) {
            this.rotation = rotation;
            this.position = position;
            this.scale = scale;
        }
    }

    static final class AnimationData {
        final String name;
        final boolean loop;
        final float length;
        final Map<String, BoneAnimationData> bones;

        AnimationData(String name, boolean loop, float length, Map<String, BoneAnimationData> bones) {
            this.name = name;
            this.loop = loop;
            this.length = Math.max(0.001f, length);
            this.bones = bones;
        }
    }
}

