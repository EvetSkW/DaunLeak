package daunleak.base.module.api.preview;

import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.phys.Vec3;

public final class PreviewContext {

    private RemotePlayer dummy;
    private Vec3 anchor = Vec3.ZERO;
    private float distance;
    private float height;
    private int phase;
    private long startedAt = System.currentTimeMillis();

    public RemotePlayer dummy() {
        return dummy;
    }

    public Vec3 anchor() {
        return anchor;
    }

    public float distance() {
        return distance;
    }

    public float height() {
        return height;
    }

    public int phase() {
        return phase;
    }

    public long elapsedMs() {
        return System.currentTimeMillis() - startedAt;
    }

    public void setDummy(RemotePlayer dummy) {
        this.dummy = dummy;
    }

    public void setAnchor(Vec3 anchor) {
        this.anchor = anchor;
    }

    public void setDistance(float distance) {
        this.distance = distance;
    }

    public void setHeight(float height) {
        this.height = height;
    }

    public void nextPhase() {
        phase++;
    }

    public void reset() {
        dummy = null;
        anchor = Vec3.ZERO;
        phase = 0;
        startedAt = System.currentTimeMillis();
    }
}
