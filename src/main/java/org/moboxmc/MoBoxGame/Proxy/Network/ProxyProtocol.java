package org.moboxmc.MoBoxGame.Proxy.Network;

/**
 * Proxy 跨服协议中的逻辑地址常量。
 */
public final class ProxyProtocol {
    public static final String SOURCE_PROXY = "proxy";
    public static final String TARGET_PROXY = "proxy";
    public static final String SERVER_TARGET_PREFIX = "server:";

    private ProxyProtocol() {
    }

    public static String serverTarget(String serverId) {
        return SERVER_TARGET_PREFIX + serverId;
    }

    public static boolean isProxyTarget(String target) {
        return target != null && TARGET_PROXY.equalsIgnoreCase(target.trim());
    }
}
