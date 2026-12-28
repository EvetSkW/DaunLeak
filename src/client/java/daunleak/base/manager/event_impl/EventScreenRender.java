package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EventScreenRender extends Event {
    GuiGraphicsExtractor drawContext;
    AbstractContainerScreen<?> screen;
    int mouseX;
    int mouseY;
}
