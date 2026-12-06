package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.moboxmc.MoBoxGame.Lib.Model.GameState;

import java.util.List;

/**
 * 重连会话与服务器当前 MOTD 快照的纯逻辑校验。
 */
public final class ReconnectPolicy {
    private ReconnectPolicy() {
    }

    public static ReconnectResult evaluate(ReconnectSession session, long now, boolean serverOnline,
                                           String currentServerName, String currentGameId,
                                           GameState currentState, String currentMatchId,
                                           List<GameState> allowedStates) {
        if (session == null) {
            return ReconnectResult.EXPIRED;
        }
        if (session.isExpired(now)) {
            return ReconnectResult.EXPIRED;
        }
        if (!equalsIgnoreCase(session.getServerName(),currentServerName)) {
            return ReconnectResult.SERVER_MISMATCH;
        }
        if (!equalsIgnoreCase(session.getGameId(),currentGameId)) {
            return ReconnectResult.GAME_MISMATCH;
        }
        if (!serverOnline) {
            return ReconnectResult.SERVER_OFFLINE;
        }
        if (currentState == null || allowedStates == null || !allowedStates.contains(currentState)) {
            return ReconnectResult.STATE_INVALID;
        }
        if (!equalsExact(session.getMatchId(),currentMatchId)) {
            return ReconnectResult.MATCH_MISMATCH;
        }
        return ReconnectResult.VALID;
    }

    private static boolean equalsIgnoreCase(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right);
    }

    private static boolean equalsExact(String left, String right) {
        return left != null && right != null && left.equals(right);
    }
}
