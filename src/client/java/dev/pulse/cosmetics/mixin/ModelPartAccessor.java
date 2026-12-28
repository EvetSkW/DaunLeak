/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.model.ModelPart
 *  net.minecraft.client.model.ModelPart$Cuboid
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Mutable
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package dev.pulse.cosmetics.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value={ModelPart.class})
public interface ModelPartAccessor {
    @Accessor(value="cuboids")
    public List<ModelPart.Cuboid> pulsecosmetics$getCuboids();

    @Mutable
    @Accessor(value="cuboids")
    public void pulsecosmetics$setCuboids(List<ModelPart.Cuboid> var1);

    @Accessor(value="children")
    public Map<String, ModelPart> pulsecosmetics$getChildren();

    @Mutable
    @Accessor(value="children")
    public void pulsecosmetics$setChildren(Map<String, ModelPart> var1);
}

