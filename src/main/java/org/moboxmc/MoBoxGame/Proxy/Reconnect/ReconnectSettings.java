package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.moboxmc.MoBoxGame.Lib.Model.GameState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 游戏断线重连配置快照。
 */
public final class ReconnectSettings {
    private final boolean enabled;
    private final long ttlMillis;
    private final long cleanupIntervalMillis;
    private final String tableName;
    private final List<GameState> allowedStates;

    public ReconnectSettings(boolean enabled, long ttlMillis, long cleanupIntervalMillis,
                             String tableName, List<GameState> allowedStates) {
        this.enabled = enabled;
        this.ttlMillis = ttlMillis;
        this.cleanupIntervalMillis = cleanupIntervalMillis;
        this.tableName = tableName;
        this.allowedStates = Collections.unmodifiableList(new ArrayList<GameState>(allowedStates));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getTtlMillis() {
        return ttlMillis;
    }

    public long getCleanupIntervalMillis() {
        return cleanupIntervalMillis;
    }

    public String getTableName() {
        return tableName;
    }

    public List<GameState> getAllowedStates() {
        return allowedStates;
    }

    public boolean isStateAllowed(GameState state) {
        return state != null && allowedStates.contains(state);
    }

    public String storageSignature() {
        return enabled + "|" + tableName;
    }
}
