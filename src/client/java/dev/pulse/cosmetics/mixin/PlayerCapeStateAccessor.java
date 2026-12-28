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
@Mixin(targets={"net/minecraft/client/renderer/entity/state/AvatarRenderState"})
public interface PlayerCapeStateAccessor {
    @Accessor(value="capeFlap")
    public float pulsecosmetics$capeFlap();

    @Accessor(value="capeLean")
    public float pulsecosmetics$capeLean();

    @Accessor(value="capeLean2")
    public float pulsecosmetics$capeLean2();
}

