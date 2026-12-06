package org.moboxmc.MoBoxGame.Proxy.config;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务器组配置与成员列表。
 */
public final class ServerGroup {
    private final String id;
    private final String displayName;
    private final GroupType type;
    private final String gameId;
    private final String fallbackGroupId;
    private final boolean queueEnabled;
    private final boolean vipPriority;
    private final String fullJoinPermission;
    private final List<ServerDefinition> servers;

    public ServerGroup(String id, String displayName, GroupType type, String gameId,
                       String fallbackGroupId, boolean queueEnabled, boolean vipPriority,
                       String fullJoinPermission) {
        this.id = id;
        this.displayName = displayName;
        this.type = type;
        this.gameId = gameId;
        this.fallbackGroupId = fallbackGroupId;
        this.queueEnabled = queueEnabled;
        this.vipPriority = vipPriority;
        this.fullJoinPermission = fullJoinPermission;
        this.servers = new ArrayList<ServerDefinition>();
    }

    public void addServer(ServerDefinition server) {
        if (server != null) {
            servers.add(server);
        }
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public GroupType getType() {
        return type;
    }

    public String getGameId() {
        return gameId;
    }

    public String getFallbackGroupId() {
        return fallbackGroupId;
    }

    public boolean isQueueEnabled() {
        return queueEnabled;
    }

    public boolean isVipPriority() {
        return vipPriority;
    }

    public String getFullJoinPermission() {
        return fullJoinPermission;
    }

    public List<ServerDefinition> getServers() {
        return servers;
    }

    public String topologyKey() {
        return id + '|' + displayName + '|' + type.name() + '|' + safe(gameId) + '|'
                + safe(fallbackGroupId) + '|' + queueEnabled + '|' + vipPriority + '|'
                + safe(fullJoinPermission);
    }

    private String safe(String value) {
        return value == null ? "-" : value;
    }
}
