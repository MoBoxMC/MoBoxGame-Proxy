package org.moboxmc.MoBoxGame.Proxy.routing;

import java.util.UUID;

/**
 * 玩家在代理层的认证与路由状态。
 */
public class PlayerSession {
    private final UUID playerUuid;
    private final String playerName;
    private volatile boolean authenticated;
    private volatile String currentServer;
    private volatile String expectedServer;
    private volatile PendingAction pendingAction;
    private volatile String pendingGameId;
    private volatile String pendingReservationId;

    public PlayerSession(UUID playerUuid, String playerName) {
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.pendingAction = PendingAction.NONE;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    public String getCurrentServer() {
        return currentServer;
    }

    public void setCurrentServer(String currentServer) {
        this.currentServer = currentServer;
    }

    public String getExpectedServer() {
        return expectedServer;
    }

    public PendingAction getPendingAction() {
        return pendingAction;
    }

    public String getPendingGameId() {
        return pendingGameId;
    }

    public String getPendingReservationId() {
        return pendingReservationId;
    }

    public void prepare(String serverId, PendingAction action, String gameId, String reservationId) {
        this.expectedServer = serverId;
        this.pendingAction = action == null ? PendingAction.NONE : action;
        this.pendingGameId = gameId;
        this.pendingReservationId = reservationId;
    }

    public void clearPending() {
        this.expectedServer = null;
        this.pendingAction = PendingAction.NONE;
        this.pendingGameId = null;
        this.pendingReservationId = null;
    }

    public boolean expects(String serverId) {
        return serverId != null && serverId.equals(expectedServer);
    }
}
