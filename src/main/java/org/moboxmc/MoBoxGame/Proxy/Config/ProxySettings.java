package org.moboxmc.MoBoxGame.Proxy.Config;

import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectSettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MoBoxGame-Proxy 运行时配置快照。
 */
public final class ProxySettings {
    public static final String DEFAULT_VIP_QUEUE_PERMISSION = "moboxgame.proxy.queue.vip";
    public static final String LEGACY_VIP_QUEUE_PERMISSION = "moboxgame.vip.priority";

    private final String configVersion;
    private final boolean debug;
    private final String loginGroupId;
    private final String lobbyGroupId;
    private final long startupGraceMillis;
    private final boolean allowUnprobedServers;
    private final boolean blockUnmanagedServers;
    private final long fallbackDelayMillis;
    private final long fallbackCooldownMillis;
    private final int fallbackMaxAttempts;
    private final int connectTimeoutMillis;
    private final boolean connectRetry;
    private final boolean requireAuthentication;
    private final long authLobbyRouteGraceMillis;
    private final List<String> trustedAuthServers;
    private final List<String> trustedAuthSources;
    private final long probeIntervalMillis;
    private final long probeTimeoutMillis;
    private final int failureThreshold;
    private final int recoveryThreshold;
    private final int defaultMaxPlayers;
    private final long queueIntervalMillis;
    private final long estimatedRoomWaitMillis;
    private final long reservationTimeoutMillis;
    private final long reservationCleanupIntervalMillis;
    private final long mysqlRetainMillis;
    private final boolean maintenanceMode;
    private final boolean allowAdminMaintenanceBypass;
    private final String permissionAdmin;
    private final String permissionPlayer;
    private final String permissionVipQueue;
    private final String permissionJoinFull;
    private final MysqlSettings mysql;
    private final ReconnectSettings reconnect;
    private final Map<String,ServerGroup> groups;
    private final Map<String,ServerDefinition> servers;

    public ProxySettings(String configVersion, boolean debug, String loginGroupId,
                         String lobbyGroupId, long startupGraceMillis,
                         boolean allowUnprobedServers, boolean blockUnmanagedServers,
                         long fallbackDelayMillis, int connectTimeoutMillis, boolean connectRetry,
                         long fallbackCooldownMillis, int fallbackMaxAttempts,
                         boolean requireAuthentication, long authLobbyRouteGraceMillis,
                         List<String> trustedAuthServers, List<String> trustedAuthSources,
                         long probeIntervalMillis, long probeTimeoutMillis, int failureThreshold,
                         int recoveryThreshold, int defaultMaxPlayers, long queueIntervalMillis,
                         long estimatedRoomWaitMillis, long reservationTimeoutMillis,
                         long reservationCleanupIntervalMillis, long mysqlRetainMillis,
                         boolean maintenanceMode, boolean allowAdminMaintenanceBypass,
                         String permissionAdmin, String permissionPlayer, String permissionVipQueue,
                         String permissionJoinFull, MysqlSettings mysql,
                         ReconnectSettings reconnect,
                         Map<String,ServerGroup> groups, Map<String,ServerDefinition> servers) {
        this.configVersion = configVersion;
        this.debug = debug;
        this.loginGroupId = loginGroupId;
        this.lobbyGroupId = lobbyGroupId;
        this.startupGraceMillis = startupGraceMillis;
        this.allowUnprobedServers = allowUnprobedServers;
        this.blockUnmanagedServers = blockUnmanagedServers;
        this.fallbackDelayMillis = fallbackDelayMillis;
        this.fallbackCooldownMillis = fallbackCooldownMillis;
        this.fallbackMaxAttempts = fallbackMaxAttempts;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.connectRetry = connectRetry;
        this.requireAuthentication = requireAuthentication;
        this.authLobbyRouteGraceMillis = authLobbyRouteGraceMillis;
        this.trustedAuthServers = Collections.unmodifiableList(new ArrayList<String>(trustedAuthServers));
        this.trustedAuthSources = Collections.unmodifiableList(new ArrayList<String>(trustedAuthSources));
        this.probeIntervalMillis = probeIntervalMillis;
        this.probeTimeoutMillis = probeTimeoutMillis;
        this.failureThreshold = failureThreshold;
        this.recoveryThreshold = recoveryThreshold;
        this.defaultMaxPlayers = defaultMaxPlayers;
        this.queueIntervalMillis = queueIntervalMillis;
        this.estimatedRoomWaitMillis = estimatedRoomWaitMillis;
        this.reservationTimeoutMillis = reservationTimeoutMillis;
        this.reservationCleanupIntervalMillis = reservationCleanupIntervalMillis;
        this.mysqlRetainMillis = mysqlRetainMillis;
        this.maintenanceMode = maintenanceMode;
        this.allowAdminMaintenanceBypass = allowAdminMaintenanceBypass;
        this.permissionAdmin = permissionAdmin;
        this.permissionPlayer = permissionPlayer;
        this.permissionVipQueue = permissionVipQueue;
        this.permissionJoinFull = permissionJoinFull;
        this.mysql = mysql;
        this.reconnect = reconnect;
        this.groups = Collections.unmodifiableMap(new LinkedHashMap<String,ServerGroup>(groups));
        this.servers = Collections.unmodifiableMap(new LinkedHashMap<String,ServerDefinition>(servers));
    }

