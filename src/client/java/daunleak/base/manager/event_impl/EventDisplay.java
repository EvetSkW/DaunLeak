package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EventDisplay extends Event {
    GuiGraphicsExtractor drawContext;
    float partialTicks;
}
