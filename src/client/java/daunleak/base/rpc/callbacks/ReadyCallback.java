package daunleak.base.rpc.callbacks;

import com.sun.jna.Callback;
import daunleak.base.rpc.DiscordUser;

public interface ReadyCallback extends Callback {
    void apply(final DiscordUser p0);
}
