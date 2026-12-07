package org.moboxmc.MoBoxGame.Proxy.Routing;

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
    private volatile String pendingMatchId;
    private volatile boolean activeLeave;
    private volatile boolean suppressReconnect;
    private volatile long fallbackWindowStartedAt;
    private volatile int fallbackAttempts;
    private volatile String lastFallbackTarget;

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

    public String getPendingMatchId() {
        return pendingMatchId;
    }

    public void setPendingMatchId(String pendingMatchId) {
        this.pendingMatchId = pendingMatchId;
    }

    public void prepare(String serverId, PendingAction action, String gameId, String reservationId) {
        this.expectedServer = serverId;
        this.pendingAction = action == null ? PendingAction.NONE : action;
        this.pendingGameId = gameId;
        this.pendingReservationId = reservationId;
        this.pendingMatchId = null;
    }

    public void clearPending() {
        this.expectedServer = null;
        this.pendingAction = PendingAction.NONE;
        this.pendingGameId = null;
        this.pendingReservationId = null;
        this.pendingMatchId = null;
    }

    public boolean expects(String serverId) {
        return serverId != null && serverId.equals(expectedServer);
    }

    public boolean isActiveLeave() {
        return activeLeave;
    }

    public boolean isSuppressReconnect() {
        return suppressReconnect;
    }

    public void markActiveLeave() {
        this.activeLeave = true;
        this.suppressReconnect = true;
    }

    public void suppressReconnect() {
        this.suppressReconnect = true;
    }

    public void clearReconnectProtection() {
        this.activeLeave = false;
        this.suppressReconnect = false;
    }

    public synchronized boolean canAttemptFallback(long now, long cooldownMillis, int maxAttempts) {
        if (fallbackWindowStartedAt <= 0L || now - fallbackWindowStartedAt >= cooldownMillis) {
            fallbackWindowStartedAt = now;
            fallbackAttempts = 0;
            lastFallbackTarget = null;
        }
        return fallbackAttempts < maxAttempts;
    }

    public synchronized void recordFallback(long now, String targetServer) {
        if (fallbackWindowStartedAt <= 0L) {
            fallbackWindowStartedAt = now;
        }
        fallbackAttempts++;
        lastFallbackTarget = targetServer;
    }

    public synchronized void resetFallbackGuard() {
        fallbackWindowStartedAt = 0L;
        fallbackAttempts = 0;
        lastFallbackTarget = null;
    }

    public String getLastFallbackTarget() {
        return lastFallbackTarget;
    }
}
