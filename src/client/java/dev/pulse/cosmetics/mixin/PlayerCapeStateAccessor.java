/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package dev.pulse.cosmetics.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets={"net/minecraft/client/render/entity/state/PlayerEntityRenderState"})
public interface PlayerCapeStateAccessor {
    @Accessor(value="field_53536")
    public float pulsecosmetics$capeFlap();

    @Accessor(value="field_53537")
    public float pulsecosmetics$capeLean();

    @Accessor(value="field_53538")
    public float pulsecosmetics$capeLean2();
}

