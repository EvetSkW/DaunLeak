package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.CancellableEvent;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.world.entity.player.Input;

@Getter
@Setter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InputEvent extends CancellableEvent {
    Input input;

    public void setJumping(boolean jump) {
        input = new Input(input.forward(), input.backward(), input.left(), input.right(), jump, input.shift(), input.sprint());
    }

    public void setSprinting(boolean sprint) {
        input = new Input(input.forward(), input.backward(), input.left(), input.right(), input.jump(), input.shift(), sprint);
    }

    public void setDirectional(boolean forward, boolean backward, boolean left, boolean right) {
        input = new Input(forward, backward, left, right, input.jump(), input.shift(), input.sprint());
    }

    public void inputNone() {
        input = new Input(false, false, false, false, false, false, false);
    }

    public int forward() {
        return input.forward() ? 1 : input.backward() ? -1 : 0;
    }

    public float sideways() {
        return input.left() ? 1 : input.right() ? -1 : 0;
    }
}