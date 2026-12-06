package org.moboxmc.MoBoxGame.Proxy.server;

/**
 * 管理员对服务器状态的手动覆盖。
 */
public enum ManualMode {
    AUTO,
    ONLINE,
    OFFLINE,
    DRAIN;

    public static ManualMode fromCode(String code) {
        if (code == null) {
            return null;
        }
        ManualMode[] modes = values();
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].name().equalsIgnoreCase(code.trim())) {
                return modes[i];
            }
        }
        return null;
    }
}
