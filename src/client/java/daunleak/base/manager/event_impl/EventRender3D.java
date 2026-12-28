package daunleak.base.manager.event_impl;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.manager.events.Event;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;

public class EventRender3D extends Event {
    private final PoseStack matrixStack;
    private final Camera camera;
    private final SubmitNodeCollector queue;

    private final float tickDelta;

    public EventRender3D(PoseStack matrixStack, Camera camera, float tickDelta) {
        this(matrixStack, camera, tickDelta, null);
    }

    public EventRender3D(PoseStack matrixStack, Camera camera, float tickDelta, SubmitNodeCollector queue) {
        this.matrixStack = matrixStack;
        this.camera = camera;
        this.queue = queue;
        this.tickDelta = tickDelta;
    }

    public SubmitNodeCollector getQueue() {
        return queue;
    }
    @Generated
    public Camera getCamera() {
        return this.camera;
    }
    public PoseStack getMatrixStack() {
        return matrixStack;
    }

    public float getTickDelta() {
        return tickDelta;
    }
}

