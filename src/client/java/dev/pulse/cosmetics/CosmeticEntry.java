/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.util.Identifier
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticKind;
import net.minecraft.util.Identifier;

public record CosmeticEntry(int id, CosmeticCategory category, String name, CosmeticKind kind, String modelResource, String textureResource, String previewResource, int textureWidth, int textureHeight, int frameCount, int frameWidth, int frameHeight, int frameTime, int price) {
    public Identifier textureId() {
        return this.textureResource == null ? null : Identifier.of((String)this.textureResource);
    }
}

