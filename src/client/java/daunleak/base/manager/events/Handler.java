package daunleak.base.manager.events;

import daunleak.base.Client;

public abstract class Handler {
    public Handler() {
        Client.eventHandler().subscribe(this);
    }
}