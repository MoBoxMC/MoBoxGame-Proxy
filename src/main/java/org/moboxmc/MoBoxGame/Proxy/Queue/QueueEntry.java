package org.moboxmc.MoBoxGame.Proxy.Queue;

import java.util.UUID;

/**
 * 单个游戏队列中的玩家。
 */
public final class QueueEntry {
    private final UUID playerUuid;
    private final String playerName;
    private final String gameId;
    private final boolean vip;
    private final long joinedAt;

    public QueueEntry(UUID playerUuid, String playerName, String gameId, boolean vip, long joinedAt) {
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.gameId = gameId;
        this.vip = vip;
        this.joinedAt = joinedAt;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getGameId() {
        return gameId;
    }

    public boolean isVip() {
        return vip;
    }

    public long getJoinedAt() {
        return joinedAt;
    }
}
