package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.network.chat.Component;

@Getter
@Setter
@AllArgsConstructor
public class ScoreboardEvent extends Event {
    private Component text;
}
