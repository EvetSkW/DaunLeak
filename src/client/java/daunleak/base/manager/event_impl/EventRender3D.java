package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.Generated;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;

public class EventRender3D extends Event {
    private final MatrixStack matrixStack;
    private final Camera camera;

    private final float tickDelta;

    public EventRender3D(MatrixStack matrixStack, Camera camera, float tickDelta) {
        this.matrixStack = matrixStack;
        this.camera = camera;

        this.tickDelta = tickDelta;
    }
    @Generated
    public Camera getCamera() {
        return this.camera;
    }
    public MatrixStack getMatrixStack() {
        return matrixStack;
    }

    public float getTickDelta() {
        return tickDelta;
    }
}

