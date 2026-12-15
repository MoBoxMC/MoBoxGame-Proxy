package org.moboxmc.MoBoxGame.Proxy.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigException;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Util.Validate;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 把 YAML 配置转换为不可变运行时快照。
 */
public final class ProxyConfigLoader {
    private ProxyConfigLoader() {
    }

    public static ProxySettings load(Config config, Config serversConfig, Config groupsConfig) {
        if (config == null || serversConfig == null || groupsConfig == null) {
            throw new ConfigException("Proxy 配置不能为空");
        }
        String permissionAdmin = text(config,"permissions.admin","moboxgame.proxy.admin");
        String permissionPlayer = text(config,"permissions.player","moboxgame.proxy.use");
        String permissionVipQueue = text(config,"permissions.vip-queue",ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION);
        String permissionJoinFull = text(config,"permissions.join-full","moboxgame.vip.joinfull");

        Map<String,ServerGroup> groups = parseGroups(groupsConfig,permissionJoinFull);
        Map<String,ServerDefinition> servers = parseServers(serversConfig,groups);

        String loginGroup = text(config,"routing.login-group","login");
        String lobbyGroup = text(config,"routing.lobby-group","lobby");
        requireGroupType(groups,loginGroup,GroupType.LOGIN);
        requireGroupType(groups,lobbyGroup,GroupType.LOBBY);

        int probeTimeout = positive(config.getInt("probe.timeout-millis",1500),"probe.timeout-millis");
        int failureThreshold = positive(config.getInt("probe.failure-threshold",3),"probe.failure-threshold");
        int defaultMax = positive(config.getInt("probe.default-max-players",100),"probe.default-max-players");
        int connectTimeout = positive(config.getInt("routing.connect-timeout-millis",5000),"routing.connect-timeout-millis");
        int reservationTimeout = positive(config.getInt("reservation.timeout-millis",30000),"reservation.timeout-millis");
        int queueInterval = positive(config.getInt("queue.interval-millis",1000),"queue.interval-millis");
        int probeInterval = positive(config.getInt("probe.interval-millis",2000),"probe.interval-millis");

        MysqlSettings mysql = new MysqlSettings(
                config.getBoolean("mysql.enabled",false),
                text(config,"mysql.host","127.0.0.1"),
                port(config.getInt("mysql.port",3306),"mysql.port"),
                text(config,"mysql.database","moboxgame"),
                text(config,"mysql.username","moboxgame"),
                config.getString("mysql.password","CHANGE_ME"),
                text(config,"mysql.driver","com.mysql.cj.jdbc.Driver"),
                tablePrefix(config.getString("mysql.table-prefix","mg_")),
                positive(config.getInt("mysql.connect-timeout-millis",3000),"mysql.connect-timeout-millis"),
                config.getBoolean("mysql.create-table",true),
                config.getString("mysql.properties","")
        );
        ReconnectSettings reconnect = parseReconnect(config);

        return new ProxySettings(
                text(config,"config-version","1"),
                config.getBoolean("debug",false),
                loginGroup,
                lobbyGroup,
                nonNegative(config.getInt("routing.startup-grace-millis",10000),"routing.startup-grace-millis"),
                config.getBoolean("routing.allow-unprobed-servers",false),
                config.getBoolean("routing.block-unmanaged-servers",true),
                nonNegative(config.getInt("routing.fallback-delay-millis",750),"routing.fallback-delay-millis"),
                connectTimeout,
                config.getBoolean("routing.connect-retry",false),
                nonNegative(config.getInt("routing.fallback-cooldown-millis",5000),
                        "routing.fallback-cooldown-millis"),
                positive(config.getInt("routing.fallback-max-attempts",3),
                        "routing.fallback-max-attempts"),
                config.getBoolean("auth.require-authentication",true),
                nonNegative(config.getInt("auth.lobby-route-grace-millis",6000),
                        "auth.lobby-route-grace-millis"),
                config.getStringList("auth.trusted-servers"),
                config.getStringList("auth.trusted-proxy-ids"),
                probeInterval,
                probeTimeout,
                failureThreshold,
                positive(config.getInt("probe.recovery-threshold",1),"probe.recovery-threshold"),
                defaultMax,
                queueInterval,
                positive(config.getInt("queue.estimated-room-wait-millis",30000),"queue.estimated-room-wait-millis"),
                reservationTimeout,
                positive(config.getInt("reservation.cleanup-interval-millis",1000),"reservation.cleanup-interval-millis"),
                positive(config.getInt("reservation.mysql-retain-millis",600000),"reservation.mysql-retain-millis"),
                config.getBoolean("maintenance.enabled",false),
                config.getBoolean("maintenance.allow-admin-bypass",true),
                permissionAdmin,
                permissionPlayer,
                permissionVipQueue,
                permissionJoinFull,
                mysql,
                reconnect,
                groups,
                servers
        );
    }

