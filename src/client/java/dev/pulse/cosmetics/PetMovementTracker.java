/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.network.AbstractClientPlayerEntity
 */
package dev.pulse.cosmetics;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.player.AbstractClientPlayer;

public final class PetMovementTracker {
    private static final double MOVE_PER_TICK_SQ = 4.0E-4;
    private static final int STOP_AFTER_TICKS = 2;
    private static final Map<UUID, State> STATES = new HashMap<UUID, State>();

    public static boolean isMoving(AbstractClientPlayer player) {
        double dz;
        State state = STATES.computeIfAbsent(player.getUUID(), ignored -> new State(player.getX(), player.getZ(), player.tickCount));
        if (state.age == player.tickCount) {
            return state.moving;
        }
        if (player.tickCount < state.age || player.tickCount - state.age > 20) {
            state.x = player.getX();
            state.z = player.getZ();
            state.age = player.tickCount;
            state.stillTicks = 0;
            state.moving = false;
            return false;
        }
        double dx = player.getX() - state.x;
        boolean moved = dx * dx + (dz = player.getZ() - state.z) * dz >= 4.0E-4;
        state.x = player.getX();
        state.z = player.getZ();
        state.age = player.tickCount;
        if (moved) {
            state.stillTicks = 0;
            state.moving = true;
        } else if (++state.stillTicks >= 2) {
            state.moving = false;
        }
        if (STATES.size() > 512) {
            STATES.entrySet().removeIf(entry -> ((State)entry.getValue()).age + 200 < player.tickCount);
        }
        return state.moving;
    }

    private PetMovementTracker() {
    }

    private static final class State {
        double x;
        double z;
        int age;
        int stillTicks;
        boolean moving;

        State(double x, double z, int age) {
            this.x = x;
            this.z = z;
            this.age = age;
        }
    }
}

