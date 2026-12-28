package daunleak.base.rpc.callbacks;

import com.sun.jna.Callback;
import daunleak.base.rpc.DiscordUser;

public interface JoinRequestCallback extends Callback {
    void apply(final DiscordUser p0);
}
