package org.moboxmc.MoBoxGame.Proxy.config;

/**
 * 一台后端服务器的静态配置。
 */
public final class ServerDefinition {
    private final String name;
    private final String displayName;
    private final String address;
    private final int port;
    private final String groupId;
    private final GroupType groupType;
    private final String gameId;

    public ServerDefinition(String name, String displayName, String address, int port,
                            String groupId, GroupType groupType, String gameId) {
        this.name = name;
        this.displayName = displayName;
        this.address = address;
        this.port = port;
        this.groupId = groupId;
        this.groupType = groupType;
        this.gameId = gameId;
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getAddress() {
        return address;
    }

    public int getPort() {
        return port;
    }

    public String getGroupId() {
        return groupId;
    }

    public GroupType getGroupType() {
        return groupType;
    }

    public String getGameId() {
        return gameId;
    }

    public String topologyKey() {
        return name + '|' + address + '|' + port + '|' + groupId + '|' + groupType.name() + '|' + safe(gameId);
    }

    private String safe(String value) {
        return value == null ? "-" : value;
    }
}
