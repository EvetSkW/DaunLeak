/*
 * Decompiled with CFR 0.152.
 */
package dev.pulse.cosmetics.pulserender.geo;

import dev.pulse.cosmetics.pulserender.geo.GeoQuad;
import dev.pulse.cosmetics.pulserender.geo.Vec3F;

public class GeoCube {
    public GeoQuad[] quads = new GeoQuad[6];
    public Vec3F size;
    public Vec3F pivot;
    public Vec3F rotation;
    public float inflate;
    public boolean mirror;

    public GeoCube(float var1, float var2, float var3) {
        this.size = new Vec3F(var1, var2, var3);
        this.pivot = new Vec3F(0.0f, 0.0f, 0.0f);
        this.rotation = new Vec3F(0.0f, 0.0f, 0.0f);
        this.inflate = 0.0f;
        this.mirror = false;
    }
}

