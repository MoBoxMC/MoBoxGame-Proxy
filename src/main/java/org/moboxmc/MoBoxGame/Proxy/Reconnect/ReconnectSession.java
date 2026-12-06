package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import java.util.UUID;

/**
 * 玩家在游戏服异常断线后的短周期重连快照。
 */
public final class ReconnectSession {
    private final UUID playerUuid;
    private final String serverName;
    private final String gameId;
    private final String matchId;
    private final long disconnectedAt;
    private final long expiresAt;

    public ReconnectSession(UUID playerUuid, String serverName, String gameId, String matchId,
                            long disconnectedAt, long expiresAt) {
        this.playerUuid = playerUuid;
        this.serverName = serverName;
        this.gameId = gameId;
        this.matchId = matchId;
        this.disconnectedAt = disconnectedAt;
        this.expiresAt = expiresAt;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getServerName() {
        return serverName;
    }

    public String getGameId() {
        return gameId;
    }

    public String getMatchId() {
        return matchId;
    }

    public long getDisconnectedAt() {
        return disconnectedAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(long now) {
        return expiresAt <= now;
    }
}
