package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class EventPostMove extends Event {
    private double horizontalMove;
}
