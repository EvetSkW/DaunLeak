package daunleak.base.utils.network;

import java.lang.reflect.Field;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.Security;

public final class NetworkFixer {

    private NetworkFixer() {}

    public static void applyNetworkFixes() {
        try {
            // Prefer IPv4 over IPv6 for VPN compatibility
            System.setProperty("java.net.preferIPv4Stack", "true");
            System.setProperty("java.net.preferIPv4Addresses", "true");
            System.setProperty("java.net.preferIPv6Addresses", "false");

            // Disable DNS cache so VPN/IP switch immediately uses new DNS
            Security.setProperty("networkaddress.cache.ttl", "0");
            Security.setProperty("networkaddress.cache.negative.ttl", "0");
            System.setProperty("networkaddress.cache.ttl", "0");
            System.setProperty("networkaddress.cache.negative.ttl", "0");
            System.setProperty("sun.net.inetaddr.ttl", "0");
            System.setProperty("sun.net.inetaddr.negative.ttl", "0");

            // Disable HTTP Keep-Alive connection pooling so Mojang session auth doesn't reuse dead TCP connections
            System.setProperty("http.keepAlive", "false");
            System.setProperty("http.maxConnections", "0");
            System.setProperty("sun.net.http.errorstream.enableBuffering", "false");

            // Reasonable timeouts for connection
            System.setProperty("sun.net.client.defaultConnectTimeout", "8000");
            System.setProperty("sun.net.client.defaultReadTimeout", "8000");
        } catch (Throwable ignored) {
        }
    }

    public static void clearDnsCache() {
        try {
            // Reset JVM DNS cache via reflection
            Class<?> inetAddressClass = InetAddress.class;
            for (Field field : inetAddressClass.getDeclaredFields()) {
                if (field.getName().toLowerCase().contains("cache")) {
                    field.setAccessible(true);
                    Object cache = field.get(null);
                    if (cache != null) {
                        try {
                            Field valMap = cache.getClass().getDeclaredField("val$cacheMap");
                            valMap.setAccessible(true);
                            Object map = valMap.get(cache);
                            if (map instanceof java.util.Map<?, ?> m) {
                                m.clear();
                            }
                        } catch (Throwable ignored) {}
                        try {
                            Field cacheTable = cache.getClass().getDeclaredField("cache");
                            cacheTable.setAccessible(true);
                            Object map = cacheTable.get(cache);
                            if (map instanceof java.util.Map<?, ?> m) {
                                m.clear();
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static InetSocketAddress resolveIpv4(InetSocketAddress address) {
        if (address == null) return null;
        try {
            clearDnsCache();
            String host = address.getHostString();
            int port = address.getPort();
            if (host == null || host.isEmpty()) return address;

            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses != null) {
                for (InetAddress addr : addresses) {
                    if (addr instanceof Inet4Address) {
                        return new InetSocketAddress(addr, port);
                    }
                }
                if (addresses.length > 0) {
                    return new InetSocketAddress(addresses[0], port);
                }
            }
        } catch (Throwable ignored) {
        }
        return address;
    }
}