    private static ReconnectSettings parseReconnect(Config config) {
        String tableName = text(config,"reconnect.table-name","mg_reconnect_session");
        if (!tableName.matches("[A-Za-z0-9_]+")) {
            throw new ConfigException("reconnect.table-name 只允许字母、数字和下划线");
        }
        String reservationTable = config.getString("mysql.table-prefix","mg_") + "room_reservation";
        if (tableName.equalsIgnoreCase(reservationTable)) {
            throw new ConfigException("reconnect.table-name 不能与短预约表重名");
        }
        List<String> configuredStates = config.getStringList("reconnect.allowed-states");
        if (configuredStates.isEmpty()) {
            configuredStates = new ArrayList<String>();
            configuredStates.add("WAITING");
            configuredStates.add("COUNTDOWN");
            configuredStates.add("RUNNING");
        }
        List<GameState> allowedStates = new ArrayList<GameState>();
        for (int i = 0; i < configuredStates.size(); i++) {
            GameState state = GameState.fromCode(configuredStates.get(i));
            if (state == null) {
                throw new ConfigException("reconnect.allowed-states 包含未知状态：" + configuredStates.get(i));
            }
            if (!allowedStates.contains(state)) {
                allowedStates.add(state);
            }
        }
        return new ReconnectSettings(
                config.getBoolean("reconnect.enabled",true),
                positive(config.getInt("reconnect.ttl-millis",300000),"reconnect.ttl-millis"),
                positive(config.getInt("reconnect.cleanup-interval-millis",5000),
                        "reconnect.cleanup-interval-millis"),
                tableName,
                allowedStates
        );
    }

    private static Map<String,ServerGroup> parseGroups(Config config, String defaultFullPermission) {
        Map<?,?> raw = asMap(config.get("groups"),"groups");
        Map<String,ServerGroup> groups = new LinkedHashMap<String,ServerGroup>();
        for (Map.Entry<?,?> entry : raw.entrySet()) {
            String id = String.valueOf(entry.getKey()).trim();
            if (id.isEmpty()) {
                continue;
            }
            Map<?,?> data = asMap(entry.getValue(),"groups." + id);
            GroupType type = GroupType.fromCode(string(data.get("type"),null));
            if (type == null) {
                throw new ConfigException("服务器组 " + id + " 的 type 无效");
            }
            String gameId = string(data.get("game-id"),null);
            if (type == GroupType.GAME && Validate.isBlank(gameId)) {
                throw new ConfigException("游戏组 " + id + " 必须配置 game-id");
            }
            String fullPermission = string(data.get("full-join-permission"),defaultFullPermission);
            groups.put(id,new ServerGroup(
                    id,
                    string(data.get("display-name"),id),
                    type,
                    Validate.isBlank(gameId) ? null : gameId.trim(),
                    emptyToNull(string(data.get("fallback-group"),null)),
                    bool(data.get("queue-enabled"),type == GroupType.GAME),
                    bool(data.get("vip-priority"),type == GroupType.GAME),
                    emptyToNull(fullPermission)
            ));
        }
        if (groups.isEmpty()) {
            throw new ConfigException("groups.yml 至少需要配置一个服务器组");
        }
        for (ServerGroup group : groups.values()) {
            if (group.getFallbackGroupId() != null && !groups.containsKey(group.getFallbackGroupId())) {
                throw new ConfigException("服务器组 " + group.getId() + " 的 fallback-group 不存在："
                        + group.getFallbackGroupId());
            }
        }
        return groups;
    }

