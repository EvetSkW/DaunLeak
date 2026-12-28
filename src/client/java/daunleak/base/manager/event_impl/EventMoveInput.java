package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.CancellableEvent;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.entity.player.Input;

@Getter
@Setter
@AllArgsConstructor
public class EventMoveInput extends CancellableEvent {
    private Input input;
    private float forward, strafe;

    public void setDirectionalLow(boolean forward, boolean backward, boolean left, boolean right) {
        input = new Input(forward, backward, left, right, input.jump(), input.shift(), input.sprint());
    }
}