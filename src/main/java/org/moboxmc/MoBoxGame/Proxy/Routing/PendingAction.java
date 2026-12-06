package org.moboxmc.MoBoxGame.Proxy.Routing;

/**
 * 路由插件主动触发的一次服务器切换。
 */
public enum PendingAction {
    NONE,
    LOGIN,
    LOBBY,
    GAME,
    RECONNECT,
    SEND,
    FALLBACK
}
