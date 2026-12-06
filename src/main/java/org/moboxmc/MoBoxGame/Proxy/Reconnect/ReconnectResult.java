package org.moboxmc.MoBoxGame.Proxy.Reconnect;

/**
 * 重连会话校验结果。
 */
public enum ReconnectResult {
    VALID,
    EXPIRED,
    SERVER_MISMATCH,
    GAME_MISMATCH,
    SERVER_OFFLINE,
    STATE_INVALID,
    MATCH_MISMATCH
}
