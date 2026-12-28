package daunleak.base.manager.event_impl;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.manager.events.CancellableEvent;

public class GlassHandsRenderEvent extends CancellableEvent {

    public enum Phase {
        PRE,
        POST
    }

    private final Phase phase;
    private final PoseStack matrices;
    private final float tickDelta;

    public GlassHandsRenderEvent(Phase phase, PoseStack matrices, float tickDelta) {
        this.phase = phase;
        this.matrices = matrices;
        this.tickDelta = tickDelta;
    }

    public Phase getPhase() {
        return phase;
    }

    public PoseStack getMatrices() {
        return matrices;
    }

    public float getTickDelta() {
        return tickDelta;
    }
}
