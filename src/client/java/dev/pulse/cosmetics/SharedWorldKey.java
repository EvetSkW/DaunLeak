/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.network.ServerInfo
 */
package dev.pulse.cosmetics;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

public final class SharedWorldKey {
    public static String serverAddress(MinecraftClient client) {
        if (client == null || client.world == null) {
            return null;
        }
        ServerInfo info = client.getCurrentServerEntry();
        if (info != null && info.address != null && !info.address.isBlank()) {
            return SharedWorldKey.displayAddress(info.address);
        }
        if (client.getServer() != null) {
            return null;
        }
        String actual = SharedWorldKey.actualAddress(client, false);
        return actual == null || actual.startsWith("local:") ? null : actual;
    }

    public static String get(MinecraftClient client) {
        if (client == null || client.world == null) {
            return null;
        }
        String singleplayer = SharedWorldKey.singleplayerWorld(client);
        if (singleplayer != null) {
            return SharedWorldKey.hash(singleplayer);
        }
        String connectedAddress = SharedWorldKey.actualAddress(client, true);
        if (connectedAddress != null && connectedAddress.startsWith("local:")) {
            return SharedWorldKey.hash(connectedAddress);
        }
        ServerInfo info = client.getCurrentServerEntry();
        String address = info != null && info.address != null && !info.address.isBlank() ? SharedWorldKey.canonicalConfiguredAddress(info.address) : SharedWorldKey.actualAddress(client);
        return SharedWorldKey.hash(address);
    }

    private static String singleplayerWorld(MinecraftClient client) {
        if (client.getServer() == null) {
            return null;
        }
        try {
            String name = client.getServer().getSaveProperties().getLevelName();
            return name == null || name.isBlank() ? null : "singleplayer:" + name.trim().toLowerCase(Locale.ROOT);
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    public static String legacy(MinecraftClient client) {
        if (client == null || client.world == null) {
            return null;
        }
        String address = null;
        ServerInfo info = client.getCurrentServerEntry();
        if (info != null && info.address != null && !info.address.isBlank()) {
            address = SharedWorldKey.normalize(info.address);
        } else if (client.getServer() != null && client.getServer().getServerPort() > 0) {
            address = "local:" + client.getServer().getServerPort();
        }
        return SharedWorldKey.hash(address);
    }

    public static String actual(MinecraftClient client) {
        return client == null || client.world == null ? null : SharedWorldKey.hash(SharedWorldKey.actualAddress(client, false));
    }

    private static String actualAddress(MinecraftClient client) {
        return SharedWorldKey.actualAddress(client, true);
    }

    private static String actualAddress(MinecraftClient client, boolean includeLocalInterfaces) {
        SocketAddress remote;
        if (client.getNetworkHandler() != null && (remote = client.getNetworkHandler().getConnection().getAddress()) instanceof InetSocketAddress) {
            InetSocketAddress inet = (InetSocketAddress)remote;
            String host = inet.getAddress() == null ? inet.getHostString() : inet.getAddress().getHostAddress();
            if (inet.getAddress() != null && (inet.getAddress().isLoopbackAddress() || includeLocalInterfaces && SharedWorldKey.isThisComputer(inet.getAddress()))) {
                return "local:" + inet.getPort();
            }
            if (host.contains(":")) {
                host = "[" + host + "]";
            }
            return SharedWorldKey.normalize(host + ":" + inet.getPort());
        }
        if (client.getServer() != null && client.getServer().getServerPort() > 0) {
            return "local:" + client.getServer().getServerPort();
        }
        ServerInfo info = client.getCurrentServerEntry();
        return info == null ? null : SharedWorldKey.normalize(info.address);
    }

    private static boolean isThisComputer(InetAddress address) {
        try {
            return NetworkInterface.getByInetAddress(address) != null;
        }
        catch (Exception ignored) {
            return false;
        }
    }

    private static String hash(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(address.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        }
        catch (Exception ignored) {
            return null;
        }
    }

    private static String canonicalConfiguredAddress(String value) {
        String address = value.trim().toLowerCase(Locale.ROOT);
        if (address.startsWith("localhost:") || address.startsWith("127.0.0.1:") || address.startsWith("[::1]:")) {
            return SharedWorldKey.normalize(address);
        }
        String host = address;
        int port = 25565;
        if (address.startsWith("[")) {
            int end = address.indexOf(93);
            if (end > 0) {
                host = address.substring(1, end);
                if (end + 2 < address.length() && address.charAt(end + 1) == ':') {
                    try {
                        port = Integer.parseInt(address.substring(end + 2));
                    }
                    catch (NumberFormatException numberFormatException) {}
                }
            }
        } else {
            int colon = address.lastIndexOf(58);
            if (colon > 0 && address.indexOf(58) == colon) {
                host = address.substring(0, colon);
                try {
                    port = Integer.parseInt(address.substring(colon + 1));
                }
                catch (NumberFormatException numberFormatException) {
                    // empty catch block
                }
            }
        }
        if (!host.matches("[0-9.]+") && !SharedWorldKey.isSharedHosting(host)) {
            String[] labels = host.split("\\.");
            int keep = 2;
            if (labels.length >= 3 && SharedWorldKey.isCountrySecondLevel(labels[labels.length - 2])) {
                keep = 3;
            }
            if (labels.length > keep) {
                host = String.join((CharSequence)".", Arrays.copyOfRange(labels, labels.length - keep, labels.length));
            }
        }
        return host + ":" + port;
    }

    private static boolean isCountrySecondLevel(String label) {
        return label.equals("co") || label.equals("com") || label.equals("net") || label.equals("org") || label.equals("gov") || label.equals("ac");
    }

    private static boolean isSharedHosting(String host) {
        return host.endsWith(".aternos.me") || host.endsWith(".minehut.gg") || host.endsWith(".falixsrv.me") || host.endsWith(".server.pro");
    }

    public static String dimension(MinecraftClient client) {
        return client == null || client.world == null ? null : client.world.getRegistryKey().getValue().toString();
    }

    private static String normalize(String value) {
        String address = value.trim().toLowerCase(Locale.ROOT);
        if (address.startsWith("127.0.0.1:")) {
            return "local:" + address.substring(10);
        }
        if (address.startsWith("localhost:")) {
            return "local:" + address.substring(10);
        }
        if (address.startsWith("[::1]:")) {
            return "local:" + address.substring(6);
        }
        return address;
    }

    private static String displayAddress(String value) {
        String address = value.trim().toLowerCase(Locale.ROOT);
        if (address.length() > 253) {
            address = address.substring(0, 253);
        }
        if (address.startsWith("[")) {
            return address.contains("]:") ? address : address + ":25565";
        }
        long colons = address.chars().filter(ch -> ch == 58).count();
        return colons == 0L ? address + ":25565" : address;
    }

    private SharedWorldKey() {
    }
}

