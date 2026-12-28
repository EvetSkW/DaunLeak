package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.text.Text;

@Getter
@Setter
@AllArgsConstructor
public class ScoreboardEvent extends Event {
    private Text text;
}