    private static Map<String,ServerDefinition> parseServers(Config config, Map<String,ServerGroup> groups) {
        Map<?,?> raw = asMap(config.get("servers"),"servers");
        Map<String,ServerDefinition> servers = new LinkedHashMap<String,ServerDefinition>();
        for (Map.Entry<?,?> entry : raw.entrySet()) {
            String name = String.valueOf(entry.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            Map<?,?> data = asMap(entry.getValue(),"servers." + name);
            if (!bool(data.get("enabled"),true)) {
                continue;
            }
            String groupId = string(data.get("group"),null);
            ServerGroup group = groupId == null ? null : groups.get(groupId.trim());
            if (group == null) {
                throw new ConfigException("服务器 " + name + " 引用了不存在的服务器组：" + groupId);
            }
            String address = string(data.get("address"),null);
            if (Validate.isBlank(address)) {
                throw new ConfigException("服务器 " + name + " 缺少 address");
            }
            int port = port(intValue(data.get("port"),-1),"servers." + name + ".port");
            ServerDefinition definition = new ServerDefinition(
                    name,
                    string(data.get("display-name"),name),
                    address.trim(),
                    port,
                    group.getId(),
                    group.getType(),
                    group.getGameId()
            );
            servers.put(name,definition);
            group.addServer(definition);
        }
        if (servers.isEmpty()) {
            throw new ConfigException("servers.yml 至少需要启用一台服务器");
        }
        return servers;
    }

    private static void requireGroupType(Map<String,ServerGroup> groups, String id, GroupType type) {
        ServerGroup group = groups.get(id);
        if (group == null) {
            throw new ConfigException("找不到路由所需的服务器组：" + id);
        }
        if (group.getType() != type) {
            throw new ConfigException("服务器组 " + id + " 必须是 " + type.name() + " 类型");
        }
    }

    private static Map<?,?> asMap(Object value, String path) {
        if (!(value instanceof Map)) {
            throw new ConfigException(path + " 必须是映射");
        }
        return (Map<?,?>) value;
    }

    private static String text(Config config, String path, String defaultValue) {
        String value = config.getString(path,defaultValue);
        if (Validate.isBlank(value)) {
            throw new ConfigException(path + " 不能为空");
        }
        return value.trim();
    }

    private static String string(Object value, String defaultValue) {
        return value == null ? defaultValue : String.valueOf(value);
    }

    private static int intValue(Object value, int defaultValue) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static boolean bool(Object value, boolean defaultValue) {
        return value == null ? defaultValue : Boolean.parseBoolean(String.valueOf(value));
    }

    private static int positive(int value, String path) {
        if (value <= 0) {
            throw new ConfigException(path + " 必须大于 0");
        }
        return value;
    }

    private static int nonNegative(int value, String path) {
        if (value < 0) {
            throw new ConfigException(path + " 不能小于 0");
        }
        return value;
    }

    private static int port(int value, String path) {
        if (value < 1 || value > 65535) {
            throw new ConfigException(path + " 必须在 1-65535 之间");
        }
        return value;
    }

    private static String tablePrefix(String value) {
        String prefix = value == null ? "" : value.trim();
        if (!prefix.matches("[A-Za-z0-9_]*")) {
            throw new ConfigException("mysql.table-prefix 只允许字母、数字和下划线");
        }
        return prefix;
    }

    private static String emptyToNull(String value) {
        return Validate.isBlank(value) ? null : value.trim();
    }
}
