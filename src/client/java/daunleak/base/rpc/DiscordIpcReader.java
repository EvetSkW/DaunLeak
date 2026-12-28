package daunleak.base.rpc;

public class DiscordIpcReader {

    public static boolean fetchUser() {
        if (!DiscordProfileCache.getUsername().isEmpty() && DiscordProfileCache.hasAvatar()) {
            return true;
        }

        DiscordIPCClient client = RPC.getIpcClient();
        if (client != null && !client.isConnected()) {
            client.connect();
        }
        return !DiscordProfileCache.getUsername().isEmpty();
    }
}
