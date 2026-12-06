package org.moboxmc.MoBoxGame.Proxy.routing;

/**
 * 路由插件主动触发的一次服务器切换。
 */
public enum PendingAction {
    NONE,
    LOGIN,
    LOBBY,
    GAME,
    SEND,
    FALLBACK
}