    public String getConfigVersion() { return configVersion; }
    public boolean isDebug() { return debug; }
    public String getLoginGroupId() { return loginGroupId; }
    public String getLobbyGroupId() { return lobbyGroupId; }
    public long getStartupGraceMillis() { return startupGraceMillis; }
    public boolean isAllowUnprobedServers() { return allowUnprobedServers; }
    public boolean isBlockUnmanagedServers() { return blockUnmanagedServers; }
    public long getFallbackDelayMillis() { return fallbackDelayMillis; }
    public long getFallbackCooldownMillis() { return fallbackCooldownMillis; }
    public int getFallbackMaxAttempts() { return fallbackMaxAttempts; }
    public int getConnectTimeoutMillis() { return connectTimeoutMillis; }
    public boolean isConnectRetry() { return connectRetry; }
    public boolean isRequireAuthentication() { return requireAuthentication; }
    public long getAuthLobbyRouteGraceMillis() { return authLobbyRouteGraceMillis; }
    public List<String> getTrustedAuthServers() { return trustedAuthServers; }
    public List<String> getTrustedAuthSources() { return trustedAuthSources; }
    public long getProbeIntervalMillis() { return probeIntervalMillis; }
    public long getProbeTimeoutMillis() { return probeTimeoutMillis; }
    public int getFailureThreshold() { return failureThreshold; }
    public int getRecoveryThreshold() { return recoveryThreshold; }
    public int getDefaultMaxPlayers() { return defaultMaxPlayers; }
    public long getQueueIntervalMillis() { return queueIntervalMillis; }
    public long getEstimatedRoomWaitMillis() { return estimatedRoomWaitMillis; }
    public long getReservationTimeoutMillis() { return reservationTimeoutMillis; }
    public long getReservationCleanupIntervalMillis() { return reservationCleanupIntervalMillis; }
    public long getMysqlRetainMillis() { return mysqlRetainMillis; }
    public boolean isMaintenanceMode() { return maintenanceMode; }
    public boolean isAllowAdminMaintenanceBypass() { return allowAdminMaintenanceBypass; }
    public String getPermissionAdmin() { return permissionAdmin; }
    public String getPermissionPlayer() { return permissionPlayer; }
    public String getPermissionVipQueue() { return permissionVipQueue; }
    public String getPermissionVipLegacy() { return LEGACY_VIP_QUEUE_PERMISSION; }
    /** @deprecated 请改用 getPermissionVipQueue()。 */
    @Deprecated
    public String getPermissionVip() { return permissionVipQueue; }
    public String getPermissionJoinFull() { return permissionJoinFull; }
    public MysqlSettings getMysql() { return mysql; }
    public ReconnectSettings getReconnect() { return reconnect; }
    public Map<String,ServerGroup> getGroups() { return groups; }
    public Map<String,ServerDefinition> getServers() { return servers; }

    public boolean hasTrustedAuthServer(String serverId) {
        if (serverId == null) {
            return false;
        }
        if (trustedAuthServers.isEmpty()) {
            ServerDefinition definition = servers.get(serverId);
            return definition != null && definition.getGroupType() == GroupType.LOGIN;
        }
        for (int i = 0; i < trustedAuthServers.size(); i++) {
            if (trustedAuthServers.get(i).equalsIgnoreCase(serverId)) {
                return true;
            }
        }
        return false;
    }

    public boolean isTrustedAuthSource(String source) {
        if (source == null || source.trim().isEmpty()) {
            return false;
        }
        if (trustedAuthSources.isEmpty()) {
            return true;
        }
        for (int i = 0; i < trustedAuthSources.size(); i++) {
            if (trustedAuthSources.get(i).equalsIgnoreCase(source.trim())) {
                return true;
            }
        }
        return false;
    }

    public boolean isTrustedAuthMessage(String senderServerId, String source) {
        return hasTrustedAuthServer(senderServerId) && isTrustedAuthSource(source);
    }

    public String topologySignature() {
        StringBuilder builder = new StringBuilder();
        List<String> groupIds = new ArrayList<String>(groups.keySet());
        Collections.sort(groupIds);
        for (int i = 0; i < groupIds.size(); i++) {
            String id = groupIds.get(i);
            builder.append(groups.get(id).topologyKey()).append('\n');
            List<ServerDefinition> members = groups.get(id).getServers();
            List<String> serverKeys = new ArrayList<String>();
            for (int j = 0; j < members.size(); j++) {
                serverKeys.add(members.get(j).topologyKey());
            }
            Collections.sort(serverKeys);
            for (int j = 0; j < serverKeys.size(); j++) {
                builder.append(serverKeys.get(j)).append('\n');
            }
        }
        return builder.toString();
    }
}
