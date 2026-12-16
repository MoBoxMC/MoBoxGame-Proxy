package org.moboxmc.MoBoxGame.Proxy.Config;

/**
 * 服务器组类型。
 */
public enum GroupType {
    LOGIN,
    LOBBY,
    GAME,
    SURVIVAL;

    public static GroupType fromCode(String code) {
        if (code == null) {
            return null;
        }
        GroupType[] types = values();
        for (int i = 0; i < types.length; i++) {
            if (types[i].name().equalsIgnoreCase(code.trim())) {
                return types[i];
            }
        }
        return null;
    }
}
